package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EyeLogicTest {
    @Test
    fun aankhKholo() {
        for (s in listOf("aankh kholo", "अपनी आंख खोलो", "camera se dekho", "कैमरे से पढ़ो", "कैमरे से प\u095Dो", "Apna aankh kholo", "अपना आप खोलो", "बताओ तुमको क्या दिखाई दे रहा है", "कैमरा से पढ़ कर बताओ",
            "aankh kholo theek hai")) {
            assertTrue(s, EyeLogic.wants(s))
        }
    }

    @Test
    fun doosreHukmNahi() {
        for (s in listOf("camera kholo", "ye video dekho", "screen padho", "meri aankh me dard hai", "aankh mat kholo")) {
            assertFalse(s, EyeLogic.wants(s))
        }
    }
}
