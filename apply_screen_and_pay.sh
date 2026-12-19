#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: (1) PayGuard: paise/bank wale app tab hi khulein jab aapne saaf bola ho ("PhonePe kholo"), "phone par X on karo" se nahi.
#            (2) Screen ke hisse: "neeche wala padho", "upar wala padho", "teesra wala padho", "Ravi wala padho", "screen ke hisse batao".
#                Sab phone par, AI ko kuch nahi jata. Bank/UPI/SMS/password apps ki screen kabhi nahi.
# Pehle apply_persona_hook.sh laga hona chahiye. Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
AS=$D/JarvisAccessibilityService.kt; CH=$D/CommandHandler.kt
[ -f "$AS" ] && [ -f "$CH" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
[ -f "$D/ScreenPartCommand.kt" ] && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2) in $1, kuch nahi badla."; exit 1; }; }
one "$CH" 'PersonaSwitch.handle(context, raw)?.let { return it }'
one "$CH" 'private fun launchIntent(context: Context, i: Intent, okMsg: String): String {'
one "$AS" '/** Quick Settings ka tile aur uski halat: on = true/false, pata nahi = null */'
W="${TMPDIR:-$HOME}"
cp "$AS" "$W/JarvisAccessibilityService.kt.bak3"; cp "$CH" "$W/CommandHandler.kt.bak3"

cat > "$D/PayGuard.kt" <<'KT'
package com.jarvis.app

import android.content.Intent

/**
 * Paise/bank wale app tabhi khulein jab user ne saaf naam leke "kholo" bola ho.
 * "phone par hotspot on karo" jaisi baat se PhonePe kabhi nahi khulega.
 * Android ke Intent ke alawa baaki logic JVM test mein chal sakta hai.
 */
object PayGuard {
    /** CommandHandler.handle har baar yahan user ki baat likh deta hai */
    @Volatile
    var lastUserText: String = ""

    private val PREFIXES = listOf(
        "com.phonepe", "com.google.android.apps.nbu.paisa", "net.one97.paytm", "in.org.npci",
        "com.dreamplug", "com.mobikwik", "com.freecharge", "com.bharatpe", "com.google.android.apps.walletnfcrel"
    )
    private val NAMES = listOf(
        "phonepe", "phone pe", "phonepay", "फोनपे", "फोन पे", "paytm", "पेटीएम", "पे टीएम",
        "gpay", "google pay", "गूगल पे", "जीपे", "जी पे", "bhim", "भीम", "cred", "क्रेड",
        "upi", "यूपीआई", "bank", "बैंक", "mobikwik", "freecharge", "bharatpe", "sbi", "hdfc", "icici", "axis", "kotak"
    )
    private val OPEN_W = listOf("kholo", "khol", "open", "ओपन", "खोल")
    private val SETTING_W = setOf(
        "on", "off", "ऑन", "ऑफ", "चालू", "बंद", "band", "chalu", "hotspot", "हॉटस्पॉट", "wifi", "वाईफाई",
        "bluetooth", "ब्लूटूथ", "airplane", "aeroplane", "एयरप्लेन", "torch", "टॉर्च", "volume", "वॉल्यूम", "brightness"
    )
    private val SPLIT = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    fun isMoneyPackage(pkgIn: String?): Boolean {
        val pkg = (pkgIn ?: "").lowercase()
        if (pkg.isEmpty()) return false
        if (pkg.contains("bank") || pkg.contains("upi") || pkg.contains("wallet")) return true
        return PREFIXES.any { pkg.startsWith(it) }
    }

    /** User ne paise wala app saaf naam leke kholne ko kaha? ("phone par hotspot on karo" = nahi) */
    fun explicitRequest(textIn: String): Boolean {
        val t = textIn.lowercase()
        if (t.isBlank()) return false
        val toks = t.split(SPLIT).filter { it.isNotEmpty() }.toSet()
        if (toks.any { it in SETTING_W }) return false
        return NAMES.any { t.contains(it) } && OPEN_W.any { t.contains(it) }
    }

    /** Launch se pehle: paise wala app aur saaf kehna nahi to rok ka message, warna null */
    fun blockMessage(i: Intent): String? {
        val pkg = i.component?.packageName ?: i.`package`
        if (!isMoneyPackage(pkg)) return null
        if (explicitRequest(lastUserText)) return null
        return "Ye paise wala app hai, isliye bina saaf bole nahi kholungi. Kholna ho to bolo: 'PhonePe kholo' (app ka naam aur kholo)."
    }
}
KT

cat > "$D/ScreenPartCommand.kt" <<'KT'
package com.jarvis.app

import android.content.Context

/**
 * "neeche wala padho", "upar wala padho", "teesra wala padho", "Ravi wala padho", "screen ke hisse batao":
 * screen ko hisson mein todkar sirf wahi hissa bolna jo user ne manga. AI ko kuch nahi jata, sab phone par.
 * parse() aur pick() mein Android ka koi code nahi, isliye JVM test mein chalte hain.
 */
