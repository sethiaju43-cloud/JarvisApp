package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuietMessageTest {
    private val read = NotificationLogic.Command.READ_MESSAGES

    @Test
    fun quietMode() {
        assertEquals(true, QuietLogic.command("quiet mode on karo"))
        assertEquals(true, QuietLogic.command("क्वाइट मोड ऑन करो"))
        assertEquals(false, QuietLogic.command("quiet mode band karo"))
        assertNull(QuietLogic.command("quiet mode on mat karo"))
        assertNull(QuietLogic.command("silent mode on karo"))
    }

    @Test
    fun meraMessage() {
        assertEquals(read, NotificationLogic.parseCommand("mere messages padho"))
        assertEquals(read, NotificationLogic.parseCommand("मेरे मैसेज पढ़ो"))
        assertEquals(read, NotificationLogic.parseCommand("मेरे मैसेज प\u095Dो"))
        assertNull(NotificationLogic.parseCommand("Rahul ka message padho"))
        assertNull(NotificationLogic.parseCommand("Rahul ko message bhejo"))
    }
}
