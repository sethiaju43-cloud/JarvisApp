package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupCheckTest {
    @Test
    fun hukmAurList() {
        assertTrue(SetupCheckLogic.wants("pehli jaanch karo"))
        assertTrue(SetupCheckLogic.wants("पहली जांच"))
        assertFalse(SetupCheckLogic.wants("phone ki jaanch"))
        val r = SetupCheckLogic.format(listOf(SetupCheckLogic.Door("Camera", false, "Allow")), 5, "2.0")
        assertTrue(r.contains("Camera → Allow"))
    }

    @Test
    fun copyPadho() {
        for (s in listOf("copy kiya hua padho", "copy kiya hun usko padho", "कॉपी किया हूं उसको पढ़ो", "कॉपी किया हुआ टेक्स्ट पढ़ो")) {
            assertEquals(s, Ustad.COPY, JobDesk.pick(s))
        }
    }
}
