#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: "boss mod on karo" jaise bolne ke tareeke bhi samjho (PersonaSwitch V2).
# Pehle apply_persona_modes.sh laga hona chahiye. Repo root (~/JarvisApp) mein chalao.
set -e
PS=app/src/main/java/com/jarvis/app/PersonaSwitch.kt
[ -f "$PS" ] || { echo "PersonaSwitch.kt nahi mila: pehle apply_persona_modes.sh chalana zaroori."; exit 1; }
grep -q 'PersonaSwitch V2' "$PS" && { echo "Pehle se laga hua hai."; exit 0; }
W="${TMPDIR:-$HOME}"
cp "$PS" "$W/PersonaSwitch.kt.bak"
cat > "$PS" <<'KT'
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
            "girlfriend" -> {
                Prefs.setPersonaMode(ctx, "girlfriend")
                "Girlfriend mode ON \uD83D\uDE0A Wapas apni pyaari Jarvi."
            }
            else -> null
        }
    }
}
KT
grep -q 'PersonaSwitch V2' "$PS" && echo "OK: PersonaSwitch V2 lag gaya (backup: $W/PersonaSwitch.kt.bak)"
echo "Ab: git add -A && git commit -m 'Persona switch: mod/mode variants' && git push"
