package com.xamse.nuge.core

import com.xamse.nuge.sub.PayLogic
import com.xamse.nuge.sub.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubTest {
    @Test fun twoPlans() {
        assertEquals(listOf(Plan.DAY, Plan.WEEK), Plan.values().toList())
        assertEquals(1.0, Plan.DAY.defPrice, 0.0)
        assertEquals(4.99, Plan.WEEK.defPrice, 0.0)
        assertEquals(24 * 3600_000L, Plan.DAY.ms)
        assertEquals(7 * 24 * 3600_000L, Plan.WEEK.ms)
        assertTrue(Plan.WEEK.note.contains("Khamiis") && Plan.WEEK.note.contains("Jimce"))
        assertEquals(Plan.WEEK, Plan.of("week"))
    }

    @Test fun payCodeAndJudge() {
        assertEquals("*113*705612*4.99#", PayLogic.dial("*113*{NUMBER}*{AMOUNT}#", "705612", 4.99))
        assertEquals("ok", PayLogic.judge("Waxaad u dirtay \$4.99 705612", 4.99, "705612", ""))
        assertEquals("fail", PayLogic.judge("Transaction failed", 4.99, "705612", ""))
        assertEquals("wait", PayLogic.judge("Waxaad u dirtay \$1 705612", 4.99, "705612", ""))
        assertTrue(PayLogic.wrongAmount("Send \$499 to 705612?", 4.99))
    }
}
