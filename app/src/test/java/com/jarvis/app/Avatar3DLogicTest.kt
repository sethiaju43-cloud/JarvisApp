package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Avatar3DLogicTest {
    @Test fun glbHeader() {
        assertTrue(Avatar3DLogic.looksLikeGlb("glTF....".toByteArray()))
        assertFalse(Avatar3DLogic.looksLikeGlb("PK\u0003\u0004".toByteArray()))
        assertFalse(Avatar3DLogic.looksLikeGlb(ByteArray(2)))
    }

    @Test fun sizeLimits() {
        assertFalse(Avatar3DLogic.sizeOk(10))
        assertTrue(Avatar3DLogic.sizeOk(18_040_248))
        assertFalse(Avatar3DLogic.sizeOk(Avatar3DLogic.MAX_MODEL_BYTES + 1))
    }

    @Test fun emotions() {
        assertEquals("happy", Avatar3DLogic.emotionFor("Badhai ho! Bahut badhiya kaam kiya"))
        assertEquals("sad", Avatar3DLogic.emotionFor("Maaf karna, ye nahi ho saka"))
        assertEquals("surprised", Avatar3DLogic.emotionFor("Arre wow, sach mein?"))
        assertEquals("neutral", Avatar3DLogic.emotionFor("Kal ka mausam saaf rahega"))
        assertEquals("neutral", Avatar3DLogic.emotionFor(""))
        assertTrue(Avatar3DLogic.emotionFor("haha gussa mat karo") in Avatar3DLogic.emotions)
    }

    @Test fun greetings() {
        assertTrue(Avatar3DLogic.isGreeting("Namaste! Kaise ho?"))
        assertTrue(Avatar3DLogic.isGreeting("  hello sir"))
        assertFalse(Avatar3DLogic.isGreeting("Aaj ka mausam namaste jaisa nahi"))
        assertFalse(Avatar3DLogic.isGreeting("history ka sawal"))
    }
}
