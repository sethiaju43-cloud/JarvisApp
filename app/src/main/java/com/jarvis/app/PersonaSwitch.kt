package com.jarvis.app

import android.content.Context

/**
 * "boss mode on" / "girlfriend mode on" jaise chhote command se persona badalna.
 * parse() mein Android ka koi code nahi, isliye JVM test mein chalta hai.
 */
object PersonaSwitch {
    private val BOSS = listOf("boss mode", "bos mode", "बॉस मोड", "बोस मोड")
    private val GF = listOf(
        "girlfriend mode", "girl friend mode", "gf mode", "friend mode", "dost mode",
        "गर्लफ्रेंड मोड", "जीएफ मोड", "दोस्त मोड", "फ्रेंड मोड"
    )
    private val OFF = setOf("off", "band", "बंद", "hatao", "हटाओ", "hata", "हटा", "mat", "मत", "disable", "stop", "ऑफ")
    private val ASK = setOf("kya", "क्या", "kaise", "कैसे", "kyu", "kyun", "kyon", "क्यों", "what", "how", "why")

    /** "boss" / "girlfriend" / null (koi persona command nahi) */
    fun parse(textIn: String): String? {
        val t = textIn.lowercase().trim()
        if (t.isEmpty() || t.length > 45 || t.contains("?")) return null
        val toks = t.split(Regex("\\s+")).toSet()
        if (toks.any { it in ASK }) return null
        val off = toks.any { it in OFF }
        if (BOSS.any { t.contains(it) }) return if (off) "girlfriend" else "boss"
        if (GF.any { t.contains(it) }) return if (off) "boss" else "girlfriend"
        return null
    }

    /** Command ho to mode badal kar jawab, nahi to null */
    fun handle(ctx: Context, textIn: String): String? {
        return when (parse(textIn)) {
            "boss" -> {
                Prefs.setPersonaMode(ctx, "boss")
                "Boss mode ON. Ji Boss, ab seedha kaam par."
            }
            "girlfriend" -> {
                Prefs.setPersonaMode(ctx, "girlfriend")
                "Girlfriend mode ON \uD83D\uDE0A Wapas apni pyaari Jarvi."
            }
            else -> null
        }
    }
}
