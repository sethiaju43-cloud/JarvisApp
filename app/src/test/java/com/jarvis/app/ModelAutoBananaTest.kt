package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelAutoBananaTest {

    @Test
    fun imageModelsAreNotChatModels() {
        assertFalse(ModelAuto.isChatModel("gemini", "gemini-nano-banana-2.1"))
        assertFalse(ModelAuto.isChatModel("gemini", "gemini-nano-banana-3"))
    }

    @Test
    fun normalFlashModelStaysChatModel() {
        assertTrue(ModelAuto.isChatModel("gemini", "gemini-3.8-flash"))
    }
}
