package com.xamse.nuge.data

import androidx.room.withTransaction
import com.xamse.nuge.core.Amounts
import com.xamse.nuge.core.BulkResult
import com.xamse.nuge.core.Candidate
import com.xamse.nuge.core.NumberStatus
import com.xamse.nuge.core.ParsedResponse
import com.xamse.nuge.core.PhoneNumbers
import com.xamse.nuge.core.Raise
import com.xamse.nuge.core.ResponseParser
import com.xamse.nuge.core.ResponseType
import com.xamse.nuge.core.Rotation
import com.xamse.nuge.core.Schedule
import com.xamse.nuge.core.Service
import com.xamse.nuge.core.TxStatus
import com.xamse.nuge.core.Ussd
import com.xamse.nuge.phone.Notifier
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

data class Prepared(val service: Service, val number: NumberRow, val slsh: Long, val code: String)

class Repository(private val db: NugeDb, val prefs: Prefs, private val notifier: Notifier) {
    val dao = db.dao()
    private val mutex = Mutex()

    /** Number-ka hadda la raacayo (guul/talaabo hoose kadib isla markiiba mar kale). */
    private val focus = java.util.concurrent.ConcurrentHashMap<Service, Long>()

    suspend fun addNumbers(service: Service, text: String): BulkResult = mutex.withLock {
        val existing = dao.numbers(service).map { it.phone }.toSet()
        val result = PhoneNumbers.parseBulk(text, service, existing)
        dao.insertNumbers(result.added.map { NumberRow(service = service, phone = it) })
        result
    }

    suspend fun deleteNumber(id: Long) = dao.deleteNumber(id)

    /** Taariikhda transaction-nada lama tirtiro. */
    suspend fun clearNumbers(service: Service) {
        stop(service)
        dao.clearNumbers(service)
    }

    suspend fun releaseUnwork(row: NumberRow) = dao.update(row.copy(status = NumberStatus.NEW))

    fun limitActive(service: Service): Boolean {
        val c = prefs.config(service).value
        return c.limitAt > 0 && Schedule.sameDay(c.limitAt, System.currentTimeMillis())
    }

    fun clearLimit(service: Service) = prefs.update(service) { it.copy(limitAt = 0, limitText = "") }

    private fun readiness(service: Service): String? {
        val c = prefs.config(service).value
        return when {
            !c.formatConfirmed -> "Marka hore Settings-ka adeegga ku xaqiiji format-ka USSD-ga."
            Amounts.parse(c.amount) == null -> "Geli lacag SLSh ah oo sax ah (ka weyn eber)."
            // Daily limit waa stop otomaatig ah, laakiin Start waa inuu mar kale shaqayn karaa.
            else -> null
        }
    }

    suspend fun start(service: Service): String? {
        readiness(service)?.let { return it }
        focus.remove(service)
        if (dao.numbers(service).none { it.status != NumberStatus.UNWORK }) return "Ma jiro number la tijaabin karo."
        val now = System.currentTimeMillis()
        prefs.update(service) {
            val stopAt = if (it.stopMinutes < 0) 0 else Schedule.nextStop(now, it.stopMinutes / 60, it.stopMinutes % 60)
            // Start cusub wuxuu nadiifiyaa digniintii daily-limit ee hore; haddii fariintu
            // mar kale timaaddo, captured() ayaa haddana isla markiiba Stop samaynaya.
            it.copy(state = RunState.RUNNING, stopAt = stopAt, limitAt = 0, limitText = "")
        }
        notifier.scheduleStop(service, prefs.config(service).value.stopAt)
        notifier.running(service, true)
        notifier.event("${service.title}: Waa la bilaabay", "Transaction kasta adiga ayaa xaqiijinaya.")
        return null
    }

    /** Waqtiga Stop: haddii hawshu socoto isla markiiba ayuu dhaqan galaa. minutes < 0 = tirtir. */
    fun setStopTime(service: Service, minutes: Int) {
        val now = System.currentTimeMillis()
        prefs.update(service) {
            val at = if (minutes < 0 || it.state != RunState.RUNNING) 0L
            else Schedule.nextStop(now, minutes / 60, minutes % 60)
            it.copy(stopMinutes = minutes, stopAt = at)
        }
        notifier.scheduleStop(service, prefs.config(service).value.stopAt)
    }

    fun pause(service: Service) {
        prefs.update(service) { it.copy(state = RunState.PAUSED) }
        notifier.running(service, false)
    }

