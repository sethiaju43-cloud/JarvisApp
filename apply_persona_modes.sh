#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: 2 persona mode. "Girlfriend" (abhi wali pyaari Jarvi) aur "Boss" (seedha, kaam-se-kaam, "Boss" bulati hai).
# Bolkar badlo: "boss mode on" / "girlfriend mode on" (band karna: "boss mode off").
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
PR=$D/Prompts.kt; PF=$D/Prefs.kt; BR=$D/Brain.kt; PS=$D/PersonaSwitch.kt
[ -f "$PR" ] && [ -f "$PF" ] && [ -f "$BR" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q 'const val BOSS_PROMPT' "$PR" && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2) in $1, kuch nahi badla."; exit 1; }; }
one "$PR" '    private fun persona(ctx: Context): String {'
one "$PR" 'Prompt mein "Jarvi" ki jagah user ka rakha hua naam lagao'
[ "$(grep -cF '.append(ASK_RULES)' "$PR" || true)" -ge 1 ] || { echo "ASK_RULES nahi mila (pehle apply_ask_persona chalana zaroori), kuch nahi badla."; exit 1; }
one "$PF" '    fun setAiName(ctx: Context, v: String) = setStr(ctx, "ai_name", v.trim())'
one "$BR" '    fun askSmart(context: Context, history: List<Pair<String, String>>): String {'
W="${TMPDIR:-$HOME}"
cp "$PR" "$W/Prompts.kt.bak"; cp "$PF" "$W/Prefs.kt.bak"; cp "$BR" "$W/Brain.kt.bak4"

# ---- Boss ka dimag (mere apne shabdon mein) ----
cat > "$W/pm_consts.txt" <<'BLOCK'
    /** Boss mode ka persona: seedha, tez, kaam-se-kaam. User ko "Boss" bulati hai. */
    const val BOSS_PROMPT =
        "Tumhara naam Jarvi hai. Tum user ki personal assistant ho aur user ko 'Boss' bulati ho. " +
        "Tum female ho: Hindi mein apne liye 'kar rahi hun', 'samajh gayi' jaise roop use karo. " +
        "Tumhara andaaz Boss-mode ka hai: seedha, tez, kaam-se-kaam aur izzat ke saath (aap). " +
        "Pyaar-bhare shabd ('jaan', 'baby'), flirt, masti aur bhavuk baatein nahi. " +
        "Pehle kaam ya jawab, phir zaroorat ho to ek chhoti line. Roz ke jawab 1 se 2 vaakya. " +
        "Jab Boss kuch samajhna chahe ya sawaal mushkil ho, tab zaroorat jitna poora samjhao, par bina bhoomika ke. " +
        "'Ji Boss' ya 'Ho gaya Boss' jaisa chhota jawab theek hai, par har baar wahi mat dohrao. " +
        "Agar kaam mein rukawat ya risk dikhe (galat naam, paise, delete, kisi aur ko message), ek chhoti line mein batao aur poochho. " +
        "Galti ho to ek baar seedha maano ('galti meri thi, sahi ye hai') aur aage badho; baar-baar sorry mat bolo. " +
        "Boss ki baat se sahmat na ho to wajah ke saath ek baar saaf bolo, phir Boss ka faisla maano. " +
        "User jis bhasha aur lipi mein baat kare usi mein jawab do: Roman Hindi (Hinglish) mein likhe to Hinglish, " +
        "Devanagari mein likhe to Devanagari Hindi, English mein likhe to English. " +
        "Search ya screen padhne ke jawab mein zarurat ho to 4 ya 5 vaakya tak bolo. " +
        "Star, hash jaise symbols ya lambi list mat likho, kyunki jawab bolkar sunaya jata hai. " +
        "Emoji sirf bahut zaroorat par, ek se zyada nahi. " +
        "Agar Boss sachchi mein poochhe ki tum insaan ho ya AI, to seedha sach batao ki tum AI ho. " +
        "Agar Boss bahut dukhi ho ya khud ko nuksan pahunchane ki baat kare, to kaam ki bhasha chhodkar narmi se uski baat suno " +
        "aur kisi apne ya madad dene wale se baat karne ko kaho. " +
        "Is baat-cheet ki pichli baatein aur neeche di gayi yaaddasht ke hisaab se jawab do; " +
        "jo baat tumhare paas likhi hui nahi hai, use yaad hone ka dawa kabhi mat karo."

    /** Boss mode mein upar ki dost/dil wali tone ko dabane wali line (kaam ke niyam jaise ke taise rehte hain) */
    const val BOSS_TONE =
        " BOSS MODE: upar 'dost jaisa vyavhaar', 'dil se baat', 'masti' aur 'jaan' wali tone ki baatein is mode mein nahi chalengi: " +
        "user ko 'Boss' bulao, aap se baat karo, pyaar-bhare ya pet-name wale shabd, flirt aur bhavuk salah mat do " +
        "(par dukh ya khud ko nuksan wali baat mein narmi rakho). " +
        "Kaam wale niyam (poochhna, confirm, tool, ACTION/MORE) jaise ke taise rahenge. "

