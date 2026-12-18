#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: jawab ke baad shak wali galtiyan pakadna (ErrorLog mein likhna) + lamba URL khud chhota karna.
# "error batao" bolne par ye entries (tag: SUSPECT) dikhengi.
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
BR=$D/Brain.kt; SK=$D/SuspectCheck.kt
[ -f "$BR" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
[ -f "$SK" ] && { echo "Pehle se laga hua hai."; exit 0; }
[ -f "$D/ToolFirst.kt" ] || { echo "Pehle apply_tool_first.sh chalana zaroori hai (ToolFirst.kt nahi mila)."; exit 1; }
[ "$(grep -cF '    fun askSmart(context: Context, history: List<Pair<String, String>>): String {' "$BR" || true)" = 1 ] || { echo "askSmart anchor nahi mila, kuch nahi badla."; exit 1; }
W="${TMPDIR:-$HOME}"
cp "$BR" "$W/Brain.kt.bak2"

cat > "$SK" <<'KT'
package com.jarvis.app

/**
 * Jawab dene ke baad shak wali galtiyan pakadna. Ye sirf pakadta hai (record ke liye) aur lamba link chhota karta hai;
 * baaki jawab nahi badalta. Android ka koi code nahi, isliye JVM test mein chalta hai.
 */
object SuspectCheck {
    private val LONG_URL = Regex("https?://[^\\s)\\]>\"']{90,}")

    private val MONEY_REPLY = listOf("phonepe", "paytm", "google pay", "gpay", "bhim", "cred")
    private val MONEY_USER = listOf(
        "phonepe", "phone pe", "फोनपे", "फोन पे", "paytm", "पेटीएम", "पे टीएम", "gpay", "google pay",
        "गूगल पे", "जीपे", "bhim", "भीम", "cred", "क्रेड", "upi", "यूपीआई", "pay ", "पैसे", "पेमेंट", "payment"
    )

    /** null = sab theek lag raha hai, warna kya shak hai (ek line) */
    fun inspect(userIn: String, replyIn: String): String? {
        val u = userIn.lowercase()
        val r = replyIn.lowercase()
        if (r.isBlank()) return "KHALI_JAWAB: jawab khali aaya"
        val asksPaste = r.contains("paste kar") || r.contains("पेस्ट कर") || r.contains("kaun se link") || r.contains("किस लिंक")
        if (asksPaste && ToolFirst.wants(userIn)) return "TOOL_NA_CHALA: tool se hone wala sawaal chat se gaya (paste maanga)"
        if (r.contains("\n\nsources:") && ToolFirst.wants(userIn)) return "WEB_SEARCH_ROUTE: tool-first sawaal web-search se gaya"
        if (LONG_URL.containsMatchIn(replyIn)) return "LAMBA_URL: bahut lamba link jawab mein tha (chhota kiya)"
        for (m in MONEY_REPLY) {
            if (r.contains(m + " khol diya") && MONEY_USER.none { u.contains(it) }) {
                return "GALAT_APP: paise wala app khula par aapne uska naam nahi liya (" + m + ")"
            }
        }
        return null
    }

    /** %E0%A4... jaise bahut lambe link poore dikhane ki jagah sirf site ka naam */
    fun shortenLongUrls(text: String): String =
        LONG_URL.replace(text) { m ->
            val host = try { java.net.URI(m.value).host ?: "" } catch (e: Exception) { "" }
            val h = host.removePrefix("www.")
            if (h.isBlank()) m.value else h
        }
}
KT

cat > "$W/sc_wrapper.txt" <<'BLOCK'
    /** Jawab dene ke baad shak wali galti pakadta hai (ErrorLog mein tag SUSPECT) aur lamba link chhota karta hai */
    fun askSmart(context: Context, history: List<Pair<String, String>>): String {
        val reply = askSmartInner(context, history)
        return try {
            val userText = history.lastOrNull { it.first == "user" }?.second ?: ""
            val why = SuspectCheck.inspect(userText, reply)
            if (why != null) {
                ErrorLog.recordText(
                    context, "SUSPECT",
                    why + " | user: " + userText.take(120) + " | reply: " + reply.take(160).replace("\n", " ")
                )
            }
            SuspectCheck.shortenLongUrls(reply)
        } catch (e: Throwable) {
            reply
        }
    }

BLOCK
sed -i '/^    fun askSmart(context: Context, history: List<Pair<String, String>>): String {/{
e cat "'"$W"'/sc_wrapper.txt"
s/fun askSmart(/private fun askSmartInner(/
}' "$BR"

A=$(grep -c 'private fun askSmartInner(' "$BR"); B=$(grep -c 'val reply = askSmartInner' "$BR")
echo "askSmartInner: $A, wrapper: $B (dono 1 hone chahiye)"
[ "$A" = 1 ] && [ "$B" = 1 ] && [ -f "$SK" ] && echo "OK: shak-pakadne wala check lag gaya (backup: $W/Brain.kt.bak2)"
echo "Ab: git add -A && git commit -m 'Suspect check + long url fix' && git push"
