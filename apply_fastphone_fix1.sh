#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp FastPhone fix 1:
#  (a) Quick Settings poori khulne ka intezaar, phir hi tile ke liye swipe (pehle khulne se pehle swipe ho jata tha, home screen par).
#  (b) Settings page par switch mile par dab na paye to ab ErrorLog mein wajah likhi jayegi (pehle chup-chaap tile par chala jata tha).
# Repo root (~/JarvisApp) mein chalao.
set -e
FP=app/src/main/java/com/jarvis/app/FastPhone.kt
[ -f "$FP" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q 'fast-click-page-' "$FP" && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2), kuch nahi badla."; exit 1; }; }
one "$FP" 'svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)'
one "$FP" 'if (!svc.clickSwitch(spec.labels)) {'
W="${TMPDIR:-$HOME}"
cp "$FP" "$W/FastPhone.kt.bak"
cat > "$W/fp1_wait.txt" <<'BLOCK'
            waitAnyTile(svc)
BLOCK
cat > "$W/fp1_log.txt" <<'BLOCK'
                ErrorLog.recordText(ctx, "fast-click-page-" + t.name, "switch mila (checked=" + hit.checked + ") par dab nahi paaya. screen: " + svc.readScreenText().replace("\n", " | ").take(200))
BLOCK
sed -i '/svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)/r '"$W"'/fp1_wait.txt' "$FP"
sed -i '/if (!svc.clickSwitch(spec.labels)) {/r '"$W"'/fp1_log.txt' "$FP"
A=$(grep -c 'waitAnyTile(svc)' "$FP" || true); B=$(grep -c 'fast-click-page-' "$FP" || true)
# waitAnyTile(svc) ab 2 jagah: ek mapTiles mein pehle se, ek yahan naya (+ uski definition ka 'private fun waitAnyTile(svc' alag line)
if [ "$A" -lt 2 ] || [ "$B" != 1 ]; then
  cat "$W/FastPhone.kt.bak" > "$FP"; echo "Verify fail ($A/$B). Wapas purani kar di."; exit 1
fi
echo "OK: FastPhone fix 1 lag gaya (backup: $W/FastPhone.kt.bak)"
echo "Ab: git add -A && git commit -m 'FastPhone: wait for QS, log click failure' && git push"
