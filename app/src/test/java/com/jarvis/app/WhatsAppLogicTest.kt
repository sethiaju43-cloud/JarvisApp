package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppLogicTest {

    @Test
    fun sendLabelEnglishAndHindi() {
        assertTrue(WhatsAppLogic.isSendLabel("Send"))
        assertTrue(WhatsAppLogic.isSendLabel("  send "))
        assertTrue(WhatsAppLogic.isSendLabel("भेजें"))
    }

    @Test
    fun otherLabelsAreNotSend() {
        assertFalse(WhatsAppLogic.isSendLabel("Voice message"))
        assertFalse(WhatsAppLogic.isSendLabel("Send to"))
        assertFalse(WhatsAppLogic.isSendLabel(""))
        assertFalse(WhatsAppLogic.isSendLabel(null))
    }

    @Test
    fun whatsappPackages() {
        assertTrue(WhatsAppLogic.isWhatsAppPackage("com.whatsapp"))
        assertTrue(WhatsAppLogic.isWhatsAppPackage("com.whatsapp.w4b"))
        assertFalse(WhatsAppLogic.isWhatsAppPackage("com.google.android.gm"))
        assertFalse(WhatsAppLogic.isWhatsAppPackage(null))
    }

    @Test
    fun ambiguousMessageListsNames() {
        val m = WhatsAppLogic.ambiguousMessage(listOf("Rahul Sharma", "Rahul Verma"))
        assertTrue(m.contains("Rahul Sharma"))
        assertTrue(m.contains("Rahul Verma"))
    }

    @Test
    fun skeletonMatchesHindiSpelling() {
        assertEquals(WhatsAppLogic.skeleton("shetty"), WhatsAppLogic.skeleton("setti"))
        assertFalse(WhatsAppLogic.skeleton("sharma") == WhatsAppLogic.skeleton("setti"))
    }

    @Test
    fun matchesAllWordsWorks() {
        assertTrue(WhatsAppLogic.matchesAllWords("Mitali Shetty", listOf("mitali")))
        assertTrue(WhatsAppLogic.matchesAllWords("Mitali Shetty", listOf("mitali", "setti")))
        assertFalse(WhatsAppLogic.matchesAllWords("Mitali Sharma", listOf("mitali", "setti")))
        assertFalse(WhatsAppLogic.matchesAllWords("Mitali Shetty", emptyList()))
    }

    @Test
    fun singleResultIsPickedDirectly() {
        assertEquals("Mitali Shetty", WhatsAppLogic.pick(listOf("Mitali Shetty"), "mitali"))
    }

    @Test
    fun fullNameChoosesAmongTwo() {
        val names = listOf("Mitali Shetty", "Mitali Sharma")
        assertEquals("Mitali Shetty", WhatsAppLogic.pick(names, "mitali setti"))
        assertEquals("Mitali Sharma", WhatsAppLogic.pick(names, "Mitali Sharma"))
    }

    @Test
    fun onlyFirstNameMustAsk() {
        val names = listOf("Mitali Shetty", "Mitali Sharma")
        assertNull(WhatsAppLogic.pick(names, "mitali"))
    }

    @Test
    fun answerPicksOneName() {
        val names = listOf("Mitali Shetty", "Mitali Sharma")
        assertEquals("Mitali Shetty", WhatsAppLogic.chooseFrom(names, "shetty wali"))
        assertNull(WhatsAppLogic.chooseFrom(names, "mitali"))
        assertNull(WhatsAppLogic.chooseFrom(emptyList(), "mitali"))
    }
}
