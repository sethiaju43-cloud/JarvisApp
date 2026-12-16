#!/bin/bash
# Character 2 ki jodi hui default VRM hatao. Character 1 (pehla, Anime_Girl) jaisa tha waisa hi rahega. Character 2 ke liye apni VRM 📂 se chuno.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
for f in "$D/Avatar3DSlots.kt" "$D/Avatar3DActivity.kt" "$D/FloatingAvatar3D.kt"; do [ -f "$f" ] || { echo "❌ $f nahi mili. Zip poori unzip karke chalao."; exit 1; }; done
grep -q "String? = if (clamp(slot) == 1)" "$D/Avatar3DSlots.kt" || { echo "❌ Avatar3DSlots theek se nahi badli."; exit 1; }
[ -f app/src/main/assets/avatar3d/default.vrm ] || { echo "❌ Pehli default VRM (default.vrm) nahi mili, kuch gadbad hai."; exit 1; }
if [ -f app/src/main/assets/avatar3d/default2.vrm ]; then rm -f app/src/main/assets/avatar3d/default2.vrm; echo "✅ Mera daala hua Character 2 hata diya"; else echo "• default2.vrm pehle se nahi hai"; fi
echo "✅ Character 1 (Anime_Girl) wahi hai"
echo "Ho gaya. git add -A && git commit && git push karo."
