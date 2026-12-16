#!/bin/bash
# Character 2 ko app ke saath aayi default VRM dena. Sirf files badalti hain (unzip -o ke baad), Settings/Manifest ko haath nahi lagta.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
for f in "$D/Avatar3DSlots.kt" "$D/Avatar3DActivity.kt" "$D/FloatingAvatar3D.kt" app/src/main/assets/avatar3d/default2.vrm; do
  [ -f "$f" ] || { echo "❌ $f nahi mili. Zip poori unzip karke phir chalao."; exit 1; }
done
grep -q "defaultAsset" "$D/Avatar3DSlots.kt" && grep -q "Avatar3DSlots.defaultAsset" "$D/Avatar3DActivity.kt" && grep -q "Avatar3DSlots.defaultAsset" "$D/FloatingAvatar3D.kt" || { echo "❌ Files theek se nahi badli."; exit 1; }
grep -q "float_3d_slot" "$D/SettingsActivity.kt" || { echo "⚠️ jarvis_slots.zip abhi tak nahi laga tha; pehle usse lagao."; exit 1; }
echo "✅ Character 2 ko default VRM mil gayi"
echo "Ho gaya. git add/commit/push karo."
