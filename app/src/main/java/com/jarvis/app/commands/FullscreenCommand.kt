package com.jarvis.app

/** "video full screen kar do" jaisa seedha command: AI ke bina turant */
object FullscreenCommand {
    private fun set(s: String) = s.split(" ").toSet()
    private val verbs = set("karo kar kardo karna do dena lagao laga करो कर करना दो देना लगाओ लगा")
    private val block = set(
        "kaise kya mat band exit hatao bahar nahi wallpaper screenshot brightness " +
            "कैसे क्या मत बंद हटाओ बाहर नहीं वॉलपेपर स्क्रीनशॉट ब्राइटनेस"
    )

    fun matches(text: String): Boolean {
        val tk = PhoneScanLogic.tokens(text)
        if (tk.isEmpty() || tk.size > 9 || tk.any { it in block }) return false
        val joined = tk.joinToString(" ")
        val full = listOf("fullscreen", "full screen", "फुलस्क्रीन", "फुल स्क्रीन").any { joined.contains(it) }
        return full && tk.any { it in verbs }
    }
}
