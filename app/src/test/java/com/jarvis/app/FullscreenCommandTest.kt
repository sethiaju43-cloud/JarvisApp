package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FullscreenCommandTest {
    @Test
    fun fullScreenSamajhta() {
        assertTrue(FullscreenCommand.matches("फुल स्क्रीन कर दो वीडियो को"))
        assertTrue(FullscreenCommand.matches("video full screen karo"))
        assertFalse(FullscreenCommand.matches("full screen band karo"))
        assertFalse(FullscreenCommand.matches("full screen kya hota hai"))
    }

    @Test
    fun pyaarSeBolaTorchBhiChalta() {
        assertNotNull(FastPhoneLogic.parse("और डार्लिंग टॉर्च ऑन करना"))
    }
}
