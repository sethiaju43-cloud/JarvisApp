package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CharactersLogicTest {
    @Test fun activeFollowsFloatingSwitch() {
        assertEquals(1, CharactersLogic.active(false, 2))
        assertEquals(1, CharactersLogic.active(true, 1))
        assertEquals(2, CharactersLogic.active(true, 2))
    }

    @Test fun firstCharacterKeepsOldNames() {
        assertEquals("jarvis_chat", CharactersLogic.chatPrefs(1))
        assertEquals("jarvis_mem", CharactersLogic.memPrefs(1))
        assertEquals("jarvis_chat_c2", CharactersLogic.chatPrefs(2))
        assertEquals("jarvis_mem_c2", CharactersLogic.memPrefs(2))
    }

    @Test fun lineEmptyWhenNothingSet() {
        assertEquals("", CharactersLogic.line("", ""))
        assertEquals("", CharactersLogic.line("  ", "\n "))
    }

    @Test fun lineHasNameAndPersona() {
        val l = CharactersLogic.line("Yuki", "dost jaisi,\nthodi mazaakiya.")
        assertTrue(l.contains("Tumhara naam Yuki hai."))
        assertTrue(l.contains("dost jaisi, thodi mazaakiya."))
        assertTrue(!l.contains("\n"))
        assertTrue(l.endsWith(" "))
    }

    @Test fun lineIsCapped() {
        assertTrue(CharactersLogic.line("x".repeat(100), "y".repeat(2000)).length < 700)
    }
}
