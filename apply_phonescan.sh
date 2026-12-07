#!/bin/bash
# Phone Scan patch: 3 chhote badlav (Brain.kt, AndroidManifest.xml, JarvisApp.kt). Dobara chalane par kuch double nahi hota.
set -e
cd "$(dirname "$0")"
if [ ! -f app/build.gradle.kts ]; then
  echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1
fi

BRAIN=app/src/main/java/com/jarvis/app/Brain.kt
MANIFEST=app/src/main/AndroidManifest.xml
APPKT=app/src/main/java/com/jarvis/app/JarvisApp.kt

# 1) Brain.kt mein hook
if grep -q "PhoneScan.handle" "$BRAIN"; then
  echo "• Brain.kt: pehle se laga hai"
else
  n=$(grep -c "if (DoctorLogic.isCommand(userText)) return Doctor.report(context)" "$BRAIN" || true)
  if [ "$n" != "1" ]; then echo "❌ Brain.kt mein jagah nahi mili (mile: $n). Kuch badla nahi gaya. Claude ko ye line bhejo."; exit 1; fi
  sed -i '/if (DoctorLogic.isCommand(userText)) return Doctor.report(context)/r phonescan_hook.txt' "$BRAIN"
  echo "✅ Brain.kt mein hook laga diya"
fi

# 2) Manifest mein Settings app dikhne ki ijazat (taaki scan settings pages dhundh sake)
if grep -q 'package android:name="com.android.settings"' "$MANIFEST"; then
  echo "• Manifest: pehle se laga hai"
else
  if ! grep -q "<queries>" "$MANIFEST"; then echo "❌ Manifest mein <queries> nahi mila. Kuch aage nahi badla."; exit 1; fi
  sed -i '0,/<queries>/s//<queries>\n        <package android:name="com.android.settings" \/>/' "$MANIFEST"
  echo "✅ Manifest mein queries line jodi"
fi

# 3) JarvisApp.kt mein error log shuru
if grep -q "ErrorLog.install" "$APPKT"; then
  echo "• JarvisApp.kt: pehle se laga hai"
else
  sed -i 's/^\([[:space:]]*\)DeviceEvents\.start(this)$/&\n\1ErrorLog.install(this)/' "$APPKT"
  if grep -q "ErrorLog.install" "$APPKT"; then echo "✅ JarvisApp.kt mein error log jodi"; else echo "⚠️ JarvisApp.kt mein jagah nahi mili (zaroori nahi, Brain wala hook crash bhi pakad lega)"; fi
fi

rm -f phonescan_hook.txt
echo ""
echo "Patch lag gaya. Ab: git add -A && git commit -m 'Phone Scan' && git push"
rm -f "$0"
