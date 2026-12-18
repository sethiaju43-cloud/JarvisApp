#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: dheemi baat-cheet ka hisaab. Jawab 6 second se zyada le to "error batao" mein tag SLOW dikhega
# (kitne second, kya poochha, aur pichla tool-mode trace). Behavior nahi badalta.
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
BR=$D/Brain.kt
[ -f "$BR" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q '"SLOW"' "$BR" && { echo "Pehle se laga hua hai."; exit 0; }
A1='        val reply = askSmartPlain(context, history)'
A2='            SuspectCheck.shortenLongUrls(reply)'
[ "$(grep -cxF "$A1" "$BR" || true)" = 1 ] || { echo "Wrapper anchor 1 nahi mila (pehle apply_suspect_check_v3.sh chalana zaroori), kuch nahi badla."; exit 1; }
[ "$(grep -cxF "$A2" "$BR" || true)" = 1 ] || { echo "Wrapper anchor 2 nahi mila, kuch nahi badla."; exit 1; }
W="${TMPDIR:-$HOME}"
cp "$BR" "$W/Brain.kt.bak3"
cat > "$W/sl_after.txt" <<'BLOCK'
        val tookMs = System.currentTimeMillis() - t0
BLOCK
cat > "$W/sl_before2.txt" <<'BLOCK'
            if (tookMs > 6000L) {
                ErrorLog.recordText(
                    context, "SLOW",
                    (tookMs / 1000L).toString() + " sec | user: " + userText.take(80) +
                        " | trace: " + ToolBrain.traceReport().take(200).replace("\n", " | ")
                )
            }
BLOCK
sed -i '/^        val reply = askSmartPlain(context, history)$/{
e echo "        val t0 = System.currentTimeMillis()"
r '"$W"'/sl_after.txt
}' "$BR"
sed -i '/^            SuspectCheck.shortenLongUrls(reply)$/{
e cat "'"$W"'/sl_before2.txt"
}' "$BR"
N1=$(grep -c 'val t0 = System.currentTimeMillis()' "$BR" || true); N2=$(grep -c '"SLOW"' "$BR" || true); N3=$(grep -c 'val tookMs' "$BR" || true)
if [ "$N1" != 1 ] || [ "$N2" != 1 ] || [ "$N3" != 1 ]; then
  cat "$W/Brain.kt.bak3" > "$BR"; echo "Verify fail ($N1/$N2/$N3). Brain.kt wapas purani kar di."; exit 1
fi
echo "OK: SLOW log lag gaya (backup: $W/Brain.kt.bak3)"
echo "Ab: git add -A && git commit -m 'Slow reply log' && git push"
