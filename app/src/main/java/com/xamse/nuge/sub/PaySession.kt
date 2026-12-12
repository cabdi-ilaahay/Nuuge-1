package com.xamse.nuge.sub

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.Manifest
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.xamse.nuge.phone.Sims
import kotlinx.coroutines.flow.MutableStateFlow

sealed interface PayState {
    data object Idle : PayState
    data object Preparing : PayState
    data class Waiting(val code: String, val amount: Double, val number: String, val payee: String) : PayState
    data class Done(val ok: Boolean, val text: String) : PayState
}

/** Subscription: dooro qorshe -> Zaad/eDahab -> USSD -> akhri fariinta -> admin ansixiyo. */
class PaySession(private val app: Context) {
    val state = MutableStateFlow<PayState>(PayState.Idle)
    private val handler = Handler(Looper.getMainLooper())
    private var ref: DocumentReference? = null
    private var number = ""
    private var payee = ""
    private var amount = 0.0
    private var receiver: BroadcastReceiver? = null
    private val timeout = Runnable { finish("failed", "Wakhtigii wuu dhamaaday, fariin lama helin.", false) }

    fun start(plan: Plan, method: String) {
        val u = Cloud.auth.currentUser ?: run { state.value = PayState.Done(false, "Marka hore ku gal."); return }
        number = Cloud.setting(app, "${method}Number")
        payee = Cloud.setting(app, "${method}Name")
        amount = Cloud.price(app, plan)
        val code = PayLogic.dial(Cloud.setting(app, "${method}Code"), number, amount)
        state.value = PayState.Preparing
        val doc = Cloud.db.collection(Cloud.PAYMENTS).document()
        doc.set(
            mapOf(
                "uid" to u.uid, "email" to (u.email ?: ""), "userId" to Cloud.myId(app), "plan" to plan.key, "amount" to amount,
                "method" to method, "status" to "started", "createdAt" to System.currentTimeMillis(),
                "serverAt" to FieldValue.serverTimestamp()
            )
        ).addOnSuccessListener {
            ref = doc
            dial(code)
        }.addOnFailureListener {
            state.value = PayState.Done(false, "Internet ma jiro: ${it.message}")
        }
    }

    private fun dial(code: String) {
        state.value = PayState.Waiting(code, amount, number, payee)
        PayWatch.amount = amount
        PayWatch.listener = { msg, wrong ->
            handler.post { if (wrong) finish("failed", "LACAG_KHALAD: $msg", false) else read(msg) }
        }
        listenSms()
        handler.postDelayed(timeout, 180_000)
        Sims.dial(app, code, -1)?.let { finish("failed", it, false) }
    }

    private fun listenSms() {
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val sms = Telephony.Sms.Intents.getMessagesFromIntent(i).joinToString("") { it.messageBody ?: "" }
                if (PayLogic.judge(sms, amount, number, payee) == "ok") finish("paying", sms, true)
            }
        }
        ContextCompat.registerReceiver(
            app, r, IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION), ContextCompat.RECEIVER_EXPORTED
        )
        receiver = r
    }

    private fun read(msg: String) {
        when (PayLogic.judge(msg, amount, number, payee)) {
            "ok" -> finish("paying", msg, true)
            "fail" -> finish("failed", msg, false)
        }
    }

    private fun stopListening() {
        handler.removeCallbacks(timeout)
        PayWatch.listener = null
        receiver?.let { runCatching { app.unregisterReceiver(it) } }
        receiver = null
    }

    fun cancel() = finish("failed", "Qofka ayaa joojiyay", false)

    fun reset() {
        if (state.value is PayState.Done) state.value = PayState.Idle
    }

    private fun finish(status: String, message: String, ok: Boolean) {
        val doc = ref
        ref = null
        stopListening()
        if (doc != null) {
            doc.update(mapOf("status" to status, "message" to message.take(400), "updatedAt" to System.currentTimeMillis()))
        }
        val text = if (ok) "Process-ku waa guuleystay. Lacagtaada waa la helay; marka admin-ku ansixiyo, subscription-kaagu isla markiiba ayuu furmayaa."
        else "Lacag bixinta lama xaqiijin. Haddii lacagtu kaa baxday, la xiriir admin-ka. ($message)"
        state.value = PayState.Done(ok, text)
    }

    /** Marka shaashadda la xidho. */
    fun release() {
        ref?.update(mapOf("status" to "failed", "message" to "closed", "updatedAt" to System.currentTimeMillis()))
        ref = null
        stopListening()
    }
}
