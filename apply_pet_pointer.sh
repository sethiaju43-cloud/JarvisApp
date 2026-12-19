#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: "yahan padho". Jarvi ke pair pointer ban jate hain: use drag karke kisi line par khada karo aur bolo
#   "yahan padho" / "jahan khade ho wahan padho" -> us line (hisse) ko padhkar sunayegi
#   "yahan se neeche padho"                      -> us line se aage ka hissa
# Sab phone par, AI ko kuch nahi jata. Bank/UPI/SMS/password apps ki screen kabhi nahi.
# Pehle apply_screen_and_pay.sh laga hona chahiye. Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
FS=$D/FloatingService.kt; AS=$D/JarvisAccessibilityService.kt; SP=$D/ScreenPartCommand.kt
[ -f "$FS" ] && [ -f "$AS" ] && [ -f "$SP" ] || { echo "Repo root (~/JarvisApp) mein chalao, aur pehle apply_screen_and_pay.sh lagao."; exit 1; }
grep -q 'HERE_DOWN' "$SP" && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2) in $1, kuch nahi badla."; exit 1; }; }
one "$FS" 'var instance: FloatingService? = null'
one "$AS" '/** Screen ke hisse (chat/row/card), upar se neeche. Private app ya kuch na mile to khaali list. */'
W="${TMPDIR:-$HOME}"
cp "$FS" "$W/FloatingService.kt.bak"; cp "$AS" "$W/JarvisAccessibilityService.kt.bak4"; cp "$SP" "$W/ScreenPartCommand.kt.bak"

cat > "$W/pp_feet.txt" <<'BLOCK'

        /** Jarvi ke pair screen par kahan hain (pixel): x = beech, y = pair ka tal. null = Jarvi dikh nahi rahi. */
        fun feetPoint(): Pair<Int, Int>? {
            val s = instance ?: return null
            val v = s.floatView ?: return null
            if (v.visibility != View.VISIBLE || !v.isShown) return null
            val box = v.findViewById<View>(R.id.petBox) ?: return null
            val loc = IntArray(2)
            box.getLocationOnScreen(loc)
            return Pair(loc[0] + box.width / 2, loc[1] + box.height)
        }

        /** "yahan padho" ke waqt Jarvi ko ek jagah rok do (random chalna band) */
        fun freezeWalk() {
            val s = instance ?: return
            s.handler.post { s.walkAnim?.cancel() }
        }
BLOCK

cat > "$W/pp_rows.txt" <<'BLOCK'
    /** Screen ka ek hissa, apni jagah (upar/neeche pixel) ke saath */
    class ScreenRow(val top: Int, val bottom: Int, val text: String)

    /** Screen ke hisse jagah ke saath, upar se neeche. Private app ya kuch na mile to khaali list. */
    fun screenRows(): List<ScreenRow> {
        try {
            if (isPrivateApp()) return emptyList()
            val root = activeRoot() ?: return emptyList()
            val list = findMainList(root)
            val out = ArrayList<ScreenRow>()
            if (list != null) {
                for (i in 0 until list.childCount) {
                    val c = list.getChild(i) ?: continue
                    if (!c.isVisibleToUser) continue
                    val sb = StringBuilder()
                    collectText(c, sb, 0)
                    val txt = blockText(sb.toString())
                    if (txt.length >= 2) {
                        val r = Rect()
                        c.getBoundsInScreen(r)
                        out.add(ScreenRow(r.top, r.bottom, txt))
                    }
                }
            }
            if (out.size < 2) {
                out.clear()
                gapRows(root, out)
            }
            out.sortBy { it.top }
            return out
        } catch (e: Exception) {
            return emptyList()
        }
    }

    private fun gapRows(root: AccessibilityNodeInfo, out: MutableList<ScreenRow>) {
        val lines = ArrayList<TextLine>()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40 || lines.size > 400) return
            if (!n.isVisibleToUser || n.isPassword) return
            val t = n.text?.toString()?.trim() ?: ""
            if (t.isNotEmpty()) {
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.height() > 0) lines.add(TextLine(r.top, r.bottom, t))
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        if (lines.isEmpty()) return
        lines.sortBy { it.top }
        val avg = lines.map { it.bottom - it.top }.average().toInt().coerceAtLeast(20)
        var curTop = lines[0].top
        var curBottom = lines[0].bottom
        val sb = StringBuilder(lines[0].text)
        for (i in 1 until lines.size) {
            val l = lines[i]
            if (l.top - curBottom > avg) {
                out.add(ScreenRow(curTop, curBottom, sb.toString()))
                sb.setLength(0)
                sb.append(l.text)
                curTop = l.top
                curBottom = l.bottom
            } else {
                sb.append(". ").append(l.text)
                if (l.bottom > curBottom) curBottom = l.bottom
            }
        }
        out.add(ScreenRow(curTop, curBottom, sb.toString()))
    }

