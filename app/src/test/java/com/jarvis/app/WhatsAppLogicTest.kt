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
        assertEquals("Mitali Sharma", WhatsAppLogic.pick(names, "Mitali Sharma"))
        assertNull(WhatsAppLogic.pick(names, "mitali setti"))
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

    @Test
    fun soundAlikeNameIsNeverOpenedDirectly() {
        // Asli galti: "shetty" bola, par "SETHI" seedha khul gaya
        assertNull(WhatsAppLogic.pick(listOf("MITALI SETHI"), "mitali setti"))
    }

    @Test
    fun singleSoundAlikeAsksWithName() {
        val m = WhatsAppLogic.chooseMessage(listOf("MITALI SETHI"), "mitali setti")
        assertTrue(m.contains("MITALI SETHI"))
        assertTrue(m.contains("haan"))
    }

    @Test
    fun yesAndNo() {
        assertTrue(WhatsAppLogic.isYes("haan"))
        assertTrue(WhatsAppLogic.isYes("हाँ"))
        assertTrue(WhatsAppLogic.isYes("haan yehi"))
        assertFalse(WhatsAppLogic.isYes("nahi"))
        assertTrue(WhatsAppLogic.isNo("नहीं"))
        assertTrue(WhatsAppLogic.isNo("nahi nahi"))
        assertFalse(WhatsAppLogic.isYes("mitali shetty kholo"))
        assertFalse(WhatsAppLogic.isNo("mitali shetty kholo"))
    }

    @Test
    fun voiceLabelIsNotSend() {
        assertTrue(WhatsAppLogic.isVoiceLabel("Voice message"))
        assertTrue(WhatsAppLogic.isVoiceLabel("वॉइस मैसेज"))
        assertFalse(WhatsAppLogic.isVoiceLabel("Send"))
        assertFalse(WhatsAppLogic.isVoiceLabel(""))
        assertFalse(WhatsAppLogic.isVoiceLabel(null))
    }

    @Test
    fun longYesSentenceIsYes() {
        assertTrue(WhatsAppLogic.isYes("यही तो है भाई यही खोल दो जो दिख रहा है"))
        assertTrue(WhatsAppLogic.isYes("yahi to hai bhai yahi khol do"))
        assertFalse(WhatsAppLogic.isYes("yahi nahi hai bhai dusra wala"))
        assertTrue(WhatsAppLogic.isNo("yahi nahi hai bhai dusra wala"))
    }

    @Test
    fun statusRowIsNotAChat() {
        assertTrue(WhatsAppLogic.isStatusRow("MITALI SETHI's status. 0 new updates"))
        assertFalse(WhatsAppLogic.isStatusRow("MITALI SETHI"))
        assertFalse(WhatsAppLogic.isStatusRow(null))
    }

    @Test
    fun messageBoxHint() {
        assertTrue(WhatsAppLogic.isMessageBoxHint("Message"))
        assertFalse(WhatsAppLogic.isMessageBoxHint("Search…"))
        assertFalse(WhatsAppLogic.isMessageBoxHint(null))
    }
}
