package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockHindiTest {
    @Test
    fun hindiTimer() {
        assertEquals("ACTION: TIMER 300", OfflineCommands.parse("पांच मिनट का टाइमर लगाओ"))
        assertEquals("ACTION: TIMER 120", OfflineCommands.parse("2 मिनट का टाइमर लगा दो"))
        assertEquals("ACTION: TIMER 1800", OfflineCommands.parse("आधे घंटे का टाइमर लगाओ"))
    }

    @Test
    fun hindiAlarm() {
        assertEquals("ACTION: ALARM 06:00", OfflineCommands.parse("सुबह 6 बजे का अलार्म लगाओ"))
        assertEquals("ACTION: ALARM 17:00", OfflineCommands.parse("शाम को पांच बजे का अलार्म लगा दो"))
    }
}
