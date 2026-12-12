package com.xamse.nuge.core

object Raise {
    const val BASE = 10_000L
    const val DEFAULT_MAX = 100_000L
    private val STEPS = listOf(10_000L, 20_000L, 40_000L, 60_000L, 80_000L, 100_000L)

    fun ladder(base: Long = BASE, max: Long = DEFAULT_MAX): List<Long> {
        val start = base.coerceAtLeast(BASE)
        val ceiling = max.coerceAtMost(DEFAULT_MAX)
        return listOf(start) + STEPS.filter { it > start && it <= ceiling }
    }

    fun afterSuccess(paid: Long, base: Long = BASE, max: Long = DEFAULT_MAX): Long {
        val l = ladder(base, max)
        return l.firstOrNull { it > paid } ?: l.last()
    }

    fun afterNoFunds(tried: Long, base: Long = BASE, max: Long = DEFAULT_MAX): Long =
        ladder(base, max).first()
}
