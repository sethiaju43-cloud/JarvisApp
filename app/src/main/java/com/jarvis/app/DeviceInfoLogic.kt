package com.jarvis.app

enum class InfoKind { STORAGE, RAM, MODEL }

/**
 * Phone ki jaankari ke sawaal (storage kitni bachi, ram kitni free, phone ka model, android version).
 * Pure code: Android ke bina. "storage clean karo" jaise kaam yahan nahi aate (wo sawaal nahi hain).
 */
object DeviceInfoLogic {
    private val ASK = setOf(
        "kitni", "kitna", "kitne", "bachi", "bacha", "bachhi", "free", "khali", "batao", "bata", "check", "kya",
        "kaun", "kaunsa", "kaunsi", "konsa", "konsi", "dikhao", "dikha", "hai", "how", "much", "what", "which", "usage",
        "कितनी", "कितना", "बची", "बचा", "बताओ"
    )
    private val CLEAN = setOf("clean", "clear", "saaf", "delete", "hatao", "hata", "cleaner", "boost", "speed")
    private val ACT = setOf("karo", "kar", "kardo", "krdo")

    fun parse(text: String): InfoKind? {
        val raw = text.substringBefore("\n\n[").trim()
        val tk = PhoneScanLogic.tokens(raw)
        if (tk.isEmpty() || tk.size > 10) return null
        if (tk.any { it in CLEAN }) return null
        if (tk.any { it in ACT } && tk.any { it == "free" || it == "khali" }) return null
        fun has(vararg w: String): Boolean = w.any { it in tk }
        val ask = tk.any { it in ASK }
        if (has("storage", "space", "jagah", "jagha", "स्टोरेज") && ask) return InfoKind.STORAGE
        if (has("ram", "रैम", "रेम", "रैम्", "रेम्") && ask) return InfoKind.RAM
        if (has("model") && has("phone", "mobile", "mera", "meri", "फोन")) return InfoKind.MODEL
        if (has("android") && has("version", "वर्जन")) return InfoKind.MODEL
        return null
    }
}
