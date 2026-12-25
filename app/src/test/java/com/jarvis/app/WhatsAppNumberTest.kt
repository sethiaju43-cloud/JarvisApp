package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppNumberTest {
    private val names = listOf("Ravi VERMA 2", "Ravi Verma")

    @Test
    fun numberSeChuno() {
        assertEquals(names[0], WhatsAppLogic.chooseByNumber(names, "पहले वाला जो है उसको ओपन करो"))
        assertEquals(names[1], WhatsAppLogic.chooseByNumber(names, "doosra wala"))
        assertNull(WhatsAppLogic.chooseByNumber(names, "teesra wala"))
        assertNull(WhatsAppLogic.chooseByNumber(names, "pehle torch band karo"))
    }

    @Test
    fun faltuRowHatao() {
        assertTrue(WhatsAppLogic.isAvatarRow("Ravi Verma picture, Disappearing messages on"))
        assertTrue(WhatsAppLogic.isNoticeRow("Ravi Verma uses a default timer for disappearing m…"))
        assertFalse(WhatsAppLogic.isNoticeRow("Ravi Verma"))
        assertEquals("", WhatsAppLogic.cleanName("उसका"))
    }
}
