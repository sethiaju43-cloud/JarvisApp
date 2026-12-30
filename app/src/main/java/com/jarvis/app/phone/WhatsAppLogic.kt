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

    /** Mic / voice message button ka label? Wo Send nahi hai, chahe uski resource-id "send" jaisi ho. */
    fun isVoiceLabel(label: String?): Boolean {
        if (label == null) return false
        val l = label.trim().lowercase()
        if (l.isEmpty()) return false
        return l.contains("voice") || l.contains("mic") || l.contains("record") ||
            l.contains("वॉइस") || l.contains("आवाज") || l.contains("रिकॉर्ड")
    }

    /** Ek hi naam ke kai contact hon to poochhne wala jawab */
    fun ambiguousMessage(names: List<String>): String {
        val list = names.take(4).joinToString(", ")
        return "Kai contact mile: " + list + ". Kisko bhejna hai? Poora naam batao 🙂"
    }

    private fun wordsOf(s: String): List<String> =
        s.lowercase().split(' ', '-', '.', ',', '?', '!', '।').filter { it.isNotBlank() }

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

    /** Naam sach mein milta hai? Bola hua har shabd naam ke andar likha ho (awaaz-jaisa kaafi nahi). */
    fun strictMatch(name: String, words: List<String>): Boolean {
        if (words.isEmpty()) return false
        val n = name.lowercase()
        return words.all { it.isNotBlank() && n.contains(it.lowercase()) }
    }

    /**
     * Search ke natije mein kaun sa naam seedha kholna hai.
     * Sirf tab jab naam sach mein milta ho. "setti" aur "SETHI" jaise awaaz-jaise naam par seedha nahi kholte,
     * un par null milta hai aur user se poochha jata hai.
     */
    fun pick(names: List<String>, spoken: String): String? {
        val words = wordsOf(spoken)
        val strict = names.filter { strictMatch(it, words) }
        if (strict.size == 1) return strict[0]
        if (strict.size > 1) {
            val exact = strict.filter { it.trim().equals(spoken.trim(), ignoreCase = true) }
            if (exact.size == 1) return exact[0]
        }
        return null
    }

    /** Poochhne wala jawab: ek naam mila par pakka nahi, ya kai naam mile */
    fun chooseMessage(names: List<String>, spoken: String): String {
        if (names.size == 1) {
            return "WhatsApp mein \"" + spoken + "\" naam seedha nahi mila, sirf \"" + names[0] + "\" mila. Yehi kholun? (haan / nahi)"
        }
        val list = names.take(4).mapIndexed { i, n -> (i + 1).toString() + ". " + n }.joinToString("\n")
        return "WhatsApp mein ye mile:\n" + list + "\nKaun sa kholun? \"pehla wala\" ya poora naam bolo 🙂"
    }

    private val YES = setOf(
        "haan", "han", "ha", "haa", "haanji", "yes", "yeah", "yehi", "yahi", "ji", "theek", "ok", "okay",
        "हाँ", "हां", "हा", "जी", "यही", "ठीक"
    )
    // Lambe jawab mein ("yahi to hai bhai yahi khol do") sirf pakke "haan" jaise shabd maane jate hain
    private val STRONG_YES = setOf("haan", "han", "haanji", "yes", "yeah", "yehi", "yahi", "हाँ", "हां", "यही")
    private val NO = setOf("nahi", "nahin", "nahii", "no", "na", "nope", "नहीं", "नही", "ना")
    private val STRONG_NO = setOf("nahi", "nahin", "nahii", "no", "nope", "नहीं", "नही")

    fun isNo(said: String): Boolean {
        val w = wordsOf(said)
        if (w.size <= 3 && w.any { NO.contains(it) }) return true
        return w.size <= 14 && w.any { STRONG_NO.contains(it) }
    }

    fun isYes(said: String): Boolean {
        if (isNo(said)) return false
        val w = wordsOf(said)
        if (w.size <= 3 && w.any { YES.contains(it) }) return true
        return w.size <= 14 && w.any { STRONG_YES.contains(it) }
    }

    /** Status/story wali row ("MITALI SETHI's status. 0 new updates"): ye chat nahi hai, naam ki jagah na gino */
    fun isStatusRow(label: String?): Boolean {
        if (label == null) return false
        val l = label.lowercase()
        if (l.contains("new update")) return true
        if (l.contains("'s status") || l.contains("\u2019s status")) return true
        return l.contains("स्टेटस")
    }

    /** Chat ke message box ka hint ("Message"); search box ka hint "Search" hota hai */
    fun isMessageBoxHint(hint: String?): Boolean {
        if (hint == null) return false
        val h = hint.lowercase()
        if (h.contains("search") || h.contains("सर्च") || h.contains("खोज")) return false
        return h.contains("message") || h.contains("मैसेज") || h.contains("संदेश")
    }

    /** Profile photo wali row ("MITALI SETHI picture"): ye alag insaan nahi, usi ki photo hai */
    fun isAvatarRow(label: String?): Boolean {
        if (label == null) return false
        val l = label.lowercase().trim()
        return l.endsWith(" picture") || l.endsWith(" photo") || l.contains(" picture,") || l.contains(" photo,") || l.contains("profile photo") || l.contains("profile picture")
    }

    /** "Rahul uses a default timer for disappearing messages" jaisi line: chat ka naam nahi, suchna hai */
    fun isNoticeRow(label: String?): Boolean {
        if (label == null) return false
        val l = label.lowercase()
        return l.contains("default timer") || l.contains("for disappearing")
    }

    private val ORDINALS = listOf(
        "pehla pehle pehli pahla pahle pahli first पहला पहले पहली",
        "doosra doosre doosri dusra dusre dusri second दूसरा दूसरे दूसरी",
        "teesra teesre teesri tisra tisre tisri third तीसरा तीसरे तीसरी",
        "chautha chauthe chauthi fourth चौथा चौथे चौथी"
    ).map { it.split(" ").toSet() }
    private val ONE_WORDS = setOf("wala", "wale", "wali", "waala", "vala", "one", "number", "वाला", "वाले", "वाली", "नंबर")

    /** "pehla wala" / "दूसरा वाला" = list ka kaun sa number. Na samjhe to null */
    fun chooseByNumber(pending: List<String>, said: String): String? {
        val w = wordsOf(said)
        for (i in w.indices) {
            val n = ORDINALS.indexOfFirst { w[i] in it }
            if (n < 0 || n >= minOf(pending.size, 4)) continue
            if (w.size <= 2 || (i + 1 < w.size && w[i + 1] in ONE_WORDS)) return pending[n]
        }
        return null
    }

    private val CANCEL_WORDS = setOf("cancel", "chhodo", "chod", "rehne", "रहने", "छोड़ो", "छोड़")

    /**
     * User poochhe gaye sawaal ko mana kar raha hai? Sirf chhota jawab jo "nahi" jaise shabd se shuru ho.
     * "काम नहीं हुआ" (shikayat) mana karna nahi hai.
     */
    fun isCancel(said: String): Boolean {
        val w = wordsOf(said)
        if (w.isEmpty() || w.size > 3) return false
        return STRONG_NO.contains(w[0]) || CANCEL_WORDS.contains(w[0])
    }

    private val OPEN_WORDS = setOf(
        "kholo", "khol", "khola", "khulao", "open", "opan", "chalo",
        "ओपन", "खोलो", "खोल", "खोलिए", "खोलें", "चलो"
    )

    /** "chat open karo" jaisa chhota hukm (naam ke bina) */
    fun isOpenWord(said: String): Boolean {
        val w = wordsOf(said)
        return w.isNotEmpty() && w.size <= 8 && w.any { OPEN_WORDS.contains(it) }
    }

    private val PROFILE_WORDS = setOf("profile", "profil", "dp", "प्रोफाइल", "प्रोफ़ाइल", "डीपी")

    fun isProfileWord(said: String): Boolean = wordsOf(said).any { PROFILE_WORDS.contains(it) }

    private val NAME_STOP = setOf(
        "उसका", "उसको", "उसकी", "उसके", "उसे", "इसका", "इसको", "uska", "usko", "uski", "uske", "usaka", "iska", "isko",
        "ओपन", "खोलो", "खोल", "करो", "कर", "दो", "निकालो", "निकाल", "दिखाओ", "दिखा", "और", "फिर", "ठीक", "है", "प्लीज", "का", "की", "के", "को",
        "open", "opan", "kholo", "khol", "karo", "kar", "do", "nikalo", "nikal", "dikhao", "dikha", "aur", "phir", "theek", "hai", "please", "ka", "ki", "ke", "ko"
    )

    /** "ओपन करो" jaise command ke shabd naam mein na rahein. Kuch bacha nahi to khali string. */
    fun cleanName(raw: String): String {
        return raw.trim().split(" ").filter { it.isNotBlank() && !NAME_STOP.contains(it.lowercase()) }.joinToString(" ")
    }
}
