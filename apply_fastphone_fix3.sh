#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp FastPhone fix 3 (Airplane mode):
#  (a) Settings page na khule/label na dikhe to log mein us waqt ki screen ka text bhi likho (pata chale kya khula tha).
#  (b) Airplane mode ke liye ek aur raasta: "Wireless & networks" page (jahan stock Android mein Airplane switch hota hai).
# Pehle apply_fastphone_fix1.sh aur fix2 lage hone chahiye. Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
FP=$D/FastPhone.kt; FL=$D/FastPhoneLogic.kt
[ -f "$FP" ] && [ -f "$FL" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q 'AIRPLANE_MODE_SETTINGS", "android.settings.WIRELESS_SETTINGS"' "$FL" && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2) in $1, kuch nahi badla."; exit 1; }; }
one "$FP" '"settings page nahi khula ya label nahi dikha")'
one "$FL" 'listOf("android.settings.AIRPLANE_MODE_SETTINGS")'
W="${TMPDIR:-$HOME}"
cp "$FP" "$W/FastPhone.kt.bak3"; cp "$FL" "$W/FastPhoneLogic.kt.bak3"
sed -i 's#"settings page nahi khula ya label nahi dikha")#"settings page nahi khula ya label nahi dikha. screen: " + svc.readScreenText().lineSequence().joinToString(" | ").take(200))#' "$FP"
sed -i 's#listOf("android.settings.AIRPLANE_MODE_SETTINGS")#listOf("android.settings.AIRPLANE_MODE_SETTINGS", "android.settings.WIRELESS_SETTINGS")#' "$FL"
A=$(grep -c 'settings page nahi khula ya label nahi dikha. screen' "$FP" || true); B=$(grep -c 'AIRPLANE_MODE_SETTINGS", "android.settings.WIRELESS_SETTINGS"' "$FL" || true)
if [ "$A" != 1 ] || [ "$B" != 1 ]; then
  cat "$W/FastPhone.kt.bak3" > "$FP"; cat "$W/FastPhoneLogic.kt.bak3" > "$FL"
  echo "Verify fail ($A/$B). Wapas purani kar di."; exit 1
fi
echo "OK: FastPhone fix 3 lag gaya (backups: $W)"
echo "Ab: git add -A && git commit -m 'FastPhone: airplane extra route, page log' && git push"
