#!/bin/bash
# Bada default 3D model (default.vrm, 18 MB) hatao. Aapki chuni hui VRM file (current.vrm / slot2.vrm) nahi chhoti jaati. Dobara chalane par double nahi lagta.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
SLOTS=$D/Avatar3DSlots.kt; ACT=$D/Avatar3DActivity.kt
VRM=app/src/main/assets/avatar3d/default.vrm
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
need1() { local n; n=$(grep -cF -- "$2" "$1" || true); if [ "$n" != "1" ]; then echo "❌ $3: jagah nahi mili (mile: $n). Kuch badla nahi gaya. Claude ko ye line bhejo."; exit 1; fi; }

# pehle sab jagah check, phir badlav
grep -qF 'fileOk(file(ctx, slot))' "$SLOTS" || need1 "$SLOTS" 'fun hasModel(ctx: Context, slot: Int): Boolean = clamp(slot) == 1 || fileOk(file(ctx, 2))' "Avatar3DSlots hasModel"
grep -qF 'fun defaultAsset(slot: Int): String? = null' "$SLOTS" || need1 "$SLOTS" 'fun defaultAsset(slot: Int): String? = if (clamp(slot) == 1) "avatar3d/default.vrm" else null' "Avatar3DSlots defaultAsset"
grep -qF 'ka VRM hata diya."' "$ACT" && ! grep -qF 'Default character wapas aa gaya.' "$ACT" || need1 "$ACT" 'if (slot == 1) "Default character wapas aa gaya." else "Character 2 ka VRM hata diya."' "Avatar3DActivity toast"

if grep -qF 'fileOk(file(ctx, slot))' "$SLOTS"; then echo "• hasModel: pehle se badla hua hai"; else
  sed -i 's#fun hasModel(ctx: Context, slot: Int): Boolean = clamp(slot) == 1 || fileOk(file(ctx, 2))#fun hasModel(ctx: Context, slot: Int): Boolean = fileOk(file(ctx, slot))#' "$SLOTS"
  sed -i 's#^    /\*\* slot 1 hamesha chalta hai (default ke saath); slot 2 tabhi jab uski file ho \*/#    /** character tabhi dikhta hai jab uski VRM file ho (dono slot) */#' "$SLOTS"
  echo "✅ hasModel: ab file ho tabhi 3D dikhega"
fi
if grep -qF 'fun defaultAsset(slot: Int): String? = null' "$SLOTS"; then echo "• defaultAsset: pehle se khali hai"; else
  sed -i 's#fun defaultAsset(slot: Int): String? = if (clamp(slot) == 1) "avatar3d/default.vrm" else null#fun defaultAsset(slot: Int): String? = null#' "$SLOTS"
  sed -i 's#^    /\*\* app ke andar rakhi default VRM (assets mein); sirf slot 1 ki hai \*/#    /** app ke andar ab koi default VRM nahi (APK halki rakhne ke liye) */#' "$SLOTS"
  sed -i 's#^ \* Slot 1 ki file purane naam (current.vrm) par hi hai, isliye pehle se chuni hui file waisi hi chalti rahegi;# * Slot 1 ki file purane naam (current.vrm) par hi hai, isliye pehle se chuni hui file waisi hi chalti rahegi.#' "$SLOTS"
  sed -i 's#^ \* file na ho to app ke saath aayi default chalti hai\..*# * App ke saath koi default model nahi aata: dono slot mein pehle VRM chuno.#' "$SLOTS"
  echo "✅ defaultAsset: ab koi default model nahi"
fi
if grep -qF 'Default character wapas aa gaya.' "$ACT"; then
  sed -i 's#if (slot == 1) "Default character wapas aa gaya." else "Character 2 ka VRM hata diya."#"Character $slot ka VRM hata diya."#' "$ACT"
  echo "✅ ↩️ button ka message theek kiya"
else echo "• Avatar3DActivity: pehle se theek hai"; fi
if [ -f "$VRM" ]; then rm -f "$VRM"; echo "✅ default.vrm (18 MB) hata di"; else echo "• default.vrm pehle se nahi hai"; fi

echo
echo "Ho gaya. git add -A / commit / push karo. APK lagbhag 18 MB halki hogi. Apni chuni hui VRM file par koi asar nahi."
