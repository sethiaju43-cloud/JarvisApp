#!/bin/bash
# "Ghar ke Wi-Fi se judte hi ek kaam": Settings mein switch aur button, app shuru hote hi sunna, Manifest mein location ki ijazat.
# jarvis_slots.zip pehle lagi honi chahiye. Dobara chalane par kuch double nahi hota.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
APP=$D/JarvisApp.kt; ST=$D/SettingsActivity.kt; MF=app/src/main/AndroidManifest.xml; BLK=tmpblk3/settings_block.txt
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
for f in "$D/WifiAutomation.kt" "$D/WifiAutomationLogic.kt"; do [ -f "$f" ] || { echo "❌ $f nahi mili. Zip poori unzip karke chalao."; exit 1; }; done
cnt() { grep -cF -- "$2" "$1" || true; }
chk() { local n; n=$(cnt "$1" "$2"); if [ "$n" != "$3" ]; then echo "❌ $4: $3 jagah chahiye, mili $n. Kuch badla nahi gaya. Claude ko ye batao."; exit 1; fi; }
grep -q "WifiAutomation" "$APP" || chk "$APP" 'DeviceEvents.start(this)' 1 "JarvisApp"
grep -q "ACCESS_FINE_LOCATION" "$MF" || chk "$MF" '<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />' 1 "Manifest"
if ! grep -q "WifiAutomation" "$ST"; then
  chk "$ST" 'container.addView(f3dB)' 1 "Settings (pehle jarvis_slots.zip lagao)"
  [ -f "$BLK" ] || { echo "❌ $BLK nahi mili. Zip poori unzip karke chalao."; exit 1; }
fi

if grep -q "WifiAutomation" "$APP"; then echo "• JarvisApp: pehle se laga hai"; else
  sed -i 's#^\([[:space:]]*\)DeviceEvents\.start(this)#&\n\1WifiAutomation.start(this)#' "$APP"; echo "✅ JarvisApp: Wi-Fi sunna shuru"; fi
if grep -q "ACCESS_FINE_LOCATION" "$MF"; then echo "• Manifest: pehle se laga hai"; else
  sed -i 's#^\([[:space:]]*\)<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />#&\n\1<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />#' "$MF"; echo "✅ Manifest: location ki ijazat (Wi-Fi ka naam padhne ke liye)"; fi
if grep -q "WifiAutomation" "$ST"; then echo "• Settings: pehle se laga hai"; else
  a=$(grep -nF -- 'container.addView(f3dB)' "$ST" | head -1 | cut -d: -f1)
  sed -i "${a}r $BLK" "$ST"
  grep -q "WifiAutomation.showEditor" "$ST" && echo "✅ Settings: switch aur button" || { echo "❌ Settings badla nahi"; exit 1; }
fi
rm -rf tmpblk3
echo
echo "Ho gaya. git add/commit/push karo."
echo "App: Settings > 🏠 Ghar ke Wi-Fi se judte hi ek kaam karo (switch ON karo, location ki ijazat do, Wi-Fi ka naam aur kaam likho)."