BLOCK

cat > "$SP" <<'KT'
package com.jarvis.app

import android.content.Context

/**
 * Screen ko hisson mein todkar sirf wahi hissa bolna jo user ne manga. AI ko kuch nahi jata, sab phone par.
 *   "neeche wala padho", "upar wala padho", "teesra wala padho", "Ravi wala padho", "screen ke hisse batao"
 *   "yahan padho" / "jahan khade ho wahan padho" (Jarvi ke pair pointer), "yahan se neeche padho"
 * parse(), pick() aur indexAt() mein Android ka koi code nahi, isliye JVM test mein chalte hain.
 */
object ScreenPartCommand {
    enum class Kind { MENU, TOP, BOTTOM, MIDDLE, NTH, NAME, HERE, HERE_DOWN }

    class Request(val kind: Kind, val n: Int = 0, val name: String = "")

    private val SPLIT = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val READ_W = setOf(
        "padho", "padh", "padhna", "padhkar", "read", "sunao", "suna", "batao", "bolo",
        "पढ़ो", "पढो", "पढ़", "पढ़ना", "पढ़कर", "सुनाओ", "बताओ", "बोलो"
    )
    private val PART_W = setOf("wala", "wali", "waala", "वाला", "वाली", "hissa", "hisse", "हिस्सा", "हिस्से", "part", "section")
    private val TOP_W = setOf("upar", "uper", "ऊपर", "top", "pehla", "pehli", "पहला", "पहली", "first")
    private val BOTTOM_W = setOf("neeche", "niche", "nichhe", "नीचे", "aakhri", "akhri", "आखिरी", "आख़िरी", "last", "antim")
    private val MIDDLE_W = setOf("beech", "बीच", "middle", "center")
    private val NTH = mapOf(
        "doosra" to 2, "dusra" to 2, "doosri" to 2, "dusri" to 2, "दूसरा" to 2, "दूसरी" to 2,
        "teesra" to 3, "tisra" to 3, "teesri" to 3, "तीसरा" to 3, "तीसरी" to 3,
        "chautha" to 4, "chauthi" to 4, "चौथा" to 4, "चौथी" to 4,
        "paanchva" to 5, "panchva" to 5, "paanchvi" to 5, "पांचवा" to 5, "पाँचवा" to 5, "पांचवी" to 5,
        "chhatha" to 6, "छठा" to 6, "छठी" to 6
    )
    private val MENU_NOUN = setOf("hisse", "hissa", "हिस्से", "हिस्सा", "sections", "parts")
    private val MENU_ASK = setOf("batao", "dikhao", "ginao", "kitne", "list", "बताओ", "दिखाओ", "गिनाओ", "कितने")
    private val FILLER = setOf(
        "screen", "ka", "ki", "ke", "ko", "ye", "yeh", "is", "us", "usko", "isko", "mera", "meri", "mere",
        "zara", "please", "pls", "ek", "chat", "message", "msg", "batchit", "baat", "par", "pe",
        "पर", "का", "की", "के", "को", "ये", "यह", "स्क्रीन", "चैट", "मैसेज"
    )

