#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: poochhne wala dimag (ToolPrompt.RULES mein niyam jodta hai).
# Repo root (~/JarvisApp) mein chalao.
set -e
F=app/src/main/java/com/jarvis/app/ToolAgent.kt
[ -f "$F" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q "POOCHHNE KA NIYAM" "$F" && { echo "Pehle se laga hua hai."; exit 0; }
grep -q 'Kaam hone ke baad ek chhota Hinglish jawab' "$F" || { echo "Anchor line nahi mili, kuch nahi badla."; exit 1; }
cp "$F" "$F.bak"
T="${TMPDIR:-$HOME}/ask_block.txt"
cat > "$T" <<'BLOCK'
        " POOCHHNE KA NIYAM: Kaam saaf ho aur aasaani se palat sake to bina poochhe seedha karo. Koi zaroori detail missing ho (kaun, kab, kaunsa, kitna) aur guess na ho sake to sirf EK chhota sawaal poochho (10 shabd se kam), do-teen choices ke saath ('Ravi ya Rohit?'), phir jawab ka intezaar karo. Ek turn mein do sawaal kabhi nahi." +
        " Do ya zyada match mile ya naam galat suna ho sakta ho to khud mat chuno: choices bolkar poochho." +
        " Jo kaam palat nahi sakta (delete, hatana, install, post, share) usse pehle ek line mein bolo kya karne wale ho aur 'kar dun?' poochho; sirf saaf 'haan' ya 'kar do' ke baad karo. Chuppi, 'hmm' ya apna andaaza haan nahi hai. (Call/SMS/WhatsApp ke liye ye alag se mat poochho: unka tool khud poochta hai.)" +
        " User ne jawab de diya to wahi sawaal dobara mat poochho; 'rehne do' ya 'nahi' bole to kaam chhod do." +
        " Jo cheez tool se mil sakti hai (time, memory, screen) pehle khud dekho, sirf bacha hua poochho. Ek baat mein kai kaam hon to saaf wale kar do, sirf adhure ke baare mein poochho." +
BLOCK
sed -i '/Kaam hone ke baad ek chhota Hinglish jawab/{
e cat "'"$T"'"
}' "$F"
grep -q "POOCHHNE KA NIYAM" "$F" && echo "OK: poochhne wala dimag lag gaya (backup: $F.bak)"
echo "Ab: git add -A && git commit -m 'Ask-first brain' && git push"
