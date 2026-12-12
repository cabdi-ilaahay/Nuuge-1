package com.xamse.nuge.core

object Raise {
    const val BASE = 10_000L
    const val DEFAULT_MAX = 100_000L
    const val ABSOLUTE_MAX = 1_000_000L
    private const val EXTRA_STEP = 20_000L
    private val STEPS = listOf(10_000L, 20_000L, 40_000L, 60_000L, 80_000L, 100_000L)

    fun clampMax(max: Long): Long = max.coerceIn(BASE, ABSOLUTE_MAX)

    fun ladder(base: Long = BASE, max: Long = DEFAULT_MAX): List<Long> {
        val start = base.coerceAtLeast(BASE)
        val ceiling = clampMax(max)
        val extra = generateSequence(STEPS.last() + EXTRA_STEP) { it + EXTRA_STEP }
            .takeWhile { it <= ceiling }
            .toList()
        val steps = (STEPS + extra).filter { it <= ceiling }.toMutableList()
        if (ceiling !in steps) steps.add(ceiling)
        return listOf(start) + steps.filter { it > start }
    }

    fun afterSuccess(paid: Long, base: Long = BASE, max: Long = DEFAULT_MAX): Long {
        val l = ladder(base, max)
        return l.firstOrNull { it > paid } ?: l.last()
    }

    fun afterNoFunds(tried: Long, base: Long = BASE, max: Long = DEFAULT_MAX): Long =
        ladder(base, max).first()
}