object ScreenPartCommand {
    enum class Kind { MENU, TOP, BOTTOM, MIDDLE, NTH, NAME }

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

    fun parse(textIn: String): Request? {
        val raw = textIn.lowercase().trim()
        if (raw.isEmpty() || raw.length > 60) return null
        val toks = raw.split(SPLIT).filter { it.isNotEmpty() }
        if (toks.isEmpty()) return null
        if (toks.any { it in MENU_NOUN } && toks.any { it in MENU_ASK }) return Request(Kind.MENU)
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
        }
    }

    /** Command ho to screen ka hissa bolkar jawab, nahi to null */
    fun handle(ctx: Context, textIn: String): String? {
        val req = parse(textIn) ?: return null
        val svc = JarvisAccessibilityService.instance
            ?: return "Screen padhne ke liye Settings mein Jarvis ka Accessibility ON karna padega."
        if (svc.isPrivateApp()) return "Ye private app hai (bank, UPI, message ya password), iski screen nahi padh sakti."
        val blocks = svc.screenBlocks()
        if (blocks.isEmpty()) return if (req.kind == Kind.NAME) null else "Screen par padhne layak koi hissa nahi mila."
        return pick(req, blocks)
    }
}
KT

cat > "$W/sp_blocks.txt" <<'BLOCK'
    /** Screen ke hisse (chat/row/card), upar se neeche. Private app ya kuch na mile to khaali list. */
    fun screenBlocks(): List<String> {
        try {
            if (isPrivateApp()) return emptyList()
            val root = activeRoot() ?: return emptyList()
            val list = findMainList(root)
            val out = ArrayList<Pair<Int, String>>()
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
                        out.add(Pair(r.top, txt))
                    }
                }
            }
            if (out.size < 2) {
                out.clear()
                gapBlocks(root, out)
            }
            out.sortBy { it.first }
            return out.map { it.second }
        } catch (e: Exception) {
            return emptyList()
        }
    }

    private fun blockText(raw: String): String =
        raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(". ")

    /** Sabse bada scroll hone wala dabba (jisme kam se kam 2 rows hon) */
    private fun findMainList(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var best: AccessibilityNodeInfo? = null
        var bestArea = 0L
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 30) return
            if (n.isScrollable && n.childCount >= 2 && n.isVisibleToUser) {
                val r = Rect()
                n.getBoundsInScreen(r)
                val area = r.width().toLong() * r.height().toLong()
                if (area > bestArea) {
                    best = n
                    bestArea = area
                }
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        return best
    }

    private class TextLine(val top: Int, val bottom: Int, val text: String)

    /** Scroll wala dabba na mile to: text ki lines ko khali jagah (gap) se hisson mein todo */
    private fun gapBlocks(root: AccessibilityNodeInfo, out: MutableList<Pair<Int, String>>) {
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
                out.add(Pair(curTop, sb.toString()))
                sb.setLength(0)
                sb.append(l.text)
                curTop = l.top
                curBottom = l.bottom
            } else {
                sb.append(". ").append(l.text)
                if (l.bottom > curBottom) curBottom = l.bottom
            }
        }
        out.add(Pair(curTop, sb.toString()))
    }

BLOCK
cat > "$W/sp_handle.txt" <<'BLOCK'
        PayGuard.lastUserText = raw
        ScreenPartCommand.handle(context, raw)?.let { return it }
BLOCK
cat > "$W/sp_launch.txt" <<'BLOCK'
        PayGuard.blockMessage(i)?.let { return it }
BLOCK

sed -i '/\/\*\* Quick Settings ka tile aur uski halat: on = true\/false, pata nahi = null \*\//{
e cat "'"$W"'/sp_blocks.txt"
}' "$AS"
sed -i '/PersonaSwitch.handle(context, raw)?.let { return it }/r '"$W"'/sp_handle.txt' "$CH"
sed -i '/private fun launchIntent(context: Context, i: Intent, okMsg: String): String {/r '"$W"'/sp_launch.txt' "$CH"

A=$(grep -c 'fun screenBlocks' "$AS" || true); B=$(grep -c 'ScreenPartCommand.handle' "$CH" || true); C=$(grep -c 'PayGuard.blockMessage' "$CH" || true); E=$(grep -c 'PayGuard.lastUserText = raw' "$CH" || true)
if [ "$A" != 1 ] || [ "$B" != 1 ] || [ "$C" != 1 ] || [ "$E" != 1 ]; then
  cat "$W/JarvisAccessibilityService.kt.bak3" > "$AS"; cat "$W/CommandHandler.kt.bak3" > "$CH"; rm -f "$D/PayGuard.kt" "$D/ScreenPartCommand.kt"
  echo "Verify fail ($A/$B/$C/$E). Sab wapas purana kar diya."; exit 1
fi
echo "OK: PayGuard aur screen-hisse lag gaye (backups: $W)"
echo "Ab: git add -A && git commit -m 'PayGuard + read screen by parts' && git push"
