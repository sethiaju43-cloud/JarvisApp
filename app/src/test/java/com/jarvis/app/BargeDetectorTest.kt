package com.jarvis.app

import kotlin.math.sin
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BargeDetectorTest {

    @Test
    fun ownLoudStoryNeverTriggers() {
        // 60 second ki kahani: awaaz 600 se 2400 ke beech upar-neeche, kabhi kabhi 1.5 guna tez line
        val d = BargeDetector()
        for (i in 0 until 3000) {
            var rms = 1500.0 + 900.0 * sin(i / 7.0)
            if (i % 400 == 399) rms *= 1.5
            assertFalse("frame " + i, d.feed(rms))
        }
    }

    @Test
    fun userOverEarphonesTriggersAfterTwelveLoudFrames() {
        val d = BargeDetector()
        for (i in 0 until 30) assertFalse(d.feed(20.0))
        for (i in 0 until 11) assertFalse(d.feed(3000.0))
        assertTrue(d.feed(3000.0))
    }

    @Test
    fun userOverSpeakerEchoTriggers() {
        val d = BargeDetector()
        for (i in 0 until 200) assertFalse(d.feed(1000.0))
        var fired = false
        for (i in 0 until 12) fired = d.feed(4000.0)
        assertTrue(fired)
    }

    @Test
    fun shortCoughDoesNotTrigger() {
        val d = BargeDetector()
        for (i in 0 until 30) d.feed(20.0)
        for (i in 0 until 5) assertFalse(d.feed(4000.0))
        for (i in 0 until 100) assertFalse(d.feed(20.0))
    }
}
