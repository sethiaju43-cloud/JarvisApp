package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorLogLogicTest {

    @Test
    fun redactHidesLongKeys() {
        val s = ErrorLogLogic.redact("Bad key sk-abcdefghijklmnopqrstuvwxyz123456 mila")
        assertTrue(!s.contains("abcdefghijklmnopqrstuvwxyz"))
        assertTrue(s.contains("***"))
    }

    @Test
    fun appendKeepsOnlyLastCap() {
        var json = ""
        for (i in 1..10) json = ErrorLogLogic.append(json, ErrEntry(i.toLong(), "t", "m$i"), 5)
        val list = ErrorLogLogic.parse(json)
        assertEquals(5, list.size)
        assertEquals("m6", list.first().msg)
        assertEquals("m10", list.last().msg)
    }

    @Test
    fun badJsonDoesNotCrash() {
        assertEquals(0, ErrorLogLogic.parse("{kharab").size)
        val json = ErrorLogLogic.append("{kharab", ErrEntry(1L, "t", "m"))
        assertEquals(1, ErrorLogLogic.parse(json).size)
    }

    @Test
    fun messageIsTrimmed() {
        val json = ErrorLogLogic.append("", ErrEntry(1L, "t", "x".repeat(1000)))
        assertTrue(ErrorLogLogic.parse(json).first().msg.length <= ErrorLogLogic.MAX_MSG)
    }
}
