package com.xamse.nuge.core

data class Candidate(val id: Long, val status: NumberStatus, val lastAttempt: Long)

object Rotation {
    /** 3-dii fursadood: 2 Successful/cusub, 1 No Funds. */
    private const val CYCLE = 3

    /**
     * @param turn tirada transaction-nada hore ee la isku dayay (database-ka ayay ku keydsan tahay)
     * @param blocked numbers-ka leh transaction aan weli la xallin
     */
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
            // Random: mid kasta oo ku jira pool-ka, laakiin kii ugu dambeeyay ee la isku dayay
            // isla markiiba mar kale lama dooranayo (haddii ay jiraan kuwo kale).
            val last = pool.maxByOrNull { it.lastAttempt }
            val choices = if (pool.size > 1 && last != null && last.lastAttempt > 0) pool.filter { it.id != last.id } else pool
            return choices.randomOrNull(random)
        }
        // Kii ugu muddada dheeraa ayaa xiga, markaa midna lama boodo.
        return pool.minWithOrNull(compareBy<Candidate> { it.lastAttempt }.thenBy { it.id })
    }
}
