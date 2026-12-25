package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FailNoteTest {
    @Test
    fun failPehchano() {
        assertTrue(FailNote.isFail("Chat nahi khul payi 😕"))
        assertTrue(FailNote.isFail("⚠️ tap kiya par pakka nahi"))
        assertFalse(FailNote.isFail("Torch band ✅"))
    }
}
