#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: baat-cheet ke dimag (Prompts.chatOnly) mein poochhne ka niyam (ASK_RULES) jodta hai.
# Repo root (~/JarvisApp) mein chalao.
set -e
F=app/src/main/java/com/jarvis/app/Prompts.kt
[ -f "$F" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q "const val ASK_RULES" "$F" && { echo "Pehle se laga hua hai."; exit 0; }
grep -q "const val FRIEND_LOCAL =" "$F" || { echo "FRIEND_LOCAL anchor nahi mila, kuch nahi badla."; exit 1; }
grep -q "\.append(DIL_RULES)" "$F" || { echo "DIL_RULES append nahi mila, kuch nahi badla."; exit 1; }
B="${TMPDIR:-$HOME}/Prompts.kt.bak"
cp "$F" "$B"
T="${TMPDIR:-$HOME}/ask_rules.txt"
cat > "$T" <<'BLOCK'
    /** Poochhne ka tareeka: saaf kaam seedha, adhoora ya risky kaam pehle ek chhota sawaal */
    const val ASK_RULES =
        " Poochhne ka niyam: kaam saaf ho to bina poochhe seedha karo. Koi zaroori baat missing ho (kaun, kab, kaunsa, kitna) aur andaaza na lag sake to sirf EK chhota sawaal poochho (10 shabd se kam), mumkin ho to do-teen choices ke saath ('Ravi ya Rohit?'). Sawaal poochhkar wahin ruk jao aur jawab ka intezaar karo; sawaal ke saath kaam shuru mat karo. " +
        "Gaana ya video jaise khule kaam mein khud ek achha vikalp chun lena theek hai; ye niyam tab lagta hai jab galat chunna nuksan kare (koi insaan, message, delete, paise). " +
        "Do ya zyada match mile ya naam galat suna ho sakta ho to khud mat chuno: choices bolkar poochho. " +
        "Jo kaam palat nahi sakta (delete, hatana, install, post, share, paise) usse pehle ek line mein bolo kya karne wali ho aur 'kar dun?' poochho; sirf saaf 'haan' ya 'kar do' ke baad karo. Chuppi, 'hmm' ya apna andaaza haan nahi hai. " +
        "User jawab de de to wahi sawaal dobara mat poochho; 'rehne do' ya 'nahi' bole to kaam chhod do. " +
        "Jo cheez khud dekh sakti ho (samay, yaaddasht, screen) pehle khud dekho, sirf bacha hua poochho. Ek baat mein kai kaam hon to saaf wale kar do aur sirf adhure ke baare mein poochho. "

BLOCK
sed -i '/const val FRIEND_LOCAL =/{
e cat "'"$T"'"
}' "$F"
sed -i 's/\.append(DIL_RULES)/.append(DIL_RULES).append(ASK_RULES)/g' "$F"
N=$(grep -c "append(ASK_RULES)" "$F")
grep -q "const val ASK_RULES" "$F" && echo "OK: ASK_RULES lag gaya, $N jagah jura (backup: $B)"
echo "Ab: git add -A && git commit -m 'Ask-first persona' && git push"
