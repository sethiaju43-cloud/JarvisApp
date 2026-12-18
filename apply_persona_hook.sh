#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: persona command ("boss mode on" / "girlfriend mode on") ko sabse pehle pakadna,
# CommandHandler.handle ke bhi pehle (chat aur awaaz dono us raaste se jaate hain).
# Pehle apply_persona_modes.sh aur apply_persona_fix.sh lage hone chahiye. Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
CH=$D/CommandHandler.kt
[ -f "$CH" ] && [ -f "$D/PersonaSwitch.kt" ] || { echo "Repo root (~/JarvisApp) mein chalao, aur pehle persona patches lagao."; exit 1; }
grep -q 'PersonaSwitch.handle' "$CH" && { echo "Pehle se laga hua hai."; exit 0; }
N=$(grep -cE '^    fun handle\([A-Za-z0-9_]+: Context, [A-Za-z0-9_]+: String\): String\? \{$' "$CH" || true)
if [ "$N" != 1 ]; then
  echo "CommandHandler.handle ki line $N baar mili (1 chahiye), kuch nahi badla. Ye output mujhe bhejo:"
  grep -n 'fun handle' "$CH" | cut -c1-160
  exit 1
fi
W="${TMPDIR:-$HOME}"
cp "$CH" "$W/CommandHandler.kt.bak2"
sed -i -E 's/^(    fun handle\(([A-Za-z0-9_]+): Context, ([A-Za-z0-9_]+): String\): String\? \{)$/\1\n        PersonaSwitch.handle(\2, \3)?.let { return it }/' "$CH"
if [ "$(grep -c 'PersonaSwitch.handle' "$CH" || true)" != 1 ]; then
  cat "$W/CommandHandler.kt.bak2" > "$CH"; echo "Verify fail. CommandHandler.kt wapas purani kar di."; exit 1
fi
echo "OK: persona hook CommandHandler.handle ke sabse upar lag gaya (backup: $W/CommandHandler.kt.bak2)"
grep -n -B1 'PersonaSwitch.handle' "$CH" | cut -c1-140
echo "Ab: git add -A && git commit -m 'Persona hook first' && git push"
