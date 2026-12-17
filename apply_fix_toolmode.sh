#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: tool mode mein do takraav saaf karta hai (confirm ka takraav, purane ' | MORE' / ACTION: shabd).
# Repo root (~/JarvisApp) mein chalao.
set -e
F=app/src/main/java/com/jarvis/app/ToolAgent.kt
[ -f "$F" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q "TOOL MODE SAFAI" "$F" && { echo "Pehle se laga hua hai."; exit 0; }
grep -q 'Kaam hone ke baad ek chhota Hinglish jawab' "$F" || { echo "Anchor line nahi mili, kuch nahi badla."; exit 1; }
W="${TMPDIR:-$HOME}"
cp "$F" "$W/ToolAgent.kt.bak"
cat > "$W/safai.txt" <<'BLOCK'
        " TOOL MODE SAFAI: Baat-cheet ke niyamon mein jo 'call ya message se pehle poochho' likha hai, tool mode mein wo tool ke apne confirm se poora ho jata hai (naam ya number par shak ho to phir bhi poochho). Aur ' | MORE', 'ACTION:' ya 'DONE' jaise purane code-shabd tool mode mein kabhi mat likho: kaam tools se hota hai." +
BLOCK
sed -i '/Kaam hone ke baad ek chhota Hinglish jawab/{
e cat "'"$W"'/safai.txt"
}' "$F"
grep -q "TOOL MODE SAFAI" "$F" && echo "OK: tool mode safai lag gayi (backup: $W/ToolAgent.kt.bak)"
echo "Ab: git add -A && git commit -m 'Tool mode cleanup' && git push"
