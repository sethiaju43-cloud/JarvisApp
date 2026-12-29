package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyBunchLogicTest {
    @Test fun todna() = assertEquals(
        listOf("gsk_aaaaaaaaaaaaaaaa", "AIzabbbbbbbbbbbbbbbb"),
        KeyBunchLogic.split("gsk_aaaaaaaaaaaaaaaa\n AIzabbbbbbbbbbbbbbbb, gsk_aaaaaaaaaaaaaaaa ok")
    )

    @Test fun company() {
        assertEquals("Google Gemini", KeyBunchLogic.company("AQ.abc"))
        assertEquals("OpenRouter", KeyBunchLogic.company("sk-or-abc"))
        assertNull(KeyBunchLogic.company("abcdef"))
    }

    @Test fun agli() {
        assertEquals("b", KeyBunchLogic.next(listOf("a", "b"), "a"))
        assertEquals("a", KeyBunchLogic.next(listOf("a", "b"), "b"))
        assertNull(KeyBunchLogic.next(listOf("a"), "a"))
    }
}
