package com.xamse.nuge.phone

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.xamse.nuge.core.Amounts
import com.xamse.nuge.core.AutoPin
import com.xamse.nuge.core.Service
import com.xamse.nuge.core.TxStatus
import com.xamse.nuge.data.Repository
import com.xamse.nuge.data.RunState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AutoState(val service: Service, val sent: Long)

/**
 * Start = hawl otomaatig ah: code garaac, PIN geli, Send, OK, number xiga.
 * PIN-ka xusuusta oo keliya ayuu ku jiraa inta hawshu socoto.
 */
class AutoRunner(
    private val context: Context,
    private val repo: Repository,
    private val scope: CoroutineScope
) {
    private class Current(val id: String, val phone: String, val slsh: Long) {
        var pinSent = false
        var confirmSent = false
    }

    private val mutableState = MutableStateFlow<AutoState?>(null)
    val state: StateFlow<AutoState?> get() = mutableState

    @Volatile private var pin: String? = null
    @Volatile private var current: Current? = null
    private var job: Job? = null

    /** Wuxuu soo celiyaa sababta haddii aan la bilaabi karin. */
    suspend fun start(service: Service, secret: String): String? {
        if (job?.isActive == true) return "Hawl otomaatig ah ayaa horeba u socota."
        if (!AutoPin.validPin(secret)) return "Geli PIN-ka (4 ilaa 8 lambar)."
        if (Amounts.parse(repo.prefs.config(service).value.amount) == null) return "Geli lacagta SLSh."
        if (!UssdReaderService.enabled(context)) return "Marka hore daar Accessibility (Settings-ka guud)."
        if (repo.dao.pending() != null) return "Transaction hore ayaa sugaya natiijo. Marka hore xalli."
        repo.start(service)?.let { return it }
        pin = secret
        mutableState.value = AutoState(service, 0)
        repo.prefs.update(service) { it.copy(autoActive = true) }
        try {
            context.startForegroundService(Intent(context, AutoService::class.java))
        } catch (e: Exception) {
            val reason = "Foreground Service lama bilaabi karin: ${e.message}"
            repo.stop(service, reason)
            repo.prefs.update(service) { it.copy(autoActive = false) }
            mutableState.value = null
            pin = null
            return reason
        }
        job = scope.launch {
            try {
                loop(service)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                repo.stop(service, "Khalad: ${e.message}")
            } finally {
                repo.prefs.update(service) { it.copy(autoActive = false) }
                pin = null
                current = null
                mutableState.value = null
            }
        }
        return null
    }

    private fun running(service: Service) = repo.prefs.config(service).value.state == RunState.RUNNING

    private suspend fun loop(service: Service) {
        var sent = 0L
        var unrecognized = 0
        while (running(service)) {
            if (!UssdReaderService.enabled(context)) {
                return repo.stop(service, "Oggolaansho ayaa loo baahan yahay: daar Accessibility.")
            }
            val next = repo.prepare(service).getOrElse {
                repo.stop(service, it.message ?: "Khalad")
                return
            }
            val id = repo.begin(next) ?: return repo.stop(service, "Lama diri karin.")
            val config = repo.prefs.config(service).value
            current = Current(id, next.number.phone, next.slsh)
            Sims.dial(context, next.code, config.simId)?.let { error ->
                repo.dialFailed(id, error)
                repo.stop(service, error)
                return
            }

            val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
            var status = TxStatus.PENDING
            while (status == TxStatus.PENDING && SystemClock.elapsedRealtime() < deadline) {
                delay(POLL_MS)
                status = repo.dao.tx(id)?.status ?: TxStatus.CANCELLED
            }
            current = null
            when (status) {
                TxStatus.SUCCESS, TxStatus.NO_FUNDS, TxStatus.UNWORK -> unrecognized = 0
                TxStatus.PENDING, TxStatus.REVIEW -> {
                    // Natiijo aan la aqoonsan: number-kan looma dib-dirayo (Review), laakiin
                    // hawshu way sii socotaa. Daaqad hadhay waa la xiraa.
                    if (status == TxStatus.PENDING) {
                        repo.resolve(id, TxStatus.REVIEW, null, "Natiijo lama aqoonsan (waqtigii sugitaanka)")
                    }
                    UssdReaderService.dismissLeftover()
                    delay(PAUSE_MS)
                    if (++unrecognized >= MAX_UNRECOGNIZED) {
                        return repo.stop(
                            service,
                            "$MAX_UNRECOGNIZED jawaab oo isku xigta lama aqoonsan. Eeg liiska Review."
                        )
                    }
                }
                // Daily limit, PIN khaldan iwm: repo.captured ayaa horey u joojiyay hawsha haddii loo baahdo.
                else -> return repo.stop(service, "Natiijo u baahan in aad eegto: ${status.name}")
            }
            if (status == TxStatus.SUCCESS) sent += next.slsh
            mutableState.value = AutoState(service, sent)
            delay(PAUSE_MS)
        }
    }

    /**
     * Habka: code garaac -> daaqad soo baxda (wax kasta oo ay tahay, xitaa "9 Next")
     * -> PIN geli + Send -> fariinta soo noqota OK riix -> number xiga.
     * PIN waxaa la geliyaa hal mar transaction kasta, daaqadda ugu horreysa ee input leh.
     */
    @Synchronized
    fun pinFor(text: String): String? {
        val now = current ?: return null
        val service = mutableState.value?.service ?: return null
        if (!running(service) || now.pinSent) return null
        if (!AutoPin.shouldEnterAny(text, now.phone)) return null
        return pin
    }

    /** PIN la geliyay oo Send la riixay: mar dambe ha la dhaafo. */
    @Synchronized
    fun pinDone() {
        current?.pinSent = true
    }

    /** true = riix OK. Marka PIN la geliyay kadib, fariinta ugu horreysa ee aan input lahayn. */
    @Synchronized
    fun confirmFor(text: String): Boolean {
        val now = current ?: return false
        val service = mutableState.value?.service ?: return false
        if (now.confirmSent || !running(service) || !now.pinSent) return false
        // Ha riixin OK daaqad aan si cad u xaqiijinayn number-ka iyo lacagta hadda socota.
        if (!AutoPin.shouldConfirm(text, now.phone, now.slsh)) return false
        now.confirmSent = true
        return true
    }

    companion object {
        private const val TIMEOUT_MS = 60_000L
        private const val POLL_MS = 250L
        private const val PAUSE_MS = 700L
        private const val MAX_UNRECOGNIZED = 5
    }
}
