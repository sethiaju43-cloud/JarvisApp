#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: tool-mode ka prompt chhota (lagbhag aadha). Persona + naam + sach + poochhne ka niyam rehta hai;
# baat-cheet/dost/dil ke lambe niyam aur purana ACTION/MORE protocol tool-mode se hat jata hai.
# Pehle persona patches lage hone chahiye. Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
PR=$D/Prompts.kt; TB=$D/ToolBrain.kt
[ -f "$PR" ] && [ -f "$TB" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q 'fun toolOnly' "$PR" && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2) in $1, kuch nahi badla."; exit 1; }; }
one "$PR" '    fun chatOnly(ctx: Context, task: Task, timeLine: String, memLine: String): String {'
one "$PR" 'private fun tone(ctx: Context)'
one "$TB" 'Prompts.chatOnly(ctx, Task.CHAT, timeLine, memLine) + ToolPrompt.RULES'
W="${TMPDIR:-$HOME}"
cp "$PR" "$W/Prompts.kt.bak2"; cp "$TB" "$W/ToolBrain.kt.bak2"
cat > "$W/sp_fn.txt" <<'BLOCK'
    /**
     * Tool-mode ka chhota dimag: persona + naam + sach + poochhne ka niyam + style/mode.
     * Baat-cheet, dost aur dil ke lambe niyam aur purana ACTION/MORE protocol nahi: har tool-round par ye sab bhejna bhaari padta tha.
     */
    fun toolOnly(ctx: Context, timeLine: String, memLine: String): String {
        val sb = StringBuilder()
        sb.append(persona(ctx)).append(identity(ctx)).append(HONESTY_RULES).append(ASK_RULES).append(tone(ctx))
        sb.append(StyleLogic.promptLine(Prefs.style(ctx)) + DrivingMode.line(ctx) + Characters.line(ctx) + QuietMode.line(ctx)).append(timeLine).append(memLine)
        return sb.toString()
    }

BLOCK
sed -i '/^    fun chatOnly(ctx: Context, task: Task, timeLine: String, memLine: String): String {$/{
e cat "'"$W"'/sp_fn.txt"
}' "$PR"
sed -i 's#Prompts\.chatOnly(ctx, Task\.CHAT, timeLine, memLine) + ToolPrompt\.RULES#Prompts.toolOnly(ctx, timeLine, memLine) + ToolPrompt.RULES#' "$TB"
if [ "$(grep -c 'fun toolOnly' "$PR" || true)" != 1 ] || [ "$(grep -c 'Prompts.toolOnly(ctx, timeLine, memLine)' "$TB" || true)" != 1 ]; then
  cat "$W/Prompts.kt.bak2" > "$PR"; cat "$W/ToolBrain.kt.bak2" > "$TB"; echo "Verify fail. Sab wapas purana kar diya."; exit 1
fi
echo "OK: chhota tool-mode prompt lag gaya (backups: $W)"
echo "Ab: git add -A && git commit -m 'Slim tool-mode prompt' && git push"
