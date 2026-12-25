package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoHonestyTest {
    @Test
    fun videoKiBaat() {
        assertTrue(VideoHonesty.needsNote("yeh video samjhao", 1000L))
        assertTrue(VideoHonesty.needsNote("इस वीडियो में क्या बताया है", 1000L))
        assertFalse(VideoHonesty.needsNote("video kaise banate hain samjhao", 1000L))
        assertFalse(VideoHonesty.needsNote("ye video play karo", 1000L))
    }

    @Test
    fun yahWalaSirfVideoKeBaad() {
        val s = "मुझे यह वाला हिंदी में समझाओ"
        VideoHonesty.noteReply("▶️ Chal raha hai: Lab Setup", 1000L)
        assertTrue(VideoHonesty.needsNote(s, 2000L))
        assertFalse(VideoHonesty.needsNote(s, 1000L + 11L * 60L * 1000L))
    }
}
