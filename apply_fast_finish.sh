#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: ek seedhe, saaf kaam (alarm, torch, volume, app kholna...) par dusra model call bachana.
# Tool ka apna jawab hi final jawab ban jata hai. Lambe/jude hue kaam (aur, phir, then...) purane tareeke se chalte hain.
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
TA=$D/ToolAgent.kt; TB=$D/ToolBrain.kt; FF=$D/FastFinish.kt
[ -f "$TA" ] && [ -f "$TB" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
[ -f "$FF" ] && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2), kuch nahi badla."; exit 1; }; }
one "$TA" 'private val stop: () -> Boolean = { false }'
one "$TA" 'val results = ArrayList<ToolResult>()'
one "$TA" 'results.add(ToolResult(call.id, call.name, text))'
one "$TA" 'turns.add(ToolTurn.Results(results))'
one "$TB" 'maxRounds = 20, maxCalls = 30, resultLimit = 3500, stop = stop)'
W="${TMPDIR:-$HOME}"
cp "$TA" "$W/ToolAgent.kt.bak"; cp "$TB" "$W/ToolBrain.kt.bak"

cat > "$FF" <<'KT'
package com.jarvis.app

/**
 * Ek seedha, saaf kaam par dusra model call bachana: tool ka apna jawab hi final jawab.
 * Sirf chhote "karne wale" tools, sirf chhota ek-kadam wala command, aur sirf pehle round mein.
 * Android ka koi code nahi, isliye JVM test mein chalta hai.
 */
object FastFinish {
    private val TOOLS = setOf(
        "open_app", "set_alarm", "set_timer", "set_torch", "adjust_volume", "set_volume", "set_ringer_mode",
        "media_control", "copy_to_clipboard", "lock_device", "open_dialer", "take_screenshot",
        "go_home", "go_back", "open_recents"
    )

    /** In shabdon ka matlab hai ki agla kadam bhi hai: model ko dobara bulana padega */
    private val CHAIN = listOf(
        " aur ", " और ", " phir ", " फिर ", " then ", " and ", " uske baad ", " उसके बाद ",
        " ke baad ", " के बाद ", " bhi ", " भी ", " saath ", " साथ ", ",", "।", " fir "
    )

    fun ok(tool: String, commandIn: String, out: String): Boolean {
        if (tool !in TOOLS) return false
        val c = " " + commandIn.lowercase().trim() + " "
        if (c.trim().length > 60 || CHAIN.any { c.contains(it) }) return false
        val o = out.trim()
        if (o.isEmpty() || o.length > 200) return false
        // Purani ACTION:/OPEN: line Brain dobara chala deta, isliye use kabhi seedha final mat banao
        return !o.startsWith("ACTION:") && !o.startsWith("OPEN:")
    }
}
KT

cat > "$W/ff_decl.txt" <<'BLOCK'
            var roundOutText: String? = null
BLOCK
cat > "$W/ff_set.txt" <<'BLOCK'
                roundOutText = text
BLOCK
cat > "$W/ff_check.txt" <<'BLOCK'
            // Ek seedha kaam, ek hi tool, ho gaya: tool ka apna jawab hi final (dusra model call bachta hai)
            val fc = fastCommand
            val rot = roundOutText
            if (fc != null && round == 0 && m.calls.size == 1 && results.size == 1 && rot != null && !hadFailure && !stop() &&
                FastFinish.ok(m.calls[0].name, fc, rot)
            ) {
                note("fast-finish " + m.calls[0].name)
                return AgentResult.Done(rot.trim(), steps)
            }
BLOCK

sed -i 's#private val stop: () -> Boolean = { false }#private val stop: () -> Boolean = { false },\n    private val fastCommand: String? = null#' "$TA"
sed -i '/val results = ArrayList<ToolResult>()/{
e cat "'"$W"'/ff_decl.txt"
}' "$TA"
sed -i '/results.add(ToolResult(call.id, call.name, text))/r '"$W"'/ff_set.txt' "$TA"
sed -i '/turns.add(ToolTurn.Results(results))/{
e cat "'"$W"'/ff_check.txt"
}' "$TA"
sed -i 's#resultLimit = 3500, stop = stop)#resultLimit = 3500, stop = stop, fastCommand = if (command.isBlank()) null else command)#' "$TB"

A=$(grep -c 'fastCommand' "$TA" || true); B=$(grep -c 'roundOutText' "$TA" || true); C=$(grep -c 'fastCommand = if' "$TB" || true)
if [ "$A" -lt 2 ] || [ "$B" -lt 3 ] || [ "$C" != 1 ]; then
  cat "$W/ToolAgent.kt.bak" > "$TA"; cat "$W/ToolBrain.kt.bak" > "$TB"; rm -f "$FF"
  echo "Verify fail ($A/$B/$C). Sab wapas purana kar diya."; exit 1
fi
echo "OK: fast-finish lag gaya (backups: $W)"
echo "Ab: git add -A && git commit -m 'Fast finish for simple actions' && git push"
