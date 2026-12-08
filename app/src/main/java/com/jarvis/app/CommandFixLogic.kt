package com.jarvis.app

/*
 * CommandHandler ke purane "shabd ke tukde" wale rules ki jagah poore-shabd wale rules (unit tested).
 * normalized text (CommandHandler.normalize ke baad) aur uske words par kaam karta hai.
 */
object CommandFixLogic {

    private val DEICTIC = setOf(
        "ye", "yeh", "yah", "is", "iss", "isme", "iska", "iski", "iske", "isko", "yahan", "number", "call", "msg", "message",
        "screen", "यह", "ये", "इस", "इसमें", "इसका", "इसकी", "नंबर"
    )
    private val WHOSE = setOf("kiska", "kiski", "kiske")
    private val YES = setOf("haan", "han", "ha", "haa", "yes", "ji", "हाँ", "हां", "हा", "जी", "ok", "okay")
    private val MUSIC_HINTS = listOf(
        "गाना", "गाने", "गीत", "भजन", "वीडियो", "फिल्म", "song", "music", "gaana", "gana", "gaane", "bhajan", "video", "movie", "playlist"
    )

    /** "padh" se shuru shabd screen padhna hai ("padho", "padhkar"), par "padhai/padhao" (study/teach) nahi */
    fun isReadWord(w: String): Boolean {
        if (!w.startsWith("padh")) return false
        if (w.length > 4 && (w[4] == 'a' || w[4] == 'ा')) return false
        return true
    }

    /** Kya user screen padhne / dekhne ko keh raha hai? Poore shabd par, lambe sawaal par nahi */
    fun wantsScreen(t: String, words: List<String>): Boolean {
        if (words.isEmpty()) return false
        if (words.any { isReadWord(it) }) return true
        if (words.contains("screen")) return true
        if (words.size <= 8 && words.contains("likha")) return true
        if (words.size <= 8 && words.any { it in WHOSE } && words.any { it in DEICTIC }) return true
        if (words.any { it.startsWith("dikh") } && words.any { it == "kya" || it == "kaun" || it == "क्या" || it == "कौन" }) return true
        if (words.contains("number") && words.contains("call")) return true
        return false
    }

    /** "bhool jao" poora (do pas-pas ke shabd), chhota vaakya */
    fun isWipeCommand(words: List<String>): Boolean {
        if (words.size > 4) return false
        for (i in 0 until words.size - 1) if (words[i] == "bhool" && words[i + 1] == "jao") return true
        return false
    }

    fun isYes(words: List<String>): Boolean = words.size <= 3 && words.any { it in YES }

    /** Gaana/video chalane ki baat ho to "chalao/chalu/shuru" ko "kholo" mat banao */
    fun hasMusicHint(raw: String): Boolean {
        val l = raw.lowercase()
        return MUSIC_HINTS.any { l.contains(it) }
    }

    /** Control shabd poora shabd ho tab hi (home != homework) */
    fun hasWord(words: List<String>, w: String): Boolean = words.contains(w)

    /**
     * Contact ke best match mein ek se zyada alag naam barabar score par hon (aur exact match na ho) to
     * unke naam lautao (poochhne ke liye), warna null.
     */
    fun ambiguousNames(scored: List<Pair<String, Int>>): List<String>? {
        if (scored.isEmpty()) return null
        val best = scored.maxOf { it.second }
        if (best >= 4) return null
        val names = scored.filter { it.second == best }.map { it.first }.distinctBy { it.lowercase().replace(" ", "") }
        return if (names.size >= 2) names.take(4) else null
    }
}
