#!/bin/bash
# Raat ka Quiet mode: dheemi awaaz + chhote jawab. Chat, floating Jarvi, Assist, 3 prompt aur Settings mein 2 cheezein. Dobara chalane par double nahi lagta.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
CHAT=$D/ChatActivity.kt; FLOAT=$D/FloatingService.kt; ASSIST=$D/AssistActivity.kt; PROMPTS=$D/Prompts.kt; SETTINGS=$D/SettingsActivity.kt
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
for f in "$D/QuietLogic.kt" "$D/QuietMode.kt"; do [ -f "$f" ] || { echo "❌ $f nahi mili. Zip poori unzip karke phir chalao."; exit 1; }; done
need1() { local n; n=$(grep -cF -- "$2" "$1" || true); if [ "$n" != "1" ]; then echo "❌ $3: jagah nahi mili (mile: $n). Kuch badla nahi gaya. Claude ko ye line bhejo."; exit 1; fi; }
need3() { local n; n=$(grep -cF -- "$2" "$1" || true); if [ "$n" != "3" ]; then echo "❌ $3: 3 jagah chahiye, mili $n. Kuch badla nahi gaya. Claude ko batao."; exit 1; fi; }
# pehle sab jagah check, phir badlav
grep -q "QuietMode" "$CHAT"     || need1 "$CHAT" 't.speak(parts[i], mode, null, id)' "ChatActivity"
grep -q "QuietMode" "$FLOAT"    || need1 "$FLOAT" 't.speak(parts[i], mode, null, id)' "FloatingService"
grep -q "QuietMode" "$ASSIST"   || need1 "$ASSIST" 't.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvi_assist")' "AssistActivity"
grep -q "QuietMode" "$PROMPTS"  || need3 "$PROMPTS" 'DrivingMode.line(ctx)' "Prompts"
grep -q "QuietMode" "$SETTINGS" || need1 "$SETTINGS" 'container.addView(f3dB)' "SettingsActivity (pehle jarvis_slots.zip lagao)"

for F in "$CHAT" "$FLOAT"; do
  if grep -q "QuietMode" "$F"; then echo "• $(basename $F): pehle se laga hai"; else
    sed -i 's#t\.speak(parts\[i\], mode, null, id)#t.speak(parts[i], mode, QuietMode.params(applicationContext), id)#' "$F"; echo "✅ $(basename $F) mein dheemi awaaz"; fi
done
if grep -q "QuietMode" "$ASSIST"; then echo "• AssistActivity: pehle se laga hai"; else
  sed -i 's#t\.speak(clean, TextToSpeech\.QUEUE_FLUSH, null, "jarvi_assist")#t.speak(clean, TextToSpeech.QUEUE_FLUSH, QuietMode.params(applicationContext), "jarvi_assist")#' "$ASSIST"; echo "✅ AssistActivity mein dheemi awaaz"; fi
if grep -q "QuietMode" "$PROMPTS"; then echo "• Prompts: pehle se laga hai"; else
  sed -i 's#DrivingMode\.line(ctx)#DrivingMode.line(ctx) + QuietMode.line(ctx)#g' "$PROMPTS"; echo "✅ Prompts mein chhote jawab ki line (3 jagah)"; fi
if grep -q "QuietMode" "$SETTINGS"; then echo "• Settings: pehle se laga hai"; else
  cat > "$SETTINGS.blk" <<'BLK'
        container.addView(UiKit.switchRow(c, "🌙 Raat ka Quiet mode: dheemi awaaz, chhote jawab", Prefs.bool(c, "quiet_on", false)) {
            Prefs.setBool(c, "quiet_on", it)
        })
        container.addView(UiKit.button(c, "🌙 Quiet ka samay aur awaaz badlo") {
            QuietMode.showSettings(this)
        })
BLK
  a=$(grep -nF -- 'container.addView(f3dB)' "$SETTINGS" | head -1 | cut -d: -f1)
  sed -i "${a}r $SETTINGS.blk" "$SETTINGS"; rm -f "$SETTINGS.blk"
  grep -q "QuietMode.showSettings" "$SETTINGS" && echo "✅ Settings mein Quiet switch aur button" || { echo "❌ Settings badla nahi"; exit 1; }
fi
echo
echo "Ho gaya. git add/commit/push karo. App: Settings > 🌙 Raat ka Quiet mode (shuru mein band; samay 22:00-07:00, awaaz 50%)."
