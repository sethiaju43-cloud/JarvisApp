package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LearnGuardTest {
    @Test fun bhejnaYaadNahi() = assertEquals(true, LearnGuard.skip("मिताली को फोटो भेज दो", "ho gaya"))
    @Test fun galtiYaadNahi() = assertEquals(true, LearnGuard.skip("chrome kholo", "Gemini rest par hai (error)"))
    @Test fun baakiYaad() = assertEquals(false, LearnGuard.skip("chrome kholo", "Khol diya"))
    @Test fun theekHai() = assertEquals(
        FileCmdLogic.Cmd(FileCmdLogic.Act.SEND, listOf("resume")),
        FileCmdLogic.parse("resume file whatsapp par bhej do ठीक है")
    )
}
