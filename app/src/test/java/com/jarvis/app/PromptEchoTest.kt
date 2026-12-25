package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptEchoTest {
    @Test
    fun niyamWapasLikheToPakdo() {
        assertTrue(ReplyGuard.isEcho("Tumhara naam Jarvi hai. Tum user ki sachchi dost jaisi ho"))
        assertTrue(ReplyGuard.isEcho("abc [SUNNE KI SAHULAT] xyz POOCHHNE KA NIYAM: kaam saaf ho"))
    }

    @Test
    fun aamJawabNahiRukta() {
        assertFalse(ReplyGuard.isEcho("Tumhara naam Jarvi hai? Nahi, mera naam Jarvi hai 🙂"))
        assertFalse(ReplyGuard.isEcho("Chandan ki chat khul gayi 💬"))
    }
}
