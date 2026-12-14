package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppSecondRoundTest {

    @Test
    fun avatarRowIsNotAContact() {
        assertTrue(WhatsAppLogic.isAvatarRow("MITALI SETHI picture"))
        assertTrue(WhatsAppLogic.isAvatarRow("Rahul profile photo"))
        assertFalse(WhatsAppLogic.isAvatarRow("MITALI SETHI"))
        assertFalse(WhatsAppLogic.isAvatarRow(null))
    }

    @Test
    fun complaintIsNotCancel() {
        assertTrue(WhatsAppLogic.isCancel("नहीं"))
        assertTrue(WhatsAppLogic.isCancel("nahi nahi"))
        assertTrue(WhatsAppLogic.isCancel("cancel karo"))
        assertFalse(WhatsAppLogic.isCancel("काम नहीं हुआ"))
        assertFalse(WhatsAppLogic.isCancel("yahi nahi hai bhai dusra wala"))
    }

    @Test
    fun openWords() {
        assertTrue(WhatsAppLogic.isOpenWord("चैट ओपन करो"))
        assertTrue(WhatsAppLogic.isOpenWord("chat kholo"))
        assertFalse(WhatsAppLogic.isOpenWord("kaam ho gaya"))
    }

    @Test
    fun profileWord() {
        assertTrue(WhatsAppLogic.isProfileWord("मिताली का प्रोफाइल ओपन करो"))
        assertTrue(WhatsAppLogic.isProfileWord("show profile please"))
        assertFalse(WhatsAppLogic.isProfileWord("chat kholo"))
    }
}
