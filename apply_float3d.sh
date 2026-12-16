#!/bin/bash
# Floating Jarvi mein 3D character (switch ke peeche, shuru mein BAND). jarvis_avatar3d.zip pehle lag chuki honi chahiye.
# Dobara chalane par kuch double nahi hota.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
FLOAT=$D/FloatingService.kt
SETTINGS=$D/SettingsActivity.kt
if [ ! -f app/build.gradle.kts ]; then echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; fi
for f in "$D/Avatar3DLogic.kt" "$D/AvatarSpeech.kt" "$D/FloatingAvatar3D.kt"; do
  [ -f "$f" ] || { echo "❌ $f nahi mili. Pehle jarvis_avatar3d.zip lagao, phir ye zip poori unzip karo."; exit 1; }
done
grep -q "AvatarSpeech.start" "$FLOAT" || { echo "❌ Pehle jarvis_avatar3d.zip ka apply_avatar3d.sh chalao (hook nahi mila)."; exit 1; }
grep -q "Avatar3DActivity::class.java" "$SETTINGS" || { echo "❌ Pehle jarvis_avatar3d.zip ka apply_avatar3d.sh chalao (Settings button nahi mila)."; exit 1; }

need1() { local n; n=$(grep -cF -- "$2" "$1" || true); if [ "$n" != "1" ]; then echo "❌ $3: jagah nahi mili (mile: $n). Kuch badla nahi gaya. Claude ko ye line bhejo."; exit 1; fi; }
if ! grep -q "FloatingAvatar3D" "$FLOAT"; then
  need1 "$FLOAT" 'private var pet: PetAnimator? = null' "FloatingService field"
  need1 "$FLOAT" 'pet = PetAnimator(applicationContext, petBox, front, back)' "FloatingService pet"
  need1 "$FLOAT" 'pet?.release()' "FloatingService onDestroy"
fi
if ! grep -q "float_3d" "$SETTINGS"; then need1 "$SETTINGS" 'startActivity(Intent(c, Avatar3DActivity::class.java))' "Settings"; fi

if grep -q "FloatingAvatar3D" "$FLOAT"; then echo "• FloatingService: pehle se laga hai"; else
  sed -i 's#^\([[:space:]]*\)private var pet: PetAnimator? = null#&\n\1private var avatar3d: FloatingAvatar3D? = null#' "$FLOAT"
  sed -i 's#^\([[:space:]]*\)pet = PetAnimator(applicationContext, petBox, front, back)#&\n\1if (Prefs.bool(applicationContext, "float_3d", false)) {\n\1    avatar3d = FloatingAvatar3D(applicationContext, petBox as android.widget.FrameLayout, front, back)\n\1    avatar3d?.start()\n\1}#' "$FLOAT"
  sed -i 's#^\([[:space:]]*\)pet?.release()#\1avatar3d?.stop()\n\1avatar3d = null\n&#' "$FLOAT"
  if grep -q "avatar3d?.start()" "$FLOAT" && grep -q "avatar3d?.stop()" "$FLOAT" && grep -q "private var avatar3d" "$FLOAT"; then echo "✅ FloatingService mein 3D jodi"; else echo "❌ FloatingService badla nahi theek se"; exit 1; fi
fi

if grep -q "float_3d" "$SETTINGS"; then echo "• Settings: pehle se laga hai"; else
  awk '{print} /startActivity\(Intent\(c, Avatar3DActivity::class.java\)\)/ {f=1; next} f==1 {f=2}
       f==2 {print "        container.addView(UiKit.switchRow(c, \"Floating Jarvi mein bhi 3D character (battery zyada lagti hai)\", Prefs.bool(c, \"float_3d\", false)) {"; print "            Prefs.setBool(c, \"float_3d\", it)"; print "            Avatars.restartFloating(c)"; print "        })"; f=0}' "$SETTINGS" > "$SETTINGS.new"
  if grep -q "float_3d" "$SETTINGS.new"; then mv "$SETTINGS.new" "$SETTINGS"; echo "✅ Settings mein switch jodi"; else rm -f "$SETTINGS.new"; echo "❌ Settings badla nahi"; exit 1; fi
fi
echo
echo "Ho gaya. git add/commit/push karo. Phir app: Settings > 'Floating Jarvi mein bhi 3D character' switch ON."
