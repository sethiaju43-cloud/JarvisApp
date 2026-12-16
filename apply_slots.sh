#!/bin/bash
# Do alag 3D character (1 aur 2), floating mein har ek ka apna switch. jarvis_avatar3d.zip aur jarvis_float3d.zip pehle lag chuki honi chahiye.
# Dobara chalane par kuch double nahi hota.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
SETTINGS=$D/SettingsActivity.kt
FLOAT=$D/FloatingService.kt
BLK=tmpblk/block.kt.txt
if [ ! -f app/build.gradle.kts ]; then echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; fi
for f in "$D/Avatar3DSlots.kt" "$D/Avatar3DActivity.kt" "$D/FloatingAvatar3D.kt"; do
  [ -f "$f" ] || { echo "❌ $f nahi mili. Zip poori unzip karke phir chalao."; exit 1; }
done
grep -q "avatar3d?.start()" "$FLOAT" || { echo "❌ Pehle jarvis_float3d.zip lagao (floating wala hissa nahi mila)."; exit 1; }
grep -q "Avatar3DActivity::class.java" "$SETTINGS" || { echo "❌ Pehle jarvis_avatar3d.zip lagao (Settings button nahi mila)."; exit 1; }

if grep -q "float_3d_slot" "$SETTINGS"; then
  echo "• Settings: pehle se laga hai"
else
  [ -f "$BLK" ] || { echo "❌ $BLK nahi mili. Zip poori unzip karke phir chalao."; exit 1; }
  OLD='Floating Jarvi mein bhi 3D character (battery'
  n=$(grep -cF -- "$OLD" "$SETTINGS" || true)
  [ "$n" = "1" ] || { echo "❌ Purana switch nahi mila (mile: $n). Kuch badla nahi gaya. Claude ko batao."; exit 1; }
  a=$(grep -nF -- "Avatar3DActivity::class.java" "$SETTINGS" | head -1 | cut -d: -f1)
  [ -n "$a" ] || { echo "❌ Settings mein jagah nahi mili."; exit 1; }
  cp "$SETTINGS" "$SETTINGS.bak"
  # purana ek switch (4 line) hatao, uski jagah do switch
  sed -i "/$OLD/,+3d" "$SETTINGS"
  a=$(grep -nF -- "Avatar3DActivity::class.java" "$SETTINGS" | head -1 | cut -d: -f1)
  sed -i "$((a+1))r $BLK" "$SETTINGS"
  if grep -q "float_3d_slot" "$SETTINGS" && ! grep -qF -- "$OLD" "$SETTINGS"; then rm -f "$SETTINGS.bak"; echo "✅ Settings mein do switch (Character 1 / 2) lage"; else mv "$SETTINGS.bak" "$SETTINGS"; echo "❌ Settings theek se nahi badla, purana wapas rakh diya"; exit 1; fi
fi
rm -rf tmpblk
echo
echo "Ho gaya. git add/commit/push karo."
echo "App mein: 3D Character screen ke upar 1 / 2 se character badlo, 📂 se har ek ki VRM chuno; Settings mein jiska switch ON karoge wahi floating mein dikhega."
