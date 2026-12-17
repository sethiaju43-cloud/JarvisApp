package com.jarvis.app

/**
 * Kuch sawaal seedhe tools se hone chahiye, chat model ya web-search se nahi:
 * mausam (get_weather), copy kiya hua (read_clipboard) aur http link (read_url).
 * Android ka koi code nahi, isliye JVM test mein chalta hai.
 */
object ToolFirst {
    private val LINK = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    private val WEATHER = listOf("mausam", "मौसम", "weather", "temperature", "तापमान", "barish", "baarish", "बारिश")

    private val CLIPBOARD = listOf(
        "clipboard", "क्लिपबोर्ड", "copy kiya", "copy ki ", "kopy kiya", "copied",
        "कॉपी किया", "कॉपी की", "कापी किया", "कापी की"
    )

    fun wants(textIn: String): Boolean {
        val t = textIn.lowercase()
        if (t.isBlank()) return false
        if (LINK.containsMatchIn(t)) return true
        return WEATHER.any { t.contains(it) } || CLIPBOARD.any { t.contains(it) }
    }
}
