package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiAutomationLogicTest {
    @Test fun cleansSsid() {
        assertEquals("Ghar", WifiAutomationLogic.cleanSsid("\"Ghar\""))
        assertEquals("", WifiAutomationLogic.cleanSsid("<unknown ssid>"))
        assertEquals("", WifiAutomationLogic.cleanSsid("0x"))
        assertEquals("", WifiAutomationLogic.cleanSsid(null))
        assertEquals("Ghar 5G", WifiAutomationLogic.cleanSsid("  \"Ghar 5G\" "))
    }

    @Test fun sameNetworkIgnoresCase() {
        assertTrue(WifiAutomationLogic.sameNetwork("Ghar", " ghar "))
        assertFalse(WifiAutomationLogic.sameNetwork("", "Ghar"))
        assertFalse(WifiAutomationLogic.sameNetwork("Ghar", ""))
        assertFalse(WifiAutomationLogic.sameNetwork("Office", "Ghar"))
    }

    @Test fun shouldRunRules() {
        val gap = WifiAutomationLogic.MIN_GAP_MS
        assertTrue(WifiAutomationLogic.shouldRun(true, "Ghar", "Namaste", "ghar", 10 * gap, 0L))
        assertFalse(WifiAutomationLogic.shouldRun(false, "Ghar", "Namaste", "Ghar", 10 * gap, 0L))
        assertFalse(WifiAutomationLogic.shouldRun(true, "Ghar", " ", "Ghar", 10 * gap, 0L))
        assertFalse(WifiAutomationLogic.shouldRun(true, "Ghar", "Namaste", "Office", 10 * gap, 0L))
        assertFalse(WifiAutomationLogic.shouldRun(true, "Ghar", "Namaste", "", 10 * gap, 0L))
        assertFalse(WifiAutomationLogic.shouldRun(true, "Ghar", "Namaste", "Ghar", 10 * gap, 10 * gap - 1000))
        assertTrue(WifiAutomationLogic.shouldRun(true, "Ghar", "Namaste", "Ghar", 10 * gap, 10 * gap - gap))
    }
}