    fun stop(service: Service, reason: String = "Progress-ka waa la kaydiyay.") {
        if (prefs.config(service).value.state == RunState.STOPPED) return
        prefs.update(service) { it.copy(state = RunState.STOPPED, stopAt = 0) }
        notifier.scheduleStop(service, 0)
        notifier.running(service, false)
        notifier.event("${service.title}: Waa la joojiyay", reason)
    }

    fun enforceStopTimes() = Service.values().forEach {
        if (Schedule.reached(System.currentTimeMillis(), prefs.config(it).value.stopAt)) {
            stop(it, "Waqtigii aad dejisay waa la gaaray.")
        }
    }

    /** Wuxuu soo celiyaa request-ka xiga, ama sababta uusan u jirin. */
    suspend fun prepare(service: Service): Result<Prepared> = mutex.withLock {
        runCatching {
            enforceStopTimes()
            val c = prefs.config(service).value
            check(c.state == RunState.RUNNING) { "Hawshu ma socoto. Riix Start." }
            readiness(service)?.let { error(it) }
            check(dao.pending() == null) { "Transaction hore ayaa sugaya natiijo. Marka hore xalli." }
            val rows = dao.numbers(service)
            val unresolved = dao.unresolvedPhones(service).toSet()
            val focused = focus[service]?.let { id ->
                rows.firstOrNull { it.id == id && it.status != NumberStatus.UNWORK && it.phone !in unresolved }
            }
            val row = focused ?: run {
                val next = Rotation.next(
                    rows.map { Candidate(it.id, it.status, it.lastAttempt) },
                    dao.attemptCount(service),
                    rows.filter { it.phone in unresolved }.map { it.id }.toSet(),
                    kotlin.random.Random.Default
                ) ?: error("Ma jiro number diyaar ah. Eeg liiska Review iyo Unwork.")
                rows.first { it.id == next.id }
            }
            val base = if (c.raiseEnabled) Raise.BASE else Amounts.parse(c.amount)!!
            val slsh = if (c.raiseEnabled && row.amount >= Raise.BASE) row.amount else base
            Prepared(service, row, slsh, Ussd.build(service, c.template, row.phone, slsh))
        }
    }

    /** Kaydi PENDING ka hor intaan la dirin, si crash kadib aan laba jeer loo dirin. */
    suspend fun begin(p: Prepared): String? = mutex.withLock {
        db.withTransaction {
            if (dao.pending() != null || prefs.config(p.service).value.state != RunState.RUNNING) {
                null
            } else {
                val now = System.currentTimeMillis()
                val id = UUID.randomUUID().toString()
                dao.insert(
                    TxRow(
                        id = id, service = p.service, phone = p.number.phone, name = p.number.name,
                        status = TxStatus.PENDING, slsh = p.slsh, createdAt = now
                    )
                )
                dao.update(p.number.copy(lastAttempt = now))
                id
            }
        }
    }

    suspend fun dialFailed(id: String, reason: String) {
        val tx = dao.tx(id) ?: return
        dao.update(tx.copy(status = TxStatus.CANCELLED, error = reason))
        notifier.event("${tx.service.title}: Khalad SIM/USSD", reason)
    }

    /** Waxaa laga yeeraa akhriyaha USSD. */
    /** true = natiijo la aqoonsaday ayaa la kaydiyay. */
    suspend fun captured(text: String): Boolean {
        val tx = dao.pending() ?: return false
        if (System.currentTimeMillis() - tx.createdAt > CAPTURE_WINDOW_MS) return false
        val parsed = ResponseParser.parse(text, prefs.config(tx.service).value.keywords)
        if (parsed.type == ResponseType.UNKNOWN) {
            mutex.withLock {
                val current = dao.tx(tx.id)
                if (current?.status == TxStatus.PENDING) dao.update(current.copy(raw = text))
            }
            return false
        }
        val problem = ResponseParser.mismatch(parsed, tx.phone, tx.slsh)
        val status = if (problem != null) TxStatus.REVIEW else when (parsed.type) {
            ResponseType.SUCCESS -> TxStatus.SUCCESS
            ResponseType.NO_FUNDS -> TxStatus.NO_FUNDS
            ResponseType.UNWORK -> TxStatus.UNWORK
            ResponseType.DAILY_LIMIT -> TxStatus.DAILY_LIMIT
            ResponseType.WRONG_PIN -> TxStatus.CANCELLED
            ResponseType.UNKNOWN -> TxStatus.REVIEW
        }
        if (parsed.type == ResponseType.WRONG_PIN) {
            resolve(tx.id, TxStatus.CANCELLED, text, "PIN khaldan")
            // Jooji: PIN khaldan oo soo noqnoqda wuxuu xiri karaa account-ka.
            stop(tx.service, "PIN khaldan. Hubi ka hor intaadan Start riixin.")
            return true
        }
        resolve(tx.id, status, text, problem)
        return true
    }

