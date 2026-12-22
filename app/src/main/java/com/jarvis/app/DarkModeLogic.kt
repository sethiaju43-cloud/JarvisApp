package com.jarvis.app

/**
 * "dark mode on karo", "डार्क थीम कर दो", "light mode on karo", "फोन का थीम चेंज कर दो डार्क थीम कर दो ठीक है".
 * Pure code (Android ke bina). Sawaal ("dark mode kya hota hai") aur "night light" alag cheez hain: null.
 */
object DarkModeLogic {
    private val DARK = setOf("dark", "डार्क", "black", "ब्लैक", "darkmode")
    private val LIGHT = setOf("light", "लाइट")
    private val MODE = setOf("mode", "मोड", "मॉड", "theme", "थीम", "thim", "tham")
    private val BLOCK = setOf(
        "kaise", "kyun", "kyon", "why", "how", "kab", "when", "hota", "hoti", "hote", "matlab", "meaning",
        "what", "batao", "bata", "banao", "design", "wallpaper"
    )
    private val ON = setOf(
        "on", "ऑन", "ओन", "chalu", "चालू", "start", "enable", "shuru", "शुरू", "lagao", "laga", "लगाओ", "activate"
    )
    private val OFF = setOf(
        "off", "ऑफ", "ओफ", "band", "bandh", "बंद", "बन्द", "stop", "disable", "hata", "hatao", "हटाओ"
    )
    private val DO = setOf(
        "karo", "kar", "kardo", "kijiye", "करो", "कर", "कीजिए", "do", "दो", "dena",
        "change", "चेंज", "badlo", "बदलो", "badal", "बदल"
    )
    private val ASK = setOf("kya", "क्या", "status", "hai", "है")

    fun parse(tk: List<String>): FastCmd? {
        if (tk.isEmpty() || tk.size > 14 || tk.any { it in BLOCK }) return null
        val s = tk.toSet()
        val dark = s.any { it in DARK }
        val light = s.any { it in LIGHT }
        if (!(dark || light) || s.none { it in MODE }) return null
        if (dark && light) return null
        if (!dark && s.any { it == "night" || it == "नाइट" }) return null
        val on = s.any { it in ON }
        val off = s.any { it in OFF }
        val doIt = s.any { it in DO }
        val ask = s.any { it in ASK }
        if (on && off) return null
        if (ask && !doIt) return FastCmd(FastTarget.DARK_MODE, FastAction.STATUS)
        if (!on && !off && !doIt) return null
        val darkOn = if (dark) !off else off
        return FastCmd(FastTarget.DARK_MODE, if (darkOn) FastAction.ON else FastAction.OFF)
    }
}
