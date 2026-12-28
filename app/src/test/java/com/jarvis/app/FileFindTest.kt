package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileFindTest {
    @Test
    fun naamNikalo() {
        assertEquals(listOf("resume"), FileFindLogic.query("meri resume file kahan hai"))
        assertEquals(listOf("resume"), FileFindLogic.query("मेरी रिज्यूम फाइल कहां है"))
        assertEquals(listOf("bill"), FileFindLogic.query("bill wali file dhoondho"))
        assertEquals(emptyList<String>(), FileFindLogic.query("file kahan hai"))
        assertTrue(FileFindLogic.matches("My_Resume_2026.pdf", listOf("resume")))
        assertEquals(Ustad.FILE, JobDesk.pick("meri resume file kahan hai"))
    }

    @Test
    fun doosreHukmNahi() {
        for (s in listOf("file manager kahan hai", "resume file delete karo", "resume file bhejo", "torch kahan hai", "file kaise banate hain")) {
            assertNull(s, FileFindLogic.query(s))
        }
    }
}
