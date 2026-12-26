package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class ReminderHindiTest {
    private val now = 1800000000000L
    private val tz = TimeZone.getTimeZone("UTC")

    private fun add(s: String): ReminderCommand.Add {
        val r = ReminderLogic.parse(s, now, tz)
        assertTrue("Add nahi mila: $s", r is ReminderCommand.Add)
        return r as ReminderCommand.Add
    }

    @Test
    fun hindiSamay() {
        assertEquals(now + 120000L, add("2 मिनट बाद पानी पीने की याद दिलाना").whenMs)
        assertEquals(now + 120000L, add("दो मिनट बाद पानी पीने की याद दिलाना").whenMs)
        assertEquals(now + 1800000L, add("आधे घंटे बाद याद दिला देना").whenMs)
        assertEquals(now + 300000L, add("पांच मिनट में रिमाइंडर लगाओ").whenMs)
        assertEquals(now + 86400000L, add("कल सुबह आठ बजे याद दिलाना").whenMs)
    }
}
