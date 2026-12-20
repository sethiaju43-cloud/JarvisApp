package com.jarvis.app

/**
 * "mat / nahi / don't" wala command ulta na chale: "torch band mat karo" ko pehle torch band kar deti thi.
 * Ab agar vaakya mein mana karne ka shabd hai aur koi local raasta (FastPhone, call, youtube, rule) use kaam samajh leta,
 * to kuch chalaya nahi jaata: ek chhota jawab milta hai. Pure code (Android ke bina).
 */
object NegationGuard {
    const val REPLY = "Samajh gayi, ye kaam nahi kar rahi 🙂 Agar kuch karwana ho to seedha bolo, jaise 'torch band karo'."

    private val NEG = setOf(
        "mat", "nahi", "nahin", "nhi", "nai", "never", "dont", "don't", "donot",
        "मत", "नहीं", "नही", "नहि"
    )
    private val NEG_PHRASES = listOf("do not", "rehne do", "rahne do", "rehne de", "रहने दो", "रहने दे")

    // sawaal ("kyun nahi chal rahi") kaam ka hukm nahi hai: use pehle ki tarah aage jaane do
    private val QUESTION = setOf("kyun", "kyu", "kyon", "kaise", "kaisa", "why", "how", "क्यों", "क्यूं", "कैसे")

    fun hasNegation(text: String): Boolean {
        val low = text.lowercase().replace("do not disturb", "dnd")
        if (low.contains("?")) return false
        if (NEG_PHRASES.any { low.contains(it) }) return true
        val toks = low.split(Regex("[\\s,.!?।;:\"()]+")).filter { it.isNotEmpty() }
        if (toks.any { it in QUESTION }) return false
        return toks.any { it in NEG }
    }

    /** true = ye mana-karne wala kaam-vaakya hai, kuch mat chalao */
    fun blocks(raw: String): Boolean {
        val t = raw.substringBefore("\n\n[").trim()
        if (t.isBlank() || !hasNegation(t)) return false
        return FastPhoneLogic.parse(t) != null ||
            CallLogic.parse(t) != null ||
            YouTubeLogic.parse(t) != null ||
            OfflineCommands.parse(t) != null
    }
}
