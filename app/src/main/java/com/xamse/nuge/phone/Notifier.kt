package com.xamse.nuge.phone

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.xamse.nuge.MainActivity
import com.xamse.nuge.NugeApp
import com.xamse.nuge.R
import com.xamse.nuge.core.Service
import com.xamse.nuge.data.Prefs
import java.util.concurrent.atomic.AtomicInteger

class Notifier(private val context: Context, private val prefs: Prefs) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val ids = AtomicInteger(100)

    init {
        manager.createNotificationChannel(
            NotificationChannel("events", "Natiijooyinka", NotificationManager.IMPORTANCE_DEFAULT)
        )
        manager.createNotificationChannel(
            NotificationChannel("quiet", "Natiijooyinka (aamusan)", NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel("running", "Hawsha socota", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun builder(channel: String, title: String, text: String): Notification.Builder {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
    }

    fun event(title: String, text: String) {
        val c = prefs.app.value
        if (!c.notifications) return
        val channel = if (c.sound) "events" else "quiet"
        manager.notify(ids.incrementAndGet(), builder(channel, title, text).setAutoCancel(true).build())
    }

    fun running(service: Service, on: Boolean) {
        val id = service.ordinal + 1
        if (!on) return manager.cancel(id)
        manager.notify(id, runningNotification(service))
    }

    fun runningNotification(service: Service): Notification {
        val stop = PendingIntent.getBroadcast(
            context, 10 + service.ordinal,
            Intent(context, StopReceiver::class.java).putExtra("stop", service.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return builder("running", "${service.title}: Running", "Nuuge1 waa socdaa")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "JOOJI", stop).build())
            .build()
    }

    /** at = 0 wuxuu tirtirayaa alarm-ka. */
    fun scheduleStop(service: Service, at: Long) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, service.ordinal, Intent(context, StopReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarm.cancel(intent)
        if (at > 0) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }
}

class StopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = (context.applicationContext as NugeApp).repository
        val name = intent.getStringExtra("stop")
        if (name != null) repo.stop(Service.valueOf(name), "Adiga ayaa joojiyay.")
        else repo.enforceStopTimes()
    }
}

/** Restart kadib alarm-yada Stop Time dib u deji. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as NugeApp
        Service.values().forEach {
            val at = app.repository.prefs.config(it).value.stopAt
            if (at > System.currentTimeMillis()) app.notifier.scheduleStop(it, at)
        }
    }
}
