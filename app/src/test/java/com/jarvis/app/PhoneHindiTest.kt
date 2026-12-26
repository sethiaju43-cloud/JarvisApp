package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneHindiTest {
    private fun p(s: String) = OfflineCommands.parse(s)

    @Test
    fun saafHukm() {
        assertEquals("ACTION: BATTERY", p("बैटरी कितनी है"))
        assertEquals("ACTION: SCREENSHOT", p("स्क्रीनशॉट ले लो"))
        assertEquals("ACTION: LOCK", p("फोन लॉक करो"))
        assertEquals("ACTION: VOLUME UP", p("आवाज़ बढ़ाओ"))
        assertEquals("ACTION: VOLUME UP", p("आवाज ब\u095Dाओ"))
        assertEquals("ACTION: VOLUME DOWN", p("आवाज कम करो"))
        assertEquals("ACTION: SETTINGS BLUETOOTH", p("ब्लूटूथ की सेटिंग खोलो"))
        assertEquals("ACTION: SETTINGS WIFI", p("वाईफाई सेटिंग खोलो"))
    }

    @Test
    fun aamBaatNahi() {
        assertNull(p("आवाज कम आ रही है"))
        assertNull(p("स्क्रीनशॉट कहां गया"))
        assertNull(p("आवाज कम मत करो"))
    }
}
