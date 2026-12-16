#!/bin/bash
# Floating mein 3D chalte waqt purani tasveer wala Jarvi ab nahi dikhega. Sirf ek file badalti hai (unzip -o ke baad).
set -e
cd "$(dirname "$0")"
F=app/src/main/java/com/jarvis/app/FloatingAvatar3D.kt
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
grep -q "hidePng()" "$F" && grep -q "Avatar3DSlots.defaultAsset" "$F" || { echo "❌ $F theek se nahi badli. Zip poori unzip karke chalao."; exit 1; }
echo "✅ Floating 3D ka fix lag gaya"
echo "Ho gaya. git add/commit/push karo."
