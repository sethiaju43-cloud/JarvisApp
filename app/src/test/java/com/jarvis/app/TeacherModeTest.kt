package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeacherModeTest {
    @Test
    fun teacherChaluBand() {
        assertEquals("teacher", PersonaSwitch.parse("teacher mode on karo"))
        assertEquals("teacher", PersonaSwitch.parse("टीचर मोड ऑन"))
        assertEquals("girlfriend", PersonaSwitch.parse("teacher mode band karo"))
        assertNull(PersonaSwitch.parse("teacher mode kya hai"))
        assertEquals("boss", PersonaSwitch.parse("boss mode on"))
    }
}
