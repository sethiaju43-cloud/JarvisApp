package com.jarvis.app

/**
 * Jhooth rokne wala. Aakhri tool ka natija fail (ya "pakka nahi") tha, phir bhi model "ho gaya / khol diya" bol raha hai
 * to user ko sach batao. Android ka koi code nahi, JVM test mein chalta hai.
 */
object TruthGuard {
    private val CLAIMS = listOf(
        "ho gaya", "ho gayi", "ho gya", "kar diya", "kar di", "kar dia", "khol diya", "khol di", "khul gaya", "khul gayi",
        "bhej diya", "bhej di", "laga diya", "laga di", "chala diya", "chala di", "daba diya", "dabaa diya", "ho chuka",
        "\u2705"
    )

    // Jawab khud hi dikkat maan raha hai: use mat badlo
    private val DENY = listOf(
        "nahi", "nahin", "koshish", "sorry", "maaf", "fail", "dikkat", "error", "problem", "adhura", "pakka nahi"
    )

    fun claimsDone(reply: String): Boolean {
        val l = reply.lowercase()
        return CLAIMS.any { l.contains(it) }
    }

    fun denies(reply: String): Boolean {
        val l = reply.lowercase()
        return DENY.any { l.contains(it) }
    }

    /**
     * lastFailed = aakhri (dikhne wale) tool ka natija fail ya "pakka nahi" tha. lastLine = us natije ki pehli line.
     * Model ne dikkat nahi maani aur "ho gaya" bola, to uska jawab badalkar sach likhte hain.
     */
    fun fix(reply: String, lastLine: String?, lastFailed: Boolean): String {
        if (!lastFailed || lastLine.isNullOrBlank()) return reply
        if (!claimsDone(reply) || denies(reply)) return reply
        return "Pakka nahi ho paya \uD83D\uDE15 Aakhri step ka natija: " + lastLine.trim().take(160)
    }
}
