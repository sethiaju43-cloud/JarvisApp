package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class YouTubeCompoundTest {

    @Test
    fun firstResultCommandCutsTail() {
        val c = YouTubeLogic.parse("youtube open karo odia new songs search karo jo pehle song aayega use type karna")
        assertNotNull(c)
        assertEquals(YtKind.SEARCH_PLAY, c!!.kind)
        assertEquals("odia new songs", c.query)
    }

    @Test
    fun hindiCommandFromScreenshot() {
        val q = "उड़िया न्यू सोंग्स"
        val c = YouTubeLogic.parse("युटुब ओपन करो " + q + " सर्च करो जो पहले सॉन्ग आएगा उसे पर टाइप करना ठीक है")
        assertNotNull(c)
        assertEquals(YtKind.SEARCH_PLAY, c!!.kind)
        assertEquals(q, c.query)
    }

    @Test
    fun songNameStartingWithJoStaysIntact() {
        val c = YouTubeLogic.parse("youtube search karo jo jeeta wohi sikandar")
        assertNotNull(c)
        assertEquals(YtKind.SEARCH, c!!.kind)
        assertEquals("jo jeeta wohi sikandar", c.query)
    }
}
