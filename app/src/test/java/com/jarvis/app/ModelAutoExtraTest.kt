package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelAutoExtraTest {

    @Test
    fun tinyModels() {
        assertTrue(ModelAuto.isTiny("liquid/lfm-3-1.7b:free"))
        assertTrue(ModelAuto.isTiny("meta-llama/llama-3.2-3b-instruct:free"))
        assertTrue(ModelAuto.isTiny("google/gemma-3-1b-it"))
        assertFalse(ModelAuto.isTiny("google/gemma-3-27b-it:free"))
        assertFalse(ModelAuto.isTiny("qwen/qwen3-30b-a3b:free"))
        assertFalse(ModelAuto.isTiny("openai/gpt-oss-20b:free"))
        assertFalse(ModelAuto.isTiny("meta-llama/llama-3.3-70b-instruct:free"))
    }

    @Test
    fun specialistModelsAreNotChat() {
        assertFalse(ModelAuto.isChatModel("mistral", "voxtral-small-2507"))
        assertFalse(ModelAuto.isChatModel("mistral", "codestral-2508"))
        assertTrue(ModelAuto.isChatModel("mistral", "mistral-small-latest"))
    }

    @Test
    fun orderDropsTinyWhenOthersExist() {
        val r = ModelAuto.order(
            "openrouter",
            listOf("liquid/lfm-3-1.7b:free", "google/gemma-3-27b-it:free", "meta-llama/llama-3.3-70b-instruct:free"),
            true, 5
        )
        assertFalse(r.contains("liquid/lfm-3-1.7b:free"))
        assertEquals(2, r.size)
    }
}
