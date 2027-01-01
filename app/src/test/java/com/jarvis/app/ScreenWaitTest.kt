package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenWaitTest {
    @Test
    fun taiyaarHoteHiAageBadhta() {
        var tries = 0
        assertTrue(ScreenWait.until(1000L, 1L) { ++tries == 3 })
    }

    @Test
    fun samayKhatamHoneParFalse() {
        assertFalse(ScreenWait.until(20L, 5L) { false })
    }
}
