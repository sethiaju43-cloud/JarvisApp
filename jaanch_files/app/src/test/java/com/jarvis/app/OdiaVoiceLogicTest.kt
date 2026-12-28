package com.jarvis.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class OdiaVoiceLogicTest {
    private val sym = listOf("<blank>", "<unk>", "c:କ", "c:ଡ", "c:଼")

    @Test fun blankAkshar() = assertArrayEquals(longArrayOf(0, 2, 0), OdiaVoiceLogic.ids("aକ", sym))
    @Test fun nuktaAlag() = assertArrayEquals(longArrayOf(0, 3, 0, 4, 0), OdiaVoiceLogic.ids("\u0B5C", sym))
    @Test fun frames() = assertArrayEquals(intArrayOf(0, 0, 1, 1), OdiaVoiceLogic.frameTokens(floatArrayOf(2f, 1f), 4))
    @Test fun istftLambai() {
        val z = Array(513) { FloatArray(3) }
        assertEquals(512, OdiaVoiceLogic.istft(z, z, 1024, 256).size)
    }
    @Test fun pehchaan() {
        assertEquals(true, OdiaVoiceLogic.isOdia("ନମସ୍କାର ok"))
        assertEquals(false, OdiaVoiceLogic.isOdia("Namaskar"))
    }
    @Test fun vaakya() = assertEquals(listOf("କ।", "ଖ!"), OdiaVoiceLogic.sentences("କ।\nଖ!"))
    @Test fun ank() = assertEquals("କ ଦୁଇ ପାଞ୍ଚ", OdiaVoiceLogic.spellDigits("କ 2୫"))
}
