#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: mausam, "jo copy kiya" aur http link wale sawaal seedhe tools se (chat/web-search se nahi).
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
BR=$D/Brain.kt; RG=$D/ToolRegistry.kt; TF=$D/ToolFirst.kt
[ -f "$BR" ] && [ -f "$RG" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
[ -f "$TF" ] && { echo "Pehle se laga hua hai."; exit 0; }
N=$(grep -cF '(JobIntent.looksLikeJob(userText) || ((task == Task.PHONE' "$BR" || true)
[ "$N" -ge 1 ] || { echo "Brain.kt anchor nahi mila, kuch nahi badla."; exit 1; }
W="${TMPDIR:-$HOME}"
cp "$BR" "$W/Brain.kt.bak"; cp "$RG" "$W/ToolRegistry.kt.bak"

cat > "$TF" <<'KT'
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
KT

# 1) routing: ToolFirst wale sawaal tool path par jayein
sed -i 's/(JobIntent.looksLikeJob(userText) || ((task == Task.PHONE/(JobIntent.looksLikeJob(userText) || ToolFirst.wants(userText) || ((task == Task.PHONE/' "$BR"

# 2) Hindi (Devanagari) keywords, kyunki aap Hindi mein bolte ho
sed -i 's/"baarish", "garmi", "thand")/"baarish", "garmi", "thand", "मौसम", "तापमान", "बारिश", "गर्मी", "ठंड")/' "$RG"
sed -i 's/"clipboard", "copied", "paste", "copy")/"clipboard", "copied", "paste", "copy", "क्लिपबोर्ड", "कॉपी", "पेस्ट")/' "$RG"
sed -i 's/"article", "padho")/"article", "padho", "लिंक", "पेज", "वेबसाइट", "पढ़ो")/' "$RG"

echo "Brain.kt mein routing: $(grep -c 'ToolFirst.wants' "$BR") jagah"
echo "Hindi keywords: $(grep -c 'मौसम\|क्लिपबोर्ड\|लिंक' "$RG") line"
[ -f "$TF" ] && grep -q 'ToolFirst.wants' "$BR" && echo "OK: tool-first routing lag gayi (backups: $W)"
echo "Ab: git add -A && git commit -m 'Tool-first routing' && git push"
