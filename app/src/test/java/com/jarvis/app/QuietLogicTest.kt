package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietLogicTest {
    @Test fun parsesTimes() {
        assertEquals(22 * 60, QuietLogic.minutes("22:00", 0))
        assertEquals(7 * 60 + 30, QuietLogic.minutes(" 7:30 ", 0))
        assertEquals(123, QuietLogic.minutes("abc", 123))
        assertEquals(23 * 60 + 59, QuietLogic.minutes("99:99", 0))
        assertEquals("07:05", QuietLogic.fmt(7 * 60 + 5))
        assertEquals("00:00", QuietLogic.fmt(1440))
    }

    @Test fun windowCrossesMidnight() {
        val from = 22 * 60; val to = 7 * 60
        assertTrue(QuietLogic.inWindow(23 * 60, from, to))
        assertTrue(QuietLogic.inWindow(2 * 60, from, to))
        assertTrue(QuietLogic.inWindow(22 * 60, from, to))
        assertFalse(QuietLogic.inWindow(7 * 60, from, to))
        assertFalse(QuietLogic.inWindow(12 * 60, from, to))
    }

    @Test fun windowSameDayAndEmpty() {
        assertTrue(QuietLogic.inWindow(13 * 60, 13 * 60, 15 * 60))
        assertFalse(QuietLogic.inWindow(15 * 60, 13 * 60, 15 * 60))
        assertFalse(QuietLogic.inWindow(600, 600, 600))
    }

    @Test fun volumeFactor() {
        assertEquals(1f, QuietLogic.factor(false, true, 30), 0f)
        assertEquals(1f, QuietLogic.factor(true, false, 30), 0f)
        assertEquals(0.5f, QuietLogic.factor(true, true, 50), 0.0001f)
        assertEquals(0.05f, QuietLogic.factor(true, true, 0), 0.0001f)
        assertEquals(1f, QuietLogic.factor(true, true, 300), 0f)
    }
}
