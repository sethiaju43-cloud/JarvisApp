package com.jarvis.app

/**
 * WhatsApp ke chhote niyam. Is file mein Android ka koi code nahi hai,
 * isliye JVM unit tests mein seedha test hota hai.
 */
object WhatsAppLogic {
    /** Normal WhatsApp aur WhatsApp Business */
    val PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    private val SEND_LABELS = setOf("send", "भेजें", "भेजे", "भेजना")

    fun isWhatsAppPackage(pkg: String?): Boolean {
        if (pkg == null) return false
        return PACKAGES.contains(pkg)
    }

    /** Send button ka label (English ya Hindi). "Voice message" jaisa label Send nahi hai. */
    fun isSendLabel(label: String?): Boolean {
        if (label == null) return false
        val l = label.trim().trimEnd('.', '!', '।').lowercase()
        return SEND_LABELS.contains(l)
    }

    /** Ek hi naam ke kai contact hon to poochhne wala jawab */
    fun ambiguousMessage(names: List<String>): String {
        val list = names.take(4).joinToString(", ")
        return "Kai contact mile: " + list + ". Kisko bhejna hai? Poora naam batao 🙂"
    }

    private fun wordsOf(s: String): List<String> =
        s.lowercase().split(' ', '-', '.', ',').filter { it.isNotBlank() }

    /**
     * Awaaz ka dhaancha: swar (a e i o u) aur h, y hata do, dohre akshar ek karo.
     * "shetty" aur "setti" dono "st" bante hain, isliye Hindi se banaya naam aur asli contact milte hain.
     */
    fun skeleton(w: String): String {
        val sb = StringBuilder()
        for (ch in w.lowercase()) {
            if (!ch.isLetter()) continue
            if ("aeiouhy".indexOf(ch) >= 0) continue
            if (sb.isNotEmpty() && sb[sb.length - 1] == ch) continue
            sb.append(ch)
        }
        return sb.toString()
    }

    /** Shabd w text mein hai? Seedha ya awaaz ke dhaanche se (kam se kam 2 akshar ka dhaancha) */
    fun wordIn(text: String, w: String): Boolean {
        val x = w.lowercase().trim()
        if (x.isEmpty()) return false
        val t = text.lowercase()
        if (t.contains(x)) return true
        val k = skeleton(x)
        if (k.length < 2) return false
        return wordsOf(t).any { skeleton(it) == k }
    }

    fun matchesAllWords(text: String, words: List<String>): Boolean {
        if (words.isEmpty()) return false
        return words.all { wordIn(text, it) }
    }

    /** User ke jawab (said) se pending naamon mein se ek chuno. Na mile ya ek se zyada baithe to null. */
    fun chooseFrom(pending: List<String>, said: String): String? {
        if (said.isBlank() || pending.isEmpty()) return null
        val sw = wordsOf(said)
        val full = pending.filter { n -> wordsOf(n).isNotEmpty() && wordsOf(n).all { wordIn(said, it) } }
        if (full.isNotEmpty()) {
            val most = full.maxOf { wordsOf(it).size }
            val top = full.filter { wordsOf(it).size == most }
            if (top.size == 1) return top[0]
        }
        val byWord = pending.filter { n -> sw.any { w -> w.length >= 3 && wordIn(n, w) } }
        return if (byWord.size == 1) byWord[0] else null
    }

    /** Search ke natije mein kaun sa naam seedha kholna hai. Ek hi hai ya jawab saaf hai to wo, warna null (poochhna padega) */
    fun pick(names: List<String>, spoken: String): String? {
        if (names.size == 1) return names[0]
        return chooseFrom(names, spoken)
    }

    /** Kai naam mile to poochhne wala jawab */
    fun chooseMessage(names: List<String>): String {
        return "WhatsApp mein " + names.take(4).joinToString(", ") + " mile. Kaun sa kholun? Poora naam bolo 🙂"
    }
}
