#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: voice tez. (1) pehla bolne ka tukda chhota, (2) sunne mein chuppi ka wait kam.
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
FS=$D/FloatingService.kt
CA=$D/ChatActivity.kt
TC=$(grep -rl "object TtsChunker" app/src/main | head -1)
[ -f "$FS" ] && [ -f "$CA" ] && [ -n "$TC" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q "fun splitFast" "$TC" && { echo "Pehle se laga hua hai."; exit 0; }
grep -q "max ke andar sabse door ka vakya-ant" "$TC" || { echo "TtsChunker anchor nahi mila, kuch nahi badla."; exit 1; }
grep -q "EXTRA_MAX_RESULTS, 3)" "$FS" || { echo "Recognizer anchor nahi mila, kuch nahi badla."; exit 1; }
W="${TMPDIR:-$HOME}"
cp "$TC" "$W/TtsChunker.kt.bak"; cp "$FS" "$W/FloatingService.kt.bak"; cp "$CA" "$W/ChatActivity.kt.bak"

# (1) TtsChunker.splitFast: pehla tukda ~160 akshar, baaki purane tareeke se
cat > "$W/fast_block.txt" <<'BLOCK'
    /** Pehle tukde ki seema: chhota rakho taaki awaaz jaldi shuru ho */
    const val FIRST = 160

    /** Pehla tukda chhota (jaldi bolna shuru), baaki split() jaise CHUNK size ke */
    fun splitFast(text: String): List<String> {
        val t = text.trim()
        if (t.length <= FIRST) return split(t)
        var cut = lastBreak(t, FIRST)
        if (cut <= 0) cut = FIRST
        val head = t.substring(0, cut).trim()
        val tail = t.substring(cut).trim()
        return (listOf(head) + split(tail)).filter { it.isNotEmpty() }
    }

BLOCK
sed -i '/max ke andar sabse door ka vakya-ant/{
e cat "'"$W"'/fast_block.txt"
}' "$TC"
sed -i 's/TtsChunker\.split(/TtsChunker.splitFast(/g' "$FS" "$CA"

# (2) Recognizer: chuppi ke baad jaldi band
if ! grep -q "COMPLETE_SILENCE" "$FS"; then
cat > "$W/sil_block.txt" <<'BLOCK'
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 800L)
BLOCK
sed -i '/EXTRA_MAX_RESULTS, 3)/r '"$W"'/sil_block.txt' "$FS"
fi

echo "splitFast calls: $(grep -c 'splitFast(' "$FS") (FloatingService), $(grep -c 'splitFast(' "$CA") (ChatActivity)"
grep -q "fun splitFast" "$TC" && grep -q "COMPLETE_SILENCE" "$FS" && echo "OK: fast voice lag gaya (backups: $W)"
echo "Ab: git add -A && git commit -m 'Faster voice' && git push"
