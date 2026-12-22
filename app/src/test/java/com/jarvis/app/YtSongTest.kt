package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YtSongTest {
    private fun yt(s: String, k: YtKind, q: String) {
        val c = YouTubeLogic.parse(s)
        assertEquals(s, k, c?.kind)
        assertEquals(s, q, c?.query)
    }

    @Test fun songWithoutYoutubeWord() {
        yt("udisa ka song play karo", YtKind.SEARCH_PLAY, "udisa song")
        yt("उड़ीसा का सॉन्ग प्ले करो", YtKind.SEARCH_PLAY, "उड़ीसा song")
        yt("main bolta hun ki udisa ka song play karo theek hai", YtKind.SEARCH_PLAY, "udisa song")
        yt("new udisa song search karo", YtKind.SEARCH, "new udisa song")
    }

    @Test fun allSongs() {
        yt("youtube mein new udisa song search karo all song play karo", YtKind.SEARCH_PLAY, "new udisa songs jukebox nonstop")
        yt("all song play karo", YtKind.SEARCH_PLAY, "new udisa songs jukebox nonstop")
    }

    @Test fun anySong() {
        yt("koi bhi gaana suna do", YtKind.SEARCH_PLAY, "latest hindi songs jukebox")
    }

    @Test fun othersAreLeftAlone() {
        for (s in listOf("gaana band karo", "spotify par udisa song chalao", "song download karo", "torch jalao"))
            assertNull(s, YouTubeLogic.parse(s)?.takeIf { it.kind == YtKind.SEARCH_PLAY || it.kind == YtKind.SEARCH })
    }

    @Test fun resumeStillWorks() {
        assertEquals(YtKind.RESUME, YouTubeLogic.parse("gaana chalao")?.kind)
    }
}