    /** Mar la bilaabo lama joojin karo, xitaa haddii shaashadu xidhanto. */
    suspend fun resolve(id: String, status: TxStatus, raw: String?, problem: String? = null) =
        withContext(NonCancellable) { apply(id, status, raw, problem) }

    private suspend fun apply(id: String, status: TxStatus, raw: String?, problem: String?) {
        val saved = mutex.withLock {
            db.withTransaction {
                val tx = dao.tx(id) ?: return@withTransaction null
                if (tx.status != TxStatus.PENDING && tx.status != TxStatus.REVIEW) return@withTransaction null
                val text = raw?.takeIf { it.isNotBlank() } ?: tx.raw
                val p = text?.let { ResponseParser.parse(it, prefs.config(tx.service).value.keywords) }
                // Xogta kale ee jawaabta ma qaadanayno haddii ay transaction kale ka hadlayso.
                val data: ParsedResponse? = p?.takeIf { ResponseParser.mismatch(it, tx.phone, tx.slsh) == null }
                var final = status
                var error = problem
                val ref = data?.reference
                if (final == TxStatus.SUCCESS && ref != null && dao.referenceCount(tx.service, ref, id) > 0) {
                    final = TxStatus.REVIEW
                    error = "Transaction Reference-kan hore ayaa loo kaydiyay"
                }
                val row = tx.copy(
                    status = final, raw = text, error = error,
                    name = data?.name ?: tx.name,
                    usdCents = if (final == TxStatus.SUCCESS) data?.usdCents else null,
                    rate = data?.rate, balance = data?.balance, reference = ref
                )
                dao.update(row)
                val numberStatus = when (final) {
                    TxStatus.SUCCESS -> NumberStatus.SUCCESSFUL
                    TxStatus.NO_FUNDS -> NumberStatus.NO_FUNDS
                    TxStatus.UNWORK -> NumberStatus.UNWORK
                    else -> null
                }
                dao.number(tx.service, tx.phone)?.let {
                    val cfg = prefs.config(tx.service).value
                    val base = if (cfg.raiseEnabled) Raise.BASE else (Amounts.parse(cfg.amount) ?: tx.slsh)
                    val amount = when {
                        !cfg.raiseEnabled -> it.amount
                        final == TxStatus.SUCCESS -> Raise.afterSuccess(tx.slsh, base, Raise.DEFAULT_MAX)
                        final == TxStatus.NO_FUNDS -> Raise.afterNoFunds(tx.slsh, base, Raise.DEFAULT_MAX)
                        else -> it.amount
                    }
                    // Raac isla number-ka: guul -> tallaabo kor; lacag la'aan -> tallaabo hoose.
                    // Haddii 1,000 la waayo, number-kan hadda wareegga ka gudub; liiska wuu ku sii jiraa.
                    when {
                        cfg.raiseEnabled && final == TxStatus.SUCCESS -> focus[tx.service] = it.id
                        cfg.raiseEnabled && final == TxStatus.NO_FUNDS && tx.slsh > base -> focus[tx.service] = it.id
                        else -> focus.remove(tx.service)
                    }
                    dao.update(it.copy(status = numberStatus ?: it.status, name = data?.name ?: it.name, amount = amount))
                }
                row
            }
        } ?: return

        val who = saved.name ?: saved.phone
        when (saved.status) {
            TxStatus.SUCCESS -> notifier.event("Guul: $who", "SLSh ${saved.slsh}")
            TxStatus.NO_FUNDS -> notifier.event("No Funds: $who", "Mar kale ayaa la tijaabin doonaa.")
            TxStatus.UNWORK -> notifier.event("Unwork: $who", "Waa laga saaray wareegga.")
            TxStatus.REVIEW -> notifier.event("Dib u eeg: $who", saved.error ?: "Jawaabta lama aqoonsan.")
            TxStatus.DAILY_LIMIT -> {
                prefs.update(saved.service) {
                    it.copy(limitAt = System.currentTimeMillis(), limitText = saved.raw.orEmpty())
                }
                if (limitActive(saved.service)) {
                    stop(saved.service, "Daily Limit Reached")
                    notifier.event("${saved.service.title}: Daily Limit Reached", saved.raw ?: "")
                }
            }
            else -> Unit
        }
    }

    companion object {
        const val CAPTURE_WINDOW_MS = 3 * 60_000L
    }
}
