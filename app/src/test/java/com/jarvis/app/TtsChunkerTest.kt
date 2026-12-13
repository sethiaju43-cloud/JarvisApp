package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsChunkerTest {

    @Test
    fun shortTextIsOnePiece() {
        assertEquals(listOf("Namaste, kaise ho?"), TtsChunker.split("Namaste, kaise ho?"))
        assertTrue(TtsChunker.split("   ").isEmpty())
    }

    @Test
    fun longStoryIsSplitWithoutLosingAnything() {
        val story = (1..400).joinToString(" ") { "Ek raja tha number " + it + "." }
        val parts = TtsChunker.split(story, 900)
        assertTrue(parts.size > 1)
        for (p in parts) assertTrue(p.length <= 900)
        assertEquals(story, parts.joinToString(" "))
    }

    @Test
    fun hindiDandaIsASentenceEnd() {
        val story = (1..300).joinToString(" ") { "\u0930\u093E\u091C\u093E \u0925\u093E" + it + "\u0964" }
        val parts = TtsChunker.split(story, 500)
        assertTrue(parts.size > 1)
        for (p in parts) {
            assertTrue(p.length <= 500)
            assertTrue(p.endsWith("\u0964"))
        }
        assertEquals(story, parts.joinToString(" "))
    }

    @Test
    fun wordsAreNeverCutInTheMiddle() {
        val text = (1..500).joinToString(" ") { "shabd" + it }
        val parts = TtsChunker.split(text, 200)
        val original = text.split(" ").toSet()
        for (p in parts) for (w in p.split(" ")) assertTrue(w, original.contains(w))
    }

    @Test
    fun textWithoutSpacesStillSplits() {
        val parts = TtsChunker.split("a".repeat(2500), 900)
        assertEquals(3, parts.size)
        for (p in parts) assertTrue(p.length <= 900)
    }

    @Test
    fun midIds() {
        assertTrue(TtsChunker.isMid("jarvis_c0"))
        assertTrue(TtsChunker.isMid("jarvi_c12"))
        assertFalse(TtsChunker.isMid("jarvis"))
        assertFalse(TtsChunker.isMid("jarvi"))
        assertFalse(TtsChunker.isMid(null))
    }
}
