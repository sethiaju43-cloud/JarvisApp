package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtrasLogicTest {

    private fun yt(text: String, kind: YtKind, query: String = "", secs: Int = 0) {
        val c = YouTubeLogic.parse(text)
        assertNotNull(text, c)
        assertEquals(text, kind, c!!.kind)
        assertEquals(text, query, c.query)
        assertEquals(text, secs, c.secs)
    }

    @Test
    fun youtubeSearchAndPlay() {
        yt("यूट्यूब में अरिजीत सिंह का गाना सर्च करके और उसको प्ले करना ठीक है", YtKind.SEARCH_PLAY, "अरिजीत सिंह गाना")
        yt("youtube par arijit singh ke gaane search karo", YtKind.SEARCH, "arijit singh gaane")
        yt("youtube par arijit singh ka gaana chalao", YtKind.SEARCH_PLAY, "arijit singh gaana")
    }

    @Test
    fun youtubeSeek() {
        yt("वीडियो को 10 सेकंड आगे करो", YtKind.SEEK, secs = 10)
        yt("10 मिनट वीडियो को आगे करो", YtKind.SEEK, secs = 600)
        yt("video 30 second peeche karo", YtKind.SEEK, secs = -30)
        yt("video 10 second aage karo", YtKind.SEEK, secs = 10)
    }

    @Test
    fun youtubeControls() {
        yt("video pause karo", YtKind.PAUSE)
        yt("gaana roko", YtKind.PAUSE)
        yt("video chalao", YtKind.RESUME)
        yt("ad skip karo", YtKind.SKIP_AD)
        yt("video like karo", YtKind.LIKE)
        yt("subscribe karo", YtKind.SUBSCRIBE)
        yt("agla video", YtKind.NEXT)
    }

    @Test
    fun youtubeLeavesOthersAlone() {
        for (q in listOf("वीडियो आगे तो हुआ नहीं है", "aage badho", "kal ka mausam batao", "youtube kholo", "rahul ko call karo", "hotspot on karo")) {
            assertNull(q, YouTubeLogic.parse(q))
        }
    }

    @Test
    fun typing() {
        var c = TypingLogic.parse("likho hello world")
        assertEquals("hello world", c!!.text)
        assertFalse(c.enter)
        c = TypingLogic.parse("इसमें लिखो नमस्ते कैसे हो")
        assertEquals("नमस्ते कैसे हो", c!!.text)
        c = TypingLogic.parse("type karo: meri baat suno enter dabao")
        assertEquals("meri baat suno", c!!.text)
        assertTrue(c.enter)
        c = TypingLogic.parse("enter dabao")
        assertEquals("", c!!.text)
        assertTrue(c.enter)
        c = TypingLogic.parse("लिखो कि हां काम हो गया")
        assertEquals("हां काम हो गया", c!!.text)
        assertNull(TypingLogic.parse("जो माया आई लिखा है उसे वीडियो पर टाइप करो"))
        assertNull(TypingLogic.parse("aaj ka mausam batao"))
    }

    @Test
    fun calls() {
        assertEquals(CallKind.ANSWER, CallLogic.parse("call uthao"))
        assertEquals(CallKind.ANSWER, CallLogic.parse("कॉल उठाओ"))
        assertEquals(CallKind.DECLINE, CallLogic.parse("call kaato"))
        assertEquals(CallKind.DECLINE, CallLogic.parse("फोन कट करो"))
        assertNull(CallLogic.parse("rahul ko call karo"))
        assertNull(CallLogic.parse("call karo"))
    }

    @Test
    fun replyGuardCatchesFakeSuccess() {
        val g = ReplyGuard.guard("डाटा ऑफ करो", "Ho gaya jaan, mobile data band ✅📴")
        assertTrue(g.startsWith("Ye kaam maine kiya nahi"))
        val g2 = ReplyGuard.guard("4% कर दो", "Ho gaya ✅ Brightness 4% par set kar diya! 🌙\n\n*(Main toh tumein sun rahi hoon—aur kya karein?)* 😊")
        assertTrue(g2.startsWith("Ye kaam maine kiya nahi"))
    }

    @Test
    fun replyGuardLeavesRealAnswersAndRemovesStageDirections() {
        assertEquals("Ho gaya, band hai", ReplyGuard.guard("kya hotspot band hai", "Ho gaya, band hai"))
        assertEquals("Sorry, abhi nahi hua", ReplyGuard.guard("hotspot band karo", "Sorry, abhi nahi hua"))
        val t = ReplyGuard.guard(
            "बहुत अच्छा काम किया",
            "Jaani, main tumein pyaar se sun rahi hoon—\n\n*(Main tumein bata rahi hoon—aur kya karein?)* 😊"
        )
        assertFalse(t.contains("*("))
        assertTrue(t.startsWith("Jaani"))
    }
}
