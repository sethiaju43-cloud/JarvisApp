package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsMapTest {
    @Test
    fun settingPehchano() {
        assertEquals("Battery", SettingsMapLogic.find("battery setting kahan hai")?.title)
        assertEquals("Battery saver", SettingsMapLogic.find("battery saver setting kholo")?.title)
        assertEquals("Wi-Fi", SettingsMapLogic.find("वाईफाई की सेटिंग खोलो")?.title)
        assertEquals("Sound", SettingsMapLogic.find("phone ki ringtone ki setting kahan hai")?.title)
        assertTrue(SettingsMapLogic.wantsList("settings ka naksha"))
        assertEquals(Ustad.SETTING, JobDesk.pick("display setting kholo"))
    }

    @Test
    fun doosriBaatNahi() {
        for (s in listOf("whatsapp ki setting kholo", "bluetooth on karo", "battery kitni hai", "meri location kahan hai", "setting kaise karte hain")) {
            assertNull(s, SettingsMapLogic.find(s))
        }
    }
}
