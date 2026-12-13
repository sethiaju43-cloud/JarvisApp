package com.jarvis.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerLogicTest {

    private fun v(vararg x: Float) = floatArrayOf(*x)

    @Test
    fun distanceBasics() {
        assertEquals(0.0, SpeakerLogic.distance(v(1f, 2f, 3f), v(2f, 4f, 6f)), 1e-6)
        assertEquals(1.0, SpeakerLogic.distance(v(1f, 0f), v(0f, 1f)), 1e-6)
        assertEquals(2.0, SpeakerLogic.distance(v(1f, 0f), v(-1f, 0f)), 1e-6)
        assertEquals(2.0, SpeakerLogic.distance(v(1f, 0f), v(1f, 0f, 0f)), 1e-6)
        assertEquals(2.0, SpeakerLogic.distance(v(0f, 0f), v(1f, 0f)), 1e-6)
    }

    @Test
    fun averageOfSameDirectionKeepsDirection() {
        val avg = SpeakerLogic.average(listOf(v(1f, 0f), v(2f, 0f)))
        assertTrue(SpeakerLogic.distance(avg, v(1f, 0f)) < 1e-6)
    }

    @Test
    fun scoreIsLowForOwnVoiceAndHighForOther() {
        val mine = listOf(v(1f, 0.1f), v(1f, 0.2f), v(1f, 0.15f), v(1f, 0.05f))
        val own = SpeakerLogic.score(v(1f, 0.12f), mine)
        val other = SpeakerLogic.score(v(0f, 1f), mine)
        assertTrue(own < 0.05)
        assertTrue(other > 0.5)
    }

    @Test
    fun scoreWithNoPrintsIsHigh() {
        assertEquals(9.0, SpeakerLogic.score(v(1f), emptyList()), 1e-6)
    }

    @Test
    fun thresholdIsClamped() {
        val tight = listOf(v(1f, 0f), v(1f, 0f), v(1f, 0f), v(1f, 0f))
        assertEquals(0.35, SpeakerLogic.suggestedThreshold(tight), 1e-6)
        val wide = listOf(v(1f, 0f), v(0f, 1f), v(-1f, 0f), v(0f, -1f))
        assertEquals(0.65, SpeakerLogic.suggestedThreshold(wide), 1e-6)
        assertEquals(0.5, SpeakerLogic.suggestedThreshold(listOf(v(1f))), 1e-6)
    }

    @Test
    fun learningKeepsEnrolledSamples() {
        var list: List<FloatArray> = (0 until SpeakerLogic.NEEDED).map { v(it.toFloat() + 1f, 0f) }
        for (i in 0 until 40) list = SpeakerLogic.withLearned(list, v(0f, i.toFloat() + 1f))
        assertEquals(SpeakerLogic.MAX_PRINTS, list.size)
        for (i in 0 until SpeakerLogic.NEEDED) assertArrayEquals(v(i.toFloat() + 1f, 0f), list[i], 1e-6f)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val a = listOf(v(0.5f, -1.25f, 3f), v(2f, 4f, 8f))
        val b = SpeakerLogic.decode(SpeakerLogic.encode(a))
        assertEquals(2, b.size)
        assertArrayEquals(a[0], b[0], 1e-6f)
        assertArrayEquals(a[1], b[1], 1e-6f)
        assertTrue(SpeakerLogic.decode("").isEmpty())
    }

    @Test
    fun wavHeaderIsCorrect() {
        val pcm = ByteArray(100)
        val wav = SpeakerLogic.wavBytes(pcm, 16000)
        assertEquals(144, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals("data", String(wav, 36, 4))
        assertEquals(100, wav[40].toInt())
    }
}
