package com.xamse.nuge.phone

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

data class Sim(val subId: Int, val label: String)

@SuppressLint("MissingPermission")
object Sims {
    private fun granted(context: Context, permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun infos(context: Context): List<SubscriptionInfo> =
        if (!granted(context, Manifest.permission.READ_PHONE_STATE)) emptyList()
        else context.getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList.orEmpty()

    fun list(context: Context) = infos(context).map {
        Sim(it.subscriptionId, "SIM ${it.simSlotIndex + 1}: ${it.carrierName}")
    }

    /** SIM-ka la isticmaalayo: kii la doortay, haddii kale default-ka. */
    fun selected(context: Context, chosen: Int): Sim? {
        val sims = list(context)
        if (chosen >= 0) return sims.firstOrNull { it.subId == chosen }
        val def = SubscriptionManager.getDefaultVoiceSubscriptionId()
        return sims.firstOrNull { it.subId == def } ?: sims.singleOrNull()
    }

    private fun handle(context: Context, subId: Int): PhoneAccountHandle? {
        val telecom = context.getSystemService(TelecomManager::class.java)
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val iccId = infos(context).firstOrNull { it.subscriptionId == subId }?.iccId
        return telecom.callCapablePhoneAccounts.firstOrNull {
            if (Build.VERSION.SDK_INT >= 30) telephony.getSubscriptionId(it) == subId
            else it.id == subId.toString() || (!iccId.isNullOrEmpty() && it.id.startsWith(iccId))
        }
    }

    /** Wuxuu soo celiyaa null haddii USSD-ga la diray, haddii kale sababta. */
    fun dial(context: Context, code: String, chosen: Int): String? {
        if (!granted(context, Manifest.permission.CALL_PHONE) ||
            !granted(context, Manifest.permission.READ_PHONE_STATE)
        ) return "Oggolaanshaha taleefanka/SIM-ka lama bixin."
        if (Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0)
            return "Airplane mode ayaa shidan (network ma jiro)."
        return try {
            val sim = selected(context, chosen)
                ?: return "SIM lama helin. Ka dooro Settings-ka adeegga."
            val network = context.getSystemService(TelephonyManager::class.java)
                .createForSubscriptionId(sim.subId).networkOperator
            if (network.isNullOrEmpty()) return "Network ma jiro SIM-kan."
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(code)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val account = handle(context, sim.subId)
            if (account != null) intent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, account)
            else if (list(context).size > 1) return "Telefoonkan SIM-ka lama dooran karo. Ka beddel default SIM-ka."
            context.startActivity(intent)
            null
        } catch (e: Exception) {
            "USSD lama diri karin: ${e.message}"
        }
    }
}
