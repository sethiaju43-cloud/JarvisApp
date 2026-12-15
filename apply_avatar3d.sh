#!/bin/bash
# 3D Character (VRM) patch: 4 chhote badlav (Manifest, Settings, ChatActivity, FloatingService) + proguard. Dobara chalane par kuch double nahi hota.
set -e
cd "$(dirname "$0")"
if [ ! -f app/build.gradle.kts ]; then
  echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1
fi
D=app/src/main/java/com/jarvis/app
MANIFEST=app/src/main/AndroidManifest.xml
SETTINGS=$D/SettingsActivity.kt
CHAT=$D/ChatActivity.kt
FLOAT=$D/FloatingService.kt
PRO=app/proguard-rules.pro

for f in "$D/Avatar3DActivity.kt" "$D/Avatar3DLogic.kt" "$D/AvatarSpeech.kt" app/src/main/assets/avatar3d/avatar.bundle.js; do
  [ -f "$f" ] || { echo "❌ $f nahi mili. Zip poori unzip karke phir chalao."; exit 1; }
done

# pehle sab jagah check karo (kuch badalne se pehle), taaki aadha-adhura kuch na rahe
need1() { # file pattern naam
  local n; n=$(grep -cF -- "$2" "$1" || true)
  if [ "$n" != "1" ]; then echo "❌ $3: jagah nahi mili (mile: $n). Kuch badla nahi gaya. Claude ko ye line bhejo."; exit 1; fi
}
grep -q "Avatar3DActivity" "$MANIFEST" || need1 "$MANIFEST" '<activity android:name=".AvatarActivity" android:exported="false" />' "Manifest"
grep -q "Avatar3DActivity" "$SETTINGS" || need1 "$SETTINGS" 'startActivity(Intent(c, AvatarActivity::class.java))' "SettingsActivity"
for F in "$CHAT" "$FLOAT"; do
  grep -q "AvatarSpeech" "$F" || { need1 "$F" 't.speak(parts[i], mode, null, id)' "$(basename $F) speak"; need1 "$F" 'override fun onDone(utteranceId: String?) {' "$(basename $F) onDone"; }
done

# 1) Manifest
if grep -q "Avatar3DActivity" "$MANIFEST"; then echo "• Manifest: pehle se laga hai"; else
  sed -i 's#^\([[:space:]]*\)<activity android:name=".AvatarActivity" android:exported="false" />#&\n\1<activity android:name=".Avatar3DActivity" android:exported="false" android:configChanges="orientation|screenSize|keyboardHidden" />#' "$MANIFEST"
  echo "✅ Manifest mein screen jodi"; fi

# 2) Settings mein button (purane 3D Avatar button ke theek neeche)
if grep -q "Avatar3DActivity" "$SETTINGS"; then echo "• Settings: pehle se laga hai"; else
  awk '{print} /startActivity\(Intent\(c, AvatarActivity::class.java\)\)/ {f=1; next} f==1 {f=2}
       f==2 {print "        container.addView(UiKit.button(c, \"🧍 3D Character (VRM) — bolta, palak jhapakta\") {"; print "            startActivity(Intent(c, Avatar3DActivity::class.java))"; print "        })"; f=0}' "$SETTINGS" > "$SETTINGS.new"
  if grep -q "Avatar3DActivity" "$SETTINGS.new"; then mv "$SETTINGS.new" "$SETTINGS"; echo "✅ Settings mein 3D Character button jodi"; else rm -f "$SETTINGS.new"; echo "❌ Settings badla nahi"; exit 1; fi; fi

# 3) Chat + Floating: bolna shuru/band hone ki khabar
for F in "$CHAT" "$FLOAT"; do
  if grep -q "AvatarSpeech" "$F"; then echo "• $(basename $F): pehle se laga hai"; else
    sed -i 's#^\([[:space:]]*\)\(.*\)t\.speak(parts\[i\], mode, null, id)#\1AvatarSpeech.start(parts[i])\n&#' "$F"
    sed -i 's#^\([[:space:]]*\)override fun onDone(utteranceId: String?) {#&\n\1    if (!TtsChunker.isMid(utteranceId)) AvatarSpeech.stop()#' "$F"
    if grep -q "AvatarSpeech.start" "$F" && grep -q "AvatarSpeech.stop" "$F"; then echo "✅ $(basename $F) mein hook laga diya"; else echo "❌ $(basename $F) mein hook nahi laga"; exit 1; fi
  fi
done

# 4) proguard (abhi minify band hai, par aage kabhi chalu ho to bridge na hate)
if grep -q "Avatar3DActivity" "$PRO"; then echo "• proguard: pehle se laga hai"; else
  printf '\n# 3D Character: JS bridge ke tareeke R8 se hata na diye jayen\n-keepclassmembers class com.jarvis.app.Avatar3DActivity$Bridge { @android.webkit.JavascriptInterface <methods>; }\n' >> "$PRO"
  echo "✅ proguard mein rule jodi"; fi

echo
echo "Ho gaya. Ab git add/commit/push karo, GitHub Actions APK banayega."
echo "App mein: Settings > 🧍 3D Character (VRM)"
