#!/bin/bash
# Har 3D character ka apna naam/persona, apni chat history aur chhoti yaaddasht. jarvis_slots.zip pehle lagi honi chahiye.
# Dobara chalane par kuch double nahi hota. Pehle sab jagah check hoti hai; kuch na mile to kuch badalta nahi.
set -e
cd "$(dirname "$0")"
D=app/src/main/java/com/jarvis/app
CS=$D/ChatStore.kt; BR=$D/Brain.kt; PR=$D/Prompts.kt; AC=$D/AnswerCache.kt; ST=$D/SettingsActivity.kt
BLK=tmpblk2/settings_block.txt
[ -f app/build.gradle.kts ] || { echo "❌ Ye JarvisApp folder nahi lag raha. ~/JarvisApp ke andar chalao."; exit 1; }
for f in "$D/Characters.kt" "$D/CharactersLogic.kt"; do [ -f "$f" ] || { echo "❌ $f nahi mili. Zip poori unzip karke chalao."; exit 1; }; done
[ -f "$D/Avatar3DSlots.kt" ] || { echo "❌ Pehle jarvis_slots.zip lagao (Avatar3DSlots nahi mili)."; exit 1; }
cnt() { grep -cF -- "$2" "$1" || true; }
chk() { local n; n=$(cnt "$1" "$2"); if [ "$n" != "$3" ]; then echo "❌ $4: $3 jagah chahiye, mili $n. Kuch badla nahi gaya. Claude ko ye batao."; exit 1; fi; }
grep -q "Characters\." "$CS" || chk "$CS" 'getSharedPreferences(PREFS, Context.MODE_PRIVATE)' 1 "ChatStore"
if ! grep -q "Characters\." "$BR"; then
  chk "$BR" 'getSharedPreferences("jarvis_mem", Context.MODE_PRIVATE)' 2 "Brain yaaddasht"
  chk "$BR" 'if (memLoaded) return' 1 "Brain loadMemory"
  chk "$BR" 'private var memLoaded = false' 1 "Brain memLoaded"
fi
grep -q "Characters\." "$PR" || chk "$PR" 'DrivingMode.line(ctx)' 3 "Prompts"
grep -q "Characters\." "$AC" || chk "$AC" 'fun enabled(ctx: Context): Boolean = Prefs.bool(ctx, "answer_cache", true)' 1 "AnswerCache"
if ! grep -q "Characters\." "$ST"; then
  chk "$ST" 'container.addView(f3dB)' 1 "Settings (jarvis_slots.zip chahiye)"
  chk "$ST" 'ChatStore.clear(c); ChatStore.clearArchive(c); Brain.clearMemory(c)' 1 "Settings mitao"
  [ -f "$BLK" ] || { echo "❌ $BLK nahi mili. Zip poori unzip karke chalao."; exit 1; }
fi

if grep -q "Characters\." "$CS"; then echo "• ChatStore: pehle se laga hai"; else
  sed -i 's#getSharedPreferences(PREFS, Context\.MODE_PRIVATE)#getSharedPreferences(Characters.chatPrefs(ctx), Context.MODE_PRIVATE)#' "$CS"; echo "✅ ChatStore: har character ki apni chat"; fi
if grep -q "Characters\." "$BR"; then echo "• Brain: pehle se laga hai"; else
  sed -i 's#getSharedPreferences("jarvis_mem", Context\.MODE_PRIVATE)#getSharedPreferences(Characters.memPrefs(ctx), Context.MODE_PRIVATE)#' "$BR"
  sed -i 's#^\([[:space:]]*\)private var memLoaded = false#&\n\1private var memChar = 1#' "$BR"
  sed -i 's#^\([[:space:]]*\)if (memLoaded) return#\1val chNow = Characters.active(ctx)\n\1if (memLoaded \&\& memChar == chNow) return\n\1if (memLoaded) { memory.clear(); lastScreen = "" }\n\1memChar = chNow#' "$BR"
  echo "✅ Brain: har character ki apni chhoti yaaddasht"; fi
if grep -q "Characters\." "$PR"; then echo "• Prompts: pehle se laga hai"; else
  sed -i 's#DrivingMode\.line(ctx)#DrivingMode.line(ctx) + Characters.line(ctx)#g' "$PR"; echo "✅ Prompts: naam/persona ki line (3 jagah)"; fi
if grep -q "Characters\." "$AC"; then echo "• AnswerCache: pehle se laga hai"; else
  sed -i 's#fun enabled(ctx: Context): Boolean = Prefs\.bool(ctx, "answer_cache", true)#fun enabled(ctx: Context): Boolean = Prefs.bool(ctx, "answer_cache", true) \&\& Characters.line(ctx).isEmpty()#' "$AC"; echo "✅ AnswerCache: persona ho to purane jawab nahi milte"; fi
if grep -q "Characters\." "$ST"; then echo "• Settings: pehle se laga hai"; else
  sed -i 's#ChatStore\.clear(c); ChatStore\.clearArchive(c); Brain\.clearMemory(c)#ChatStore.clear(c); ChatStore.clearArchive(c); Brain.clearMemory(c); Characters.wipeAll(c)#' "$ST"
  a=$(grep -nF -- 'container.addView(f3dB)' "$ST" | head -1 | cut -d: -f1)
  sed -i "${a}r $BLK" "$ST"
  grep -q "Characters.showEditor" "$ST" && grep -q "Characters.wipeAll" "$ST" && echo "✅ Settings: persona ka button, aur 'sab mitao' mein dono character" || { echo "❌ Settings theek se nahi badla"; exit 1; }
fi
rm -rf tmpblk2
echo
echo "Ho gaya. git add/commit/push karo."
echo "App: Settings > 🎭 Character ka naam aur persona. Jiska floating 3D switch ON, wahi baat karega aur uski alag chat hogi."
