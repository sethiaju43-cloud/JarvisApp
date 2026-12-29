package com.jarvis.app

import com.jarvis.app.FileCmdLogic.Act
import com.jarvis.app.FileCmdLogic.Cmd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileCmdTest {
    @Test
    fun hukm() {
        assertEquals(Cmd(Act.FOLDER, listOf("Download")), FileCmdLogic.parse("download folder open karo"))
        assertEquals(Cmd(Act.FOLDER, listOf("Download")), FileCmdLogic.parse("डाउनलोड फोल्डर खोलो"))
        assertEquals(Cmd(Act.OPEN, listOf("resume")), FileCmdLogic.parse("meri resume file kholo"))
        assertEquals(Cmd(Act.DELETE, listOf("bill")), FileCmdLogic.parse("bill wali file delete karo"))
        assertEquals(Ustad.FILE, JobDesk.pick("resume file delete karo"))
    }

    @Test
    fun doosreHukmNahi() {
        for (s in listOf("file manager kholo", "youtube kholo", "camera kholo", "resume file delete mat karo", "torch band karo")) {
            assertNull(s, FileCmdLogic.parse(s))
        }
    }

    @Test
    fun jawab() {
        assertEquals(1, FileCmdLogic.pick("2", 4))
        assertEquals(0, FileCmdLogic.pick("पहले वाला", 4))
        assertNull(FileCmdLogic.pick("2 minute ka timer", 4))
        assertTrue(FileCmdLogic.yes("haan"))
        assertFalse(FileCmdLogic.yes("nahi"))
        assertTrue(FileCmdLogic.no("rehne do"))
    }

    @org.junit.Test
    fun whatsappBhejna() {
        org.junit.Assert.assertEquals(Cmd(Act.SEND, listOf("resume")), FileCmdLogic.parse("meri resume file whatsapp par bhejo"))
        org.junit.Assert.assertEquals(Cmd(Act.SEND, listOf("bill")), FileCmdLogic.parse("bill wali फाइल रमेश को व्हाट्सएप पर भेज दो"))
        org.junit.Assert.assertNull(FileCmdLogic.parse("ramesh ko whatsapp bhejo ki file mil gayi"))
        org.junit.Assert.assertNull(FileCmdLogic.parse("ramesh ko whatsapp par hello bhejo"))
    }
}
