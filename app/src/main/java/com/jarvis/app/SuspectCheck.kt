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
