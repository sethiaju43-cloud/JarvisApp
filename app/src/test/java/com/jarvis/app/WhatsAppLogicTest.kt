package com.jarvis.app

import org.junit.Assert.assertFalse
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
}
