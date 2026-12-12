package com.xamse.nuge.core

import com.xamse.nuge.sub.SubClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubClockTest {
    private val d = SubClock.DAY_MS
    private val h = SubClock.HOUR_MS
    private val now = 1_000_000_000_000L

    @Test fun splitAndLabel() {
        val left = 6 * d + 5 * h + 12 * SubClock.MIN_MS
        val s = SubClock.split(left)
        assertEquals(6L, s.days); assertEquals(5L, s.hours); assertEquals(12L, s.minutes)
        assertEquals("6 maalmood · 5 saac · 12 daqiiqo", SubClock.label(left))
        assertEquals("1 maalin · 0 saac · 0 daqiiqo", SubClock.label(d))
        assertEquals("5 saac · 3 daqiiqo", SubClock.label(5 * h + 3 * SubClock.MIN_MS))
    }

    @Test fun dayPlanLastsFull24Hours() {
        val until = SubClock.extend(0L, now, d)
        assertEquals(now + d, until)
        assertTrue(SubClock.active(until, now + d - 1))
        assertFalse(SubClock.active(until, now + d))
    }

    @Test fun stackingAndRestart() {
        val until = SubClock.extend(0L, now, d)
        assertEquals(until + 7 * d, SubClock.extend(until, now + h, 7 * d))
        assertEquals(now + d, SubClock.extend(now - d, now, d))
    }

    @Test fun lastDayWarningAndProgress() {
        assertTrue(SubClock.lastDay(now + 23 * h, now))
        assertFalse(SubClock.lastDay(now + 25 * h, now))
        assertFalse(SubClock.lastDay(now - 1, now))
        assertEquals(0.5f, SubClock.fraction(now, now + 10 * d, now + 5 * d), 0.0001f)
        assertEquals(0f, SubClock.fraction(0, now - 1, now), 0f)
    }
}