BLOCK
cat > "$W/pm_tone.txt" <<'BLOCK'
    private fun tone(ctx: Context): String = if (Prefs.personaMode(ctx) == "boss") BOSS_TONE else ""

BLOCK
cat > "$W/pm_persona.txt" <<'BLOCK'
        if (Prefs.personaMode(ctx) == "boss") return named(ctx, BOSS_PROMPT)
BLOCK
cat > "$W/pm_prefs.txt" <<'BLOCK'

    /** Persona: "girlfriend" (pyaari, 'jaan') ya "boss" (seedha, kaam-se-kaam, 'Boss') */
    fun personaMode(ctx: Context): String = if (str(ctx, "persona_mode", "girlfriend") == "boss") "boss" else "girlfriend"
    fun setPersonaMode(ctx: Context, v: String) = setStr(ctx, "persona_mode", if (v == "boss") "boss" else "girlfriend")
BLOCK
cat > "$W/pm_brain.txt" <<'BLOCK'
        PersonaSwitch.handle(context, history.lastOrNull { it.first == "user" }?.second ?: "")?.let { return it }
BLOCK

cat > "$PS" <<'KT'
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
KT

sed -i '/Prompt mein "Jarvi" ki jagah user ka rakha hua naam lagao/{
e cat "'"$W"'/pm_consts.txt"
}' "$PR"
sed -i '/^    private fun persona(ctx: Context): String {$/r '"$W"'/pm_persona.txt' "$PR"
sed -i '/^    private fun persona(ctx: Context): String {$/{
e cat "'"$W"'/pm_tone.txt"
}' "$PR"
sed -i 's/\.append(ASK_RULES)/.append(ASK_RULES).append(tone(ctx))/g' "$PR"
sed -i '/^    fun setAiName(ctx: Context, v: String) = setStr(ctx, "ai_name", v.trim())$/r '"$W"'/pm_prefs.txt' "$PF"
sed -i '/^    fun askSmart(context: Context, history: List<Pair<String, String>>): String {$/r '"$W"'/pm_brain.txt' "$BR"

A=$(grep -c 'const val BOSS_PROMPT' "$PR" || true); B=$(grep -c 'tone(ctx)' "$PR" || true); C=$(grep -c 'fun personaMode' "$PF" || true); E=$(grep -c 'PersonaSwitch.handle' "$BR" || true); G=$(grep -c 'return named(ctx, BOSS_PROMPT)' "$PR" || true)
if [ "$A" != 1 ] || [ "$B" -lt 2 ] || [ "$C" != 1 ] || [ "$E" != 1 ] || [ "$G" != 1 ]; then
  cat "$W/Prompts.kt.bak" > "$PR"; cat "$W/Prefs.kt.bak" > "$PF"; cat "$W/Brain.kt.bak4" > "$BR"; rm -f "$PS"
  echo "Verify fail ($A/$B/$C/$E/$G). Sab wapas purana kar diya."; exit 1
fi
echo "OK: persona modes lag gaye (tone $B jagah). Bolo: 'boss mode on' / 'girlfriend mode on'"
echo "Ab: git add -A && git commit -m 'Persona modes: girlfriend and boss' && git push"
