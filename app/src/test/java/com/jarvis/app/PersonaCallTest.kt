package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonaCallTest {
    private fun check(want: String, vararg said: String) {
        for (s in said) assertEquals(s, want, PersonaSwitch.parse(s))
    }

    @Test
    fun naamSeBulao() {
        check("teacher", "teacher ko bulao", "teacher se baat karni hai", "master ji ko bulao", "master ko bhejo",
            "Teacher ko bhejo", "टीचर को बुलाओ", "मास्टर जी को बुलाओ", "टीचर से बात करनी है", "teacher mode on karo")
        check("girlfriend", "girlfriend ko bulao", "गर्लफ्रेंड को बुलाओ", "gf se baat karni hai")
        check("boss", "boss ko bulao", "बॉस को भेजो", "boss se baat karao")
    }

    @Test
    fun doosreKaamNaChheeno() {
        for (s in listOf("boss ko call karo", "boss ko message bhejo", "ye photo teacher ko bhejo",
            "teacher ko bulao mat", "dost ko bulao", "master chef ka video chalao")) {
            assertNull(s, PersonaSwitch.parse(s))
        }
    }
}
