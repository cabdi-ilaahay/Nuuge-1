package com.xamse.nuge.sub

/**
 * Xisaabinta waqtiga subscription-ka (Android kuma xirna, la tijaabin karo).
 * Subscription-ku waa waqti dhab ah oo user kasta u bilaabmaa marka admin-ku ansixiyo:
 * Maalin = 24 saac oo buuxda, Usbuuc = 7 x 24 saac. Marna lama xidho ka hor inta waqtigu dhammaanin.
 */
object SubClock {
    const val MIN_MS = 60_000L
    const val HOUR_MS = 3_600_000L
    const val DAY_MS = 24 * HOUR_MS

    data class Left(val days: Long, val hours: Long, val minutes: Long)

    fun remaining(until: Long, now: Long): Long = (until - now).coerceAtLeast(0L)

    fun active(until: Long, now: Long): Boolean = until > now

    fun split(ms: Long): Left {
        val r = ms.coerceAtLeast(0L)
        return Left(r / DAY_MS, r % DAY_MS / HOUR_MS, r % HOUR_MS / MIN_MS)
    }

    /** Tusaale: "6 maalmood · 5 saac · 12 daqiiqo", "5 saac · 12 daqiiqo", "12 daqiiqo". */
    fun label(ms: Long): String {
        val l = split(ms)
        val parts = ArrayList<String>()
        if (l.days > 0) parts.add(if (l.days == 1L) "1 maalin" else "${l.days} maalmood")
        if (l.hours > 0 || l.days > 0) parts.add("${l.hours} saac")
        parts.add("${l.minutes} daqiiqo")
        return parts.joinToString(" · ")
    }

    /** Tirada maalmaha oo buuxa ee hadhay (6 maalin iyo 5 saac = 6). */
    fun fullDaysLeft(until: Long, now: Long): Long = remaining(until, now) / DAY_MS

    /** 1.0 = subscription-ka cusub, 0.0 = dhammaaday. */
    fun fraction(from: Long, until: Long, now: Long): Float {
        val span = until - from
        if (span <= 0L) return if (until > now) 1f else 0f
        return (remaining(until, now).toDouble() / span).coerceIn(0.0, 1.0).toFloat()
    }

    /** Waa ka yar yahay 24 saac? (digniin kaliya, lama xidho). */
    fun lastDay(until: Long, now: Long): Boolean = active(until, now) && remaining(until, now) < DAY_MS

    /** Waqtiga cusub: haddii subscription socdo waxaa lagu daraa dhamaadkiisa, haddii kale hadda. */
    fun extend(currentUntil: Long, now: Long, planMs: Long): Long = maxOf(currentUntil, now) + planMs

    /** Bilowga isbarbar-dhigga progress: haddii hore u socday waa la ilaaliyaa, haddii kale hadda. */
    fun newFrom(currentUntil: Long, currentFrom: Long, now: Long): Long =
        if (currentUntil > now && currentFrom in 1L..now) currentFrom else now
}
