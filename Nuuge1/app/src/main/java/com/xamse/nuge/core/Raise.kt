package com.xamse.nuge.core

/** Jaranjarada lacagta: 1,000 -> 10,000 -> 20,000 -> 40,000 -> 60,000 -> 80,000 -> 100,000. */
object Raise {
    const val BASE = 1_000L
    const val DEFAULT_MAX = 100_000L
    private val STEPS = listOf(10_000L, 20_000L, 40_000L, 60_000L, 80_000L, 100_000L)

    /** Jaranjarada number kasta, iyadoo 100,000 uu yahay xadka ugu sarreeya. */
    fun ladder(base: Long = BASE, max: Long = DEFAULT_MAX): List<Long> {
        val start = base.coerceAtLeast(BASE)
        val ceiling = max.coerceAtMost(DEFAULT_MAX)
        return listOf(start) + STEPS.filter { it > start && it <= ceiling }
    }

    /** Guul: hal tallaabo kor; marka xadka la gaaro, isla xadka ku sii joog. */
    fun afterSuccess(paid: Long, base: Long = BASE, max: Long = DEFAULT_MAX): Long {
        val l = ladder(base, max)
        return l.firstOrNull { it > paid } ?: l.last()
    }

    /** Lacag la'aan: hal tallaabo hoos; 1,000 waa xadka ugu hooseeya. */
    fun afterNoFunds(tried: Long, base: Long = BASE, max: Long = DEFAULT_MAX): Long {
        val l = ladder(base, max)
        return l.lastOrNull { it < tried } ?: l.first()
    }
}
