package com.jarvis.app

import org.junit.Assert.assertTrue
import org.junit.Test

class SmsResultTest {
    @Test
    fun nateejaSaafBatao() {
        assertTrue(SmsResultLogic.line("Ravi", SmsResultLogic.OK).contains("chala gaya"))
        assertTrue(SmsResultLogic.line("Ravi", 4).contains("network"))
        assertTrue(SmsResultLogic.line("Ravi", 1).contains("nahi gaya"))
    }
}
