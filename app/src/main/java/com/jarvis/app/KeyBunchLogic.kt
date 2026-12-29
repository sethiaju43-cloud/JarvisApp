package com.jarvis.app

/** Chabi ka gucchha: pure hisaab. Company sirf chabi ki shuruaat se, bina kahin bheje. */
object KeyBunchLogic {
    private val PREFIX = listOf(
        "sk-or-" to "OpenRouter", "sk-ant-" to "Anthropic Claude", "gsk_" to "Groq", "csk-" to "Cerebras",
        "AIza" to "Google Gemini", "AQ." to "Google Gemini", "xai-" to "xAI Grok", "nvapi-" to "NVIDIA",
        "fw_" to "Fireworks", "tgp_v1_" to "Together AI", "sk-proj-" to "OpenAI", "sk-svcacct-" to "OpenAI"
    )

    fun split(text: String): List<String> =
        text.split(Regex("[\\s,;\"']+")).map { it.trim() }.filter { it.length >= 16 }.distinct()

    fun company(key: String): String? = PREFIX.firstOrNull { key.startsWith(it.first) }?.second

    fun mask(key: String): String = key.take(4) + "…" + key.takeLast(4)

    /** Abhi wali ke baad wali chabi; badalne ko kuch na ho to null */
    fun next(list: List<String>, current: String): String? =
        if (list.isEmpty()) null else list[(list.indexOf(current) + 1) % list.size].takeIf { it != current }
}
