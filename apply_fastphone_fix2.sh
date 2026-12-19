#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp FastPhone fix 2 (speed + "raasta yaad rakho"):
#  (a) Settings page par switch dabne ki koshish: click na chale to switch ki jagah par seedha ungli se tap (HyperOS ke liye).
#  (b) Agar Settings page ka raasta kisi setting ke liye fail hua to agle 30 minute us setting ke liye seedha Quick Settings tile
#      (har baar pehle dobara page wali koshish karke 2-3 second barbaad nahi). Page chal jaye to wapas page wala raasta.
# Pehle apply_fastphone_fix1.sh laga hona chahiye. Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
FP=$D/FastPhone.kt; AS=$D/JarvisAccessibilityService.kt
[ -f "$FP" ] && [ -f "$AS" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q 'fun pageRecentlyFailed' "$FP" && { echo "Pehle se laga hua hai."; exit 0; }
grep -q 'fast-click-page-' "$FP" || { echo "Pehle apply_fastphone_fix1.sh chalana zaroori hai."; exit 1; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2) in $1, kuch nahi badla."; exit 1; }; }
one "$FP" 'if (spec != null) {'
one "$FP" 'if (r != null) return r'
one "$FP" 'private fun word(on: Boolean): String = if (on) "ON" else "OFF"'
one "$AS" 'return clickNodeOrParent(sw)'
one "$AS" '/** Label wali row ka switch dabao. true = dab gaya */'
W="${TMPDIR:-$HOME}"
cp "$FP" "$W/FastPhone.kt.bak2"; cp "$AS" "$W/JarvisAccessibilityService.kt.bak2"

cat > "$W/fp2_helpers.txt" <<'BLOCK'
    // Settings page ka raasta kisi setting ke liye abhi fail hua ho to kuch der seedha tile (har baar dobara page try nahi)
    private fun pageFailKey(t: FastTarget): String = "pagefail_" + t.name

    private fun pageRecentlyFailed(ctx: Context, t: FastTarget): Boolean {
        val at = try { Prefs.str(ctx, pageFailKey(t), "0").toLongOrNull() ?: 0L } catch (e: Exception) { 0L }
        return at > 0L && System.currentTimeMillis() - at < 30 * 60 * 1000L
    }

    private fun markPage(ctx: Context, t: FastTarget, ok: Boolean) {
        try {
            Prefs.setStr(ctx, pageFailKey(t), if (ok) "0" else System.currentTimeMillis().toString())
        } catch (e: Exception) {
        }
    }

BLOCK
cat > "$W/as2_tap.txt" <<'BLOCK'
    /** Click na chale to usi jagah par seedha ungli se tap */
    private fun tapNodeCenter(n: AccessibilityNodeInfo): Boolean {
        val r = Rect()
        n.getBoundsInScreen(r)
        if (r.width() <= 0 || r.height() <= 0) return false
        tapAt(r.exactCenterX(), r.exactCenterY())
        return true
    }

BLOCK

# FastPhone.kt
sed -i 's/if (spec != null) {/if (spec != null \&\& !pageRecentlyFailed(ctx, t)) {/' "$FP"
sed -i 's/if (r != null) return r$/if (r != null) { markPage(ctx, t, true); return r }\n            markPage(ctx, t, false)/' "$FP"
sed -i '/private fun word(on: Boolean): String = if (on) "ON" else "OFF"/{
e cat "'"$W"'/fp2_helpers.txt"
}' "$FP"
# JarvisAccessibilityService.kt
sed -i 's/return clickNodeOrParent(sw)/return clickNodeOrParent(sw) || tapNodeCenter(sw)/' "$AS"
sed -i '/\/\*\* Label wali row ka switch dabao. true = dab gaya \*\//{
e cat "'"$W"'/as2_tap.txt"
}' "$AS"

A=$(grep -c 'pageRecentlyFailed' "$FP" || true); B=$(grep -c 'markPage(ctx, t, ' "$FP" || true); C=$(grep -c 'tapNodeCenter' "$AS" || true)
if [ "$A" != 2 ] || [ "$B" != 2 ] || [ "$C" != 2 ]; then
  cat "$W/FastPhone.kt.bak2" > "$FP"; cat "$W/JarvisAccessibilityService.kt.bak2" > "$AS"
  echo "Verify fail ($A/$B/$C). Dono files wapas purani kar di."; exit 1
fi
echo "OK: FastPhone fix 2 lag gaya (backups: $W)"
echo "Ab: git add -A && git commit -m 'FastPhone: tap fallback, remember failed page route' && git push"
