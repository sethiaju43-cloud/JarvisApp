package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TapCheckTest {

    @Test
    fun changedNeedsBothFingerprints() {
        assertNull(TapCheck.changed(0, 5))
        assertNull(TapCheck.changed(5, 0))
        assertEquals(false, TapCheck.changed(7, 7))
        assertEquals(true, TapCheck.changed(7, 8))
    }

    @Test
    fun unchangedScreenBecomesSoftFailure() {
        val r = TapCheck.withVerdict("'MITALI SETHI' dabaa diya! \uD83D\uDC46", false)
        assertTrue(r.contains("screen badli nahi"))
        assertTrue(TaskLogic.isFailure(r))
        assertFalse(r.contains("\uD83D\uDC46"))
    }

    @Test
    fun changedScreenConfirmsTap() {
        val r = TapCheck.withVerdict("'Send' dabaa diya! \uD83D\uDC46", true)
        assertTrue(r.contains("screen badli"))
        assertFalse(TaskLogic.isFailure(r))
    }

    @Test
    fun unknownKeepsTextAsIs() {
        val t = "'X' dabaa diya! \uD83D\uDC46"
        assertEquals(t, TapCheck.withVerdict(t, null))
    }

    @Test
    fun alreadyFailedResultIsNotTouched() {
        val t = "'X' nahi mila \uD83D\uDE15"
        assertEquals(t, TapCheck.withVerdict(t, false))
        assertEquals(t, TapCheck.withVerdict(t, true))
    }

    @Test
    fun laterLinesAreKept() {
        val t = "Tap kar diya #3: OK\n[SCREEN NOW]\nHome"
        val r = TapCheck.withVerdict(t, false)
        assertTrue(r.endsWith("\n[SCREEN NOW]\nHome"))
        assertTrue(r.startsWith("Tap kar diya #3: OK par screen badli nahi"))
    }
}
