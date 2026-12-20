#!/bin/bash
# Location ki ijazat theek: Android 12+ par FINE akeli maangne se dialog hi nahi khulta. Ab FINE + COARSE dono maangte hain (Wi-Fi "ghar pahunchte hi" ke liye). Dobara chalane par double nahi lagta.
set -e
cd "$(dirname "$0")"
M=app/src/main/AndroidManifest.xml
W=app/src/main/java/com/jarvis/app/WifiAutomation.kt
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
need1() { local n; n=$(grep -cF -- "$2" "$1" || true); if [ "$n" != "1" ]; then echo "❌ $3: jagah nahi mili (mile: $n). Kuch badla nahi gaya. Claude ko ye line bhejo."; exit 1; fi; }

# pehle sab jagah check, phir badlav
grep -qF 'ACCESS_COARSE_LOCATION' "$M" || need1 "$M" '<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />' "Manifest"
grep -qF 'Manifest.permission.ACCESS_COARSE_LOCATION' "$W" || need1 "$W" 'arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 7301)' "WifiAutomation"

if grep -qF 'ACCESS_COARSE_LOCATION' "$M"; then echo "• Manifest: pehle se laga hai"; else
  sed -i 's#^\( *\)<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />#&\n\1<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />#' "$M"
  grep -qF 'ACCESS_COARSE_LOCATION' "$M" && echo "✅ Manifest mein COARSE location joda" || { echo "❌ Manifest badla nahi"; exit 1; }
fi
if grep -qF 'Manifest.permission.ACCESS_COARSE_LOCATION' "$W"; then echo "• WifiAutomation: pehle se laga hai"; else
  sed -i 's#arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 7301)#arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 7301)#' "$W"
  grep -qF 'Manifest.permission.ACCESS_COARSE_LOCATION' "$W" && echo "✅ Wi-Fi switch ab dono ijazat maangta hai" || { echo "❌ WifiAutomation badla nahi"; exit 1; }
fi
echo
echo "Ho gaya. git add -A / commit / push karo. App mein: Wi-Fi 'ghar pahunchte hi' switch ON karo, aur dialog mein 'Precise' (sahi location) chuno."
