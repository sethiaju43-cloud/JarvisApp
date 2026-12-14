package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelAutoSmallTest {

    @Test
    fun sevenAndEightBillionAreSmall() {
        assertTrue(ModelAuto.isTiny("allam-2-7b"))
        assertTrue(ModelAuto.isTiny("llama-3.1-8b-instant"))
        assertTrue(ModelAuto.isTiny("mistralai/mistral-7b-instruct:free"))
    }

    @Test
    fun nineBillionAndAboveAreNot() {
        assertFalse(ModelAuto.isTiny("google/gemma-2-9b-it"))
        assertFalse(ModelAuto.isTiny("openai/gpt-oss-20b"))
        assertFalse(ModelAuto.isTiny("qwen/qwen3.8-27b"))
        assertFalse(ModelAuto.isTiny("openai/gpt-oss-120b"))
    }

    @Test
    fun allamIsDroppedWhenBiggerModelsExist() {
        val names = listOf("openai/gpt-oss-120b", "qwen/qwen3.8-27b", "openai/gpt-oss-20b", "allam-2-7b")
        assertFalse(ModelAuto.order("groq", names, false, 4).contains("allam-2-7b"))
        assertFalse(ModelAuto.order("groq", names, true, 4).contains("allam-2-7b"))
    }

    @Test
    fun smallModelsStayIfNothingBetterExists() {
        val names = listOf("allam-2-7b", "llama-3.1-8b-instant")
        assertTrue(ModelAuto.order("groq", names, true, 4).isNotEmpty())
    }
}
