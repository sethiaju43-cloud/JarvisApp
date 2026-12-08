package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneScanLogicTest {

    @Test
    fun scanCommands() {
        assertEquals(ScanCmd.SCAN, PhoneScanLogic.parse("phone scan"))
        assertEquals(ScanCmd.SCAN, PhoneScanLogic.parse("Jarvis, phone scan karo"))
        assertEquals(ScanCmd.SCAN, PhoneScanLogic.parse("फोन स्कैन करो"))
        assertEquals(ScanCmd.SCAN, PhoneScanLogic.parse("mere phone ki jaanch karo"))
    }

    @Test
    fun securityCommands() {
        assertEquals(ScanCmd.SECURITY, PhoneScanLogic.parse("virus check karo"))
        assertEquals(ScanCmd.SECURITY, PhoneScanLogic.parse("mere phone mein virus hai kya"))
        assertEquals(ScanCmd.SECURITY, PhoneScanLogic.parse("phone safe hai kya"))
        assertEquals(ScanCmd.SECURITY, PhoneScanLogic.parse("वायरस चेक करो"))
    }

    @Test
    fun questionsAreNotCommands() {
        assertNull(PhoneScanLogic.parse("virus kya hai"))
        assertNull(PhoneScanLogic.parse("malware kya hota hai"))
        assertNull(PhoneScanLogic.parse("virus ka matlab batao"))
        assertNull(PhoneScanLogic.parse("what is a virus"))
    }

    @Test
    fun improveAndSetup() {
        assertEquals(ScanCmd.IMPROVE, PhoneScanLogic.parse("tumhe aur behtar karne ke liye main kya kar sakta hun"))
        assertEquals(ScanCmd.IMPROVE, PhoneScanLogic.parse("tum aur behtar kaise ho sakti ho"))
        assertNull(PhoneScanLogic.parse("awaaz behtar karo tum"))
        assertEquals(ScanCmd.SETUP, PhoneScanLogic.parse("meri galti batao"))
        assertEquals(ScanCmd.SETUP, PhoneScanLogic.parse("mujhse kya mistake ho rahi hai"))
        assertEquals(ScanCmd.SETUP, PhoneScanLogic.parse("setup check karo"))
    }

    @Test
    fun errors() {
        assertEquals(ScanCmd.ERRORS, PhoneScanLogic.parse("error batao"))
        assertEquals(ScanCmd.ERRORS, PhoneScanLogic.parse("kya error aaya"))
        assertEquals(ScanCmd.CLEAR_ERRORS, PhoneScanLogic.parse("error log saaf karo"))
    }

    @Test
    fun normalCommandsAreNotTouched() {
        assertNull(PhoneScanLogic.parse("hotspot on karo"))
        assertNull(PhoneScanLogic.parse("youtube kholo"))
        assertNull(PhoneScanLogic.parse("rahul ko call karo"))
        assertNull(PhoneScanLogic.parse("aaj ka mausam batao"))
        assertNull(PhoneScanLogic.parse("होमवर्क में मदद करो"))
        assertNull(PhoneScanLogic.parse(""))
    }

    @Test
    fun longTextIsIgnored() {
        val long = "phone scan " + "bahut lamba vaakya ".repeat(10)
        assertNull(PhoneScanLogic.parse(long))
    }

    private fun facts(
        perms: Set<String> = emptySet(), installer: String? = null,
        a11y: Boolean = false, admin: Boolean = false, listener: Boolean = false
    ) = AppFacts("p", "App", perms, installer, a11y, admin, listener)

    @Test
    fun riskScoring() {
        assertEquals(0, PhoneScanLogic.riskScore(facts()))
        val sideRisky = facts(perms = setOf("android.permission.READ_SMS"), a11y = true)
        assertEquals(10, PhoneScanLogic.riskScore(sideRisky))
        val storeRisky = facts(perms = setOf("android.permission.READ_SMS"), a11y = true, installer = "com.android.vending")
        assertEquals(4, PhoneScanLogic.riskScore(storeRisky))
        assertTrue(PhoneScanLogic.riskLabel(10).isNotEmpty())
        assertEquals("", PhoneScanLogic.riskLabel(4))
        assertTrue(PhoneScanLogic.riskReasons(sideRisky).size >= 2)
    }

    @Test
    fun trustedInstallers() {
        assertTrue(PhoneScanLogic.isTrustedInstaller("com.android.vending"))
        assertTrue(!PhoneScanLogic.isTrustedInstaller(null))
        assertTrue(!PhoneScanLogic.isTrustedInstaller("com.google.android.packageinstaller"))
    }

    @Test
    fun patchAge() {
        val now = java.time.LocalDate.of(2026, 12, 7).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(14, PhoneScanLogic.patchAgeMonths("2025-10-05", now))
        assertNull(PhoneScanLogic.patchAgeMonths("", now))
        assertNull(PhoneScanLogic.patchAgeMonths("kharab", now))
    }

    @Test
    fun tiles() {
        val found = PhoneScanLogic.matchTiles("Wi-Fi\nBluetooth\nHotspot\nFlashlight\nAuto-rotate")
        assertTrue(found.containsAll(listOf("Wi-Fi", "Bluetooth", "Hotspot", "Torch", "Auto-rotate")))
        assertTrue("NFC" !in found)
    }

    @Test
    fun selfTestCommand() {
        assertEquals(ScanCmd.SELFTEST, PhoneScanLogic.parse("self test"))
        assertEquals(ScanCmd.SELFTEST, PhoneScanLogic.parse("Jarvis, self test karo"))
        assertEquals(ScanCmd.SELFTEST, PhoneScanLogic.parse("सेल्फ टेस्ट करो"))
        assertNull(PhoneScanLogic.parse("test match ka score batao"))
    }
}