    // "yahan padho": Jarvi ke pair jahan khade hain
    private val HERE_W = setOf(
        "yahan", "yaha", "yahaan", "jahan", "jaha", "jahaan", "wahan", "khade", "khadi",
        "यहाँ", "यहां", "यहा", "जहाँ", "जहां", "वहां", "वहाँ", "खड़े", "खड़ी"
    )
    private val HERE_READ = setOf(
        "padho", "padh", "padhna", "padhkar", "read", "sunao", "suna", "likha",
        "पढ़ो", "पढो", "पढ़", "पढ़ना", "पढ़कर", "सुनाओ", "लिखा"
    )
    private val DOWN_W = setOf("neeche", "niche", "nichhe", "नीचे", "aage", "आगे", "baaki", "बाकी")

    fun parse(textIn: String): Request? {
        val raw = textIn.lowercase().trim()
        if (raw.isEmpty() || raw.length > 60) return null
        val toks = raw.split(SPLIT).filter { it.isNotEmpty() }
        if (toks.isEmpty()) return null
        if (toks.any { it in MENU_NOUN } && toks.any { it in MENU_ASK }) return Request(Kind.MENU)
        if (toks.any { it in HERE_W } && toks.any { it in HERE_READ }) {
            return if (toks.any { it in DOWN_W }) Request(Kind.HERE_DOWN) else Request(Kind.HERE)
        }
        if (raw.contains("?")) return null
        if (!toks.any { it in READ_W } || !toks.any { it in PART_W }) return null
        if (toks.any { it in TOP_W }) return Request(Kind.TOP)
        if (toks.any { it in BOTTOM_W }) return Request(Kind.BOTTOM)
        if (toks.any { it in MIDDLE_W }) return Request(Kind.MIDDLE)
        for (t in toks) {
            val n = NTH[t]
            if (n != null) return Request(Kind.NTH, n)
        }
        for (t in toks) {
            if (t.length == 1 && t[0] in '1'..'9') return Request(Kind.NTH, t.toInt())
        }
        val name = toks.filter { it !in READ_W && it !in PART_W && it !in FILLER }.joinToString(" ")
        return if (name.length >= 2) Request(Kind.NAME, 0, name) else null
    }

    private fun short(s: String): String = if (s.length > 40) s.take(40) + "..." else s

    private fun say(label: String, i: Int, n: Int, text: String): String {
        val t = if (text.length > 900) text.take(900) + "..." else text
        return label + " (" + n + " mein se " + (i + 1) + "): " + t
    }

