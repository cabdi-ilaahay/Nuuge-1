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
import com.xamse.nuge.sub.Cloud
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AutoState(val service: Service, val sent: Long)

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

    suspend fun start(service: Service, secret: String): String? {
        if (!Cloud.access(context)) return Cloud.denyReason(context)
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
        var retries = 0
        while (running(service)) {
            if (!UssdReaderService.enabled(context)) {
                return repo.stop(service, "Oggolaansho ayaa loo baahan yahay: daar Accessibility.")
            }
            if (!Cloud.access(context)) return repo.stop(service, Cloud.denyReason(context))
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
                TxStatus.SUCCESS, TxStatus.NO_FUNDS, TxStatus.UNWORK, TxStatus.BLOCKED -> {
                    unrecognized = 0
                    retries = 0
                }
                TxStatus.RETRY -> {
                    // Error 546 iwm: OK ayaa la riixayaa, sugitaan la'aan number-ka xiga ayuu u gudbaa.
                    unrecognized = 0
                    retries = 0
                }
                TxStatus.PENDING, TxStatus.REVIEW -> {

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

                else -> return repo.stop(service, "Natiijo u baahan in aad eegto: ${status.name}")
            }
            if (status == TxStatus.SUCCESS) sent += next.slsh
            mutableState.value = AutoState(service, sent)
            delay(PAUSE_MS)
        }
    }

    @Synchronized
    fun pinFor(text: String): String? {
        val now = current ?: return null
        val service = mutableState.value?.service ?: return null
        if (!running(service) || now.pinSent) return null
        if (!AutoPin.shouldEnterAny(text, now.phone)) return null
        return pin
    }

    @Synchronized
    fun pinDone() {
        current?.pinSent = true
    }

    @Synchronized
    fun confirmFor(text: String): Boolean {
        val now = current ?: return false
        val service = mutableState.value?.service ?: return false
        if (now.confirmSent || !running(service) || !now.pinSent) return false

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
