package com.jarvis.app

import android.content.Context

/**
 * PersonaSwitch V2: "boss mode on", "boss mod on karo", "बॉस मोड ऑन", "girlfriend mode on" jaise
 * chhote command se persona badalna. parse() mein Android ka koi code nahi, isliye JVM test mein chalta hai.
 */
object PersonaSwitch {
    private val BOSS_W = setOf("boss", "bos", "bass", "बॉस", "बास", "बोस")
    private val GF_W = setOf(
        "girlfriend", "gf", "friend", "dost", "girl",
        "गर्लफ्रेंड", "गर्लफ्रेन्ड", "जीएफ", "दोस्त", "फ्रेंड", "गर्ल"
    )
    private val GF_STRONG = setOf("girlfriend", "gf", "गर्लफ्रेंड", "गर्लफ्रेन्ड", "जीएफ")
    private val TEACHER_W = setOf("teacher", "tichar", "टीचर", "अध्यापक")
    private val MODE_W = setOf("mode", "mod", "moad", "mood", "modd", "मोड", "मॉड", "मोद", "मूड")
    private val ON_W = setOf("on", "chalu", "chaalu", "start", "activate", "ऑन", "चालू", "शुरू")
    private val OFF_W = setOf("off", "band", "बंद", "hatao", "हटाओ", "hata", "हटा", "disable", "stop", "ऑफ", "mat", "मत")
    private val ASK_W = setOf("kya", "क्या", "kaise", "कैसे", "kyu", "kyun", "kyon", "क्यों", "what", "how", "why", "kaun", "कौन")
    private val SPLIT = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    /** "boss" / "girlfriend" / null (koi persona command nahi) */
    fun parse(textIn: String): String? {
        val raw = textIn.lowercase().trim()
        if (raw.isEmpty() || raw.length > 50 || raw.contains("?")) return null
        val toks = raw.split(SPLIT).filter { it.isNotEmpty() }
        if (toks.isEmpty() || toks.any { it in ASK_W }) return null
        val compact = toks.joinToString("")
        val glued = compact.contains("bossmod") || compact.contains("बॉसमोड") || compact.contains("बॉसमॉड")
        val hasMode = glued || toks.any { it in MODE_W }
        val hasBoss = glued || toks.any { it in BOSS_W }
        val hasGf = toks.any { it in GF_W }
        val gfStrong = toks.any { it in GF_STRONG }
        val on = toks.any { it in ON_W }
        val off = toks.any { it in OFF_W }
        if (hasMode && toks.any { it in TEACHER_W }) return if (off) "girlfriend" else "teacher"
        if (hasBoss && hasMode) return if (off) "girlfriend" else "boss"
        if (hasBoss && on && !off && toks.size <= 4) return "boss"
        if (hasGf && hasMode) return if (off) "boss" else "girlfriend"
        if (gfStrong && on && !off && toks.size <= 4) return "girlfriend"
        return null
    }

    /** Command ho to mode badal kar jawab, nahi to null */
    fun handle(ctx: Context, textIn: String): String? {
        return when (parse(textIn)) {
            "boss" -> {
                Prefs.setPersonaMode(ctx, "boss")
                "Boss mode ON. Ji Boss, ab seedha kaam par."
            }
            "teacher" -> {
                Prefs.setPersonaMode(ctx, "teacher")
                "Teacher mode ON 📚 Ab kahani se aur aasaan karke samjhaungi. Band karne ko bolo: 'teacher mode band'."
            }
            "girlfriend" -> {
                Prefs.setPersonaMode(ctx, "girlfriend")
                "Girlfriend mode ON \uD83D\uDE0A Wapas apni pyaari Jarvi."
            }
            else -> null
        }
    }
}