    /** Pointer (y) ke neeche kaun sa hissa: jo y ko cover kare, warna sabse paas wala (bahut door ho to -1) */
    fun indexAt(tops: List<Int>, bottoms: List<Int>, y: Int): Int {
        if (tops.isEmpty() || tops.size != bottoms.size) return -1
        for (i in tops.indices) {
            if (y >= tops[i] && y <= bottoms[i]) return i
        }
        var best = -1
        var bestD = Int.MAX_VALUE
        for (i in tops.indices) {
            val d = if (y < tops[i]) tops[i] - y else y - bottoms[i]
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        if (best < 0) return -1
        val h = bottoms[best] - tops[best]
        return if (bestD <= maxOf(h, 80)) best else -1
    }

    /** Hisson ki list se sahi hissa chuno. null = is naam ka hissa nahi mila (baaki kaam purane tareeke se chale) */
    fun pick(req: Request, blocks: List<String>): String? {
        val n = blocks.size
        if (n == 0) return null
        return when (req.kind) {
            Kind.MENU -> {
                val sb = StringBuilder("Screen par " + n + " hisse hain: ")
                for ((i, b) in blocks.withIndex()) {
                    if (i >= 8) break
                    sb.append(i + 1).append(") ").append(short(b)).append("; ")
                }
                sb.append("Kaunsa padhun? 'upar wala', 'neeche wala' ya 'teesra wala' bolo.")
                sb.toString()
            }
            Kind.TOP -> say("Upar wala", 0, n, blocks[0])
            Kind.BOTTOM -> say("Neeche wala", n - 1, n, blocks[n - 1])
            Kind.MIDDLE -> say("Beech wala", n / 2, n, blocks[n / 2])
            Kind.NTH -> if (req.n > n) "Sirf " + n + " hisse hain." else say("Hissa " + req.n, req.n - 1, n, blocks[req.n - 1])
            Kind.NAME -> {
                val q = req.name.lowercase()
                val idx = blocks.indexOfFirst { it.lowercase().contains(q) }
                if (idx < 0) null else say(req.name + " wala", idx, n, blocks[idx])
            }
            Kind.HERE, Kind.HERE_DOWN -> null
        }
    }

    private const val PRIVATE_MSG = "Ye private app hai (bank, UPI, message ya password), iski screen nahi padh sakti."

    /** Jarvi jahan khadi hai wahan ka hissa (ya wahan se neeche tak) */
    private fun readHere(svc: JarvisAccessibilityService, down: Boolean): String {
        if (svc.isPrivateApp()) return PRIVATE_MSG
        val pt = FloatingService.feetPoint() ?: return "Jarvi screen par dikh nahi rahi, isliye pata nahi kahan khadi hai."
        FloatingService.freezeWalk()
        val rows = svc.screenRows()
        if (rows.isEmpty()) return "Yahan padhne layak text nahi mila."
        val idx = indexAt(rows.map { it.top }, rows.map { it.bottom }, pt.second + 6)
        if (idx < 0) return "Yahan padhne layak text nahi mila."
        if (!down) return say("Yahan", idx, rows.size, rows[idx].text)
        val sb = StringBuilder()
        for (i in idx until rows.size) {
            if (sb.length > 900) break
            if (sb.isNotEmpty()) sb.append(". ")
            sb.append(rows[i].text)
        }
        return say("Yahan se neeche", idx, rows.size, sb.toString())
    }

    /** Command ho to screen ka hissa bolkar jawab, nahi to null */
    fun handle(ctx: Context, textIn: String): String? {
        val req = parse(textIn) ?: return null
        val svc = JarvisAccessibilityService.instance
            ?: return "Screen padhne ke liye Settings mein Jarvis ka Accessibility ON karna padega."
        if (svc.isPrivateApp()) return PRIVATE_MSG
        if (req.kind == Kind.HERE || req.kind == Kind.HERE_DOWN) return readHere(svc, req.kind == Kind.HERE_DOWN)
        val blocks = svc.screenBlocks()
        if (blocks.isEmpty()) return if (req.kind == Kind.NAME) null else "Screen par padhne layak koi hissa nahi mila."
        return pick(req, blocks)
    }
}
KT

sed -i '/var instance: FloatingService? = null/r '"$W"'/pp_feet.txt' "$FS"
sed -i '/\/\*\* Screen ke hisse (chat\/row\/card), upar se neeche. Private app ya kuch na mile to khaali list. \*\//{
e cat "'"$W"'/pp_rows.txt"
}' "$AS"

A=$(grep -c 'fun feetPoint' "$FS" || true); B=$(grep -c 'fun screenRows' "$AS" || true); C=$(grep -c 'HERE_DOWN' "$SP" || true)
if [ "$A" != 1 ] || [ "$B" != 1 ] || [ "$C" -lt 3 ]; then
  cat "$W/FloatingService.kt.bak" > "$FS"; cat "$W/JarvisAccessibilityService.kt.bak4" > "$AS"; cat "$W/ScreenPartCommand.kt.bak" > "$SP"
  echo "Verify fail ($A/$B/$C). Sab wapas purana kar diya."; exit 1
fi
echo "OK: 'yahan padho' (Jarvi ke pair pointer) lag gaya (backups: $W)"
echo "Ab: git add -A && git commit -m 'Pet pointer: read here' && git push"
