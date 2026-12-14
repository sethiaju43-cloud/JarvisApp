package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsAppThirdTest {

    @Test
    fun commandWordsAreRemovedFromName() {
        assertEquals("", WhatsAppLogic.cleanName("ओपन करो"))
        assertEquals("", WhatsAppLogic.cleanName("  open karo "))
        assertEquals("मिताली सेटिंग", WhatsAppLogic.cleanName("मिताली सेटिंग"))
        assertEquals("Mitali Shetty", WhatsAppLogic.cleanName("Mitali Shetty ka"))
    }
}
