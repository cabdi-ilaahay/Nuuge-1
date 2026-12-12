package com.xamse.nuge.core

data class Candidate(val id: Long, val status: NumberStatus, val lastAttempt: Long)

object Rotation {

    private const val CYCLE = 3

    fun next(
        all: List<Candidate>,
        turn: Long,
        blocked: Set<Long> = emptySet(),
        random: kotlin.random.Random? = null
    ): Candidate? {
        val eligible = all.filter { it.status != NumberStatus.UNWORK && it.id !in blocked }
        val (noFunds, priority) = eligible.partition { it.status == NumberStatus.NO_FUNDS }
        val first = if (turn % CYCLE == (CYCLE - 1).toLong()) noFunds else priority
        val pool = first.ifEmpty { if (first === noFunds) priority else noFunds }
        if (random != null) {

            val last = pool.maxByOrNull { it.lastAttempt }
            val choices = if (pool.size > 1 && last != null && last.lastAttempt > 0) pool.filter { it.id != last.id } else pool
            return choices.randomOrNull(random)
        }

        return pool.minWithOrNull(compareBy<Candidate> { it.lastAttempt }.thenBy { it.id })
    }
}
