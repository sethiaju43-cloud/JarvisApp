package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRulesTest {

    private fun decide(
        number: String, known: Boolean = false, prefixes: List<String> = listOf("140"),
        numbers: List<String> = emptyList(), night: Boolean = false, canKnow: Boolean = true, hour: Int = 12
    ) = CallRules.decide(number, known, prefixes, numbers, night, canKnow, hour)

    @Test
    fun nationalNumbers() {
        assertEquals("9876543210", CallRules.national("+91 98765 43210"))
        assertEquals("9876543210", CallRules.national("0091-98765-43210"))
        assertEquals("9876543210", CallRules.national("919876543210"))
        assertEquals("9876543210", CallRules.national("09876543210"))
        assertEquals("1409123456", CallRules.national("1409123456"))
    }

    @Test
    fun telemarketerPrefixIsRejected() {
        assertEquals(CallDecision.REJECT, decide("1409123456"))
        assertEquals(CallDecision.REJECT, decide("+911409123456"))
        assertEquals(CallDecision.ALLOW, decide("9876543210"))
    }

    @Test
    fun contactsAreAlwaysAllowed() {
        assertEquals(CallDecision.ALLOW, decide("1409123456", known = true))
        assertEquals(CallDecision.ALLOW, decide("9876543210", known = true, night = true, hour = 2))
    }

    @Test
    fun blockedNumberInAnyFormat() {
        val list = listOf("98765 43210")
        assertEquals(CallDecision.REJECT, decide("+919876543210", numbers = list))
        assertEquals(CallDecision.REJECT, decide("09876543210", numbers = list))
        assertEquals(CallDecision.ALLOW, decide("9876543211", numbers = list))
    }

    @Test
    fun nightSilencesUnknownOnly() {
        assertEquals(CallDecision.SILENCE, decide("9876543210", night = true, hour = 23))
        assertEquals(CallDecision.SILENCE, decide("", night = true, hour = 3))
        assertEquals(CallDecision.ALLOW, decide("9876543210", night = true, hour = 12))
        assertEquals(CallDecision.ALLOW, decide("9876543210", night = false, hour = 23))
    }

    @Test
    fun withoutContactsPermissionNightRuleDoesNotRun() {
        assertEquals(CallDecision.ALLOW, decide("9876543210", night = true, canKnow = false, hour = 23))
    }

    @Test
    fun nightWindowCrossesMidnight() {
        assertTrue(CallRules.inNight(22, 22, 7))
        assertTrue(CallRules.inNight(0, 22, 7))
        assertTrue(CallRules.inNight(6, 22, 7))
        assertFalse(CallRules.inNight(7, 22, 7))
        assertFalse(CallRules.inNight(15, 22, 7))
        assertTrue(CallRules.inNight(2, 1, 5))
        assertFalse(CallRules.inNight(5, 1, 5))
        assertFalse(CallRules.inNight(3, 4, 4))
    }

    @Test
    fun tooShortPrefixesAreIgnored() {
        assertEquals(listOf("140", "1800", "+92"), CallRules.list("140, 1800;+92 9 14 +9"))
        assertTrue(CallRules.list("").isEmpty())
    }
}
