package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayExplainTest {
    private val ok = "▶️ Chal raha hai: Lab Setup"

    @Test
    fun samjhaoBhiBolaToSachBatao() {
        assertTrue(VideoHonesty.afterPlay("जहां खड़े हो वही वीडियो प्ले करो और हिंदी में समझाओ", ok).endsWith(VideoHonesty.CANT_SEE))
        assertTrue(VideoHonesty.needsNote("yah wala video samjhao", 1000L))
    }

    @Test
    fun sirfPlayYaFail() {
        assertEquals(ok, VideoHonesty.afterPlay("jahan khadi ho wahi video play karo", ok))
        assertEquals("video nahi mila 😕", VideoHonesty.afterPlay("play karke samjhao", "video nahi mila 😕"))
    }
}
