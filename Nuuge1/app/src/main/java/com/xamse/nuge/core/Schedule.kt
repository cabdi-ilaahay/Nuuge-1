package com.xamse.nuge.core

import java.util.Calendar
import java.util.TimeZone

object Schedule {
    /** Waqtiga xiga ee saacaddaas (maanta ama berri). */
    fun nextStop(now: Long, hour: Int, minute: Int, zone: TimeZone = TimeZone.getDefault()): Long {
        val c = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_MONTH, 1)
        return c.timeInMillis
    }

    fun reached(now: Long, stopAt: Long) = stopAt > 0 && now >= stopAt

    /** Daily Limit wuxuu dhacayaa isla maalinta la helay oo keliya. */
    fun sameDay(a: Long, b: Long, zone: TimeZone = TimeZone.getDefault()): Boolean {
        fun key(t: Long) = Calendar.getInstance(zone).run {
            timeInMillis = t
            get(Calendar.YEAR) * 1000 + get(Calendar.DAY_OF_YEAR)
        }
        return key(a) == key(b)
    }
}
