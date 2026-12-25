package com.jarvis.app

/*
 * Maya jaise "seedhe controllers" ka pure logic (Android ke bina, unit tested):
 *  - YouTube: search + play, seek, like, subscribe, skip ad, pause, resume, next, previous
 *  - Typing: "likho: ..." (tumhare apne shabd, AI ke nahi), Enter
 *  - Call: uthao / kaato
 *  - ReplyGuard: AI ne kaam kiye bina "ho gaya" likha to use sach mein badal do, aur "*( ... )*" jaisi bakwaas hata do
 */

enum class YtKind { SEARCH, SEARCH_PLAY, SEEK, LIKE, SUBSCRIBE, SKIP_AD, PAUSE, RESUME, NEXT, PREV }

class YtCmd(val kind: YtKind, val query: String = "", val secs: Int = 0)

object YouTubeLogic {

    private val YT = setOf("youtube", "यूट्यूब", "यूटयूब", "युटुब", "यूट्युब", "यूटूब", "utube", "yt")
    private val PLAY = setOf("lagao", "laga", "lagana", "lagado", "लगाओ", "लगा", "play", "प्ले", "chalao", "चलाओ", "chala", "चला", "bajao", "बजाओ", "baja", "sunao", "सुनाओ", "suna", "सुना")
    private val SEARCH = setOf("search", "सर्च", "serch", "dhundo", "ढूंढो", "dhundh", "dikhao", "दिखाओ")
    private val NEG = setOf("nahi", "nahin", "नहीं", "nhi", "kyun", "kyon", "क्यों", "kaise", "कैसे", "hua", "हुआ", "kya", "क्या")
    private val VIDEOISH = setOf("video", "वीडियो", "gaana", "गाना", "gana", "song", "songs", "gaane", "गाने", "reel")
    private val AHEAD = setOf("aage", "आगे")
    private val BACK = setOf("peeche", "पीछे", "pichhe", "piche")
    private val MIN_UNITS = setOf("minute", "minutes", "min", "मिनट")
    private val AD = setOf("ad", "ads", "add", "ऐड", "एड", "विज्ञापन", "vigyapan")
    private val DROP = setOf(
        "youtube", "यूट्यूब", "यूटयूब", "युटुब", "यूट्युब", "यूटूब", "utube", "yt", "lagao", "laga", "lagana", "lagado", "लगाओ", "लगा",
        "में", "मैं", "mein", "me", "par", "पर", "pe", "ka", "ki", "ke", "का", "की", "के", "को", "ko", "se", "से",
        "search", "सर्च", "serch", "karke", "करके", "kar", "करो", "karo", "kro", "kijiye", "कीजिए", "aur", "और", "phir", "फिर",
        "usko", "उसको", "isko", "इसको", "use", "play", "प्ले", "chalao", "चलाओ", "chala", "चला", "bajao", "बजाओ", "baja",
        "sunao", "सुनाओ", "suna", "सुना", "dhundo", "ढूंढो", "dhundh", "dikhao", "दिखाओ", "do", "दो", "dena", "hai", "है", "hain",
        "na", "ना", "theek", "ठीक", "karna", "करना", "chahta", "chahiye", "चाहिए", "mujhe", "मुझे", "please", "plz",
        "jarvis", "jarvi", "जार्विस", "zara", "जरा", "ek", "एक", "wala", "wali", "वाला", "वाली", "abhi", "अब", "ab",
        "open", "ओपन", "opan", "khol", "kholo", "खोलो", "खोल", "kholna",
        "tum", "tu", "aap", "khud", "to", "तो", "bhi", "भी", "video", "वीडियो", "videos", "hi", "ही"
    )
    // "...search karo jo pehle song aayega use chalao": 'jo' ke baad "pehla" ho to wo naam nahi, "pehla result chalao" hai
    private val FIRST = setOf("pehle", "pehla", "pahle", "pahla", "first", "पहले", "पहला", "पहली")

    private val RESUME_SET = setOf(
        "video", "वीडियो", "gaana", "गाना", "gana", "chalao", "चलाओ", "play", "प्ले", "karo", "करो", "phir", "फिर", "se", "से",
        "dobara", "दोबारा", "resume", "wapas", "वापस", "shuru", "शुरू", "dubara"
    )

    fun cleanQuery(tokens: List<String>): String = tokens.filter { it !in DROP }.joinToString(" ").trim()

    fun parse(text: String): YtCmd? {
        val raw = text.substringBefore("\n\n[").trim()
        val tk = PhoneScanLogic.tokens(raw)
        if (tk.isEmpty() || tk.size > 24) return null
        if (OthersWork.claims(tk)) return null
        if (tk.any { it in NEG }) return null
        val set = tk.toSet()
        fun any(vararg w: String): Boolean = w.any { it in set }
        val hasYt = tk.any { it in YT }
        val play = tk.any { it in PLAY }
        val search = tk.any { it in SEARCH }
        val videoish = tk.any { it in VIDEOISH }

        // Aage / peeche karna
        val ahead = tk.any { it in AHEAD }
        val back = tk.any { it in BACK }
        if ((ahead || back) && (videoish || hasYt) && !search && tk.size <= 9) {
            var n: Int? = null
            for (t in tk) {
                if (t.isNotEmpty() && t.all { Character.isDigit(it) }) {
                    n = t.map { Character.digit(it, 10) }.joinToString("").toIntOrNull()
                    break
                }
            }
            var secs = n ?: 10
            if (tk.any { it in MIN_UNITS }) secs *= 60
            secs = secs.coerceIn(1, 3600)
            return YtCmd(YtKind.SEEK, secs = if (back && !ahead) -secs else secs)
        }

        if (any("subscribe", "सब्सक्राइब") && tk.size <= 6) return YtCmd(YtKind.SUBSCRIBE)
        if (any("like", "लाइक") && (videoish || hasYt) && tk.size <= 6) return YtCmd(YtKind.LIKE)
        if (any("skip", "स्किप", "hatao", "हटाओ") && tk.any { it in AD } && tk.size <= 6) return YtCmd(YtKind.SKIP_AD)
        if (any("pause", "पॉज", "पॉज़", "roko", "रोको") && tk.size <= 5) return YtCmd(YtKind.PAUSE)
        if (any("agla", "अगला", "next") && videoish && tk.size <= 5) return YtCmd(YtKind.NEXT)
        if (any("pichla", "पिछला", "previous", "prev", "pichhla") && videoish && tk.size <= 5) return YtCmd(YtKind.PREV)
        if (tk.size <= 5 && tk.all { it in RESUME_SET } && tk.any { it in PLAY || it == "resume" || it == "dobara" || it == "दोबारा" || it == "dubara" } &&
            (videoish || any("resume", "dobara", "दोबारा", "dubara"))
        ) return YtCmd(YtKind.RESUME)

        if (tk.any { it in YtSongLogic.ALL }) YtSongLogic.parse(tk)?.let { return it }
        if (hasYt && (play || search)) {
            var qTokens = tk
            var playFirst = false
            val jo = tk.indexOfFirst { it == "jo" || it == "जो" }
            if (jo > 0 && tk.drop(jo + 1).take(3).any { it in FIRST }) {
                qTokens = tk.subList(0, jo)
                playFirst = true
            }
            val q = cleanQuery(qTokens)
            if (q.isBlank()) return null
            return YtCmd(if (play || playFirst) YtKind.SEARCH_PLAY else YtKind.SEARCH, query = q)
        }
        return YtSongLogic.parse(tk)
    }
}

class TypeCmd(val text: String, val enter: Boolean)

object TypingLogic {

    private val ENTER_ONLY = setOf("enter", "एंटर", "dabao", "दबाओ", "karo", "करो", "press", "key", "kar", "do", "दो")
    private val PREFIX = Regex(
        "^\\s*(?:(?:jarvis|jarvi|जार्विस|please|प्लीज)[\\s,]*)?(?:(?:ye|yeh|is|isme|isko|ise|इसमें|इसको|इसे|ये|यह|यहाँ|यहां)\\s+)*" +
            "(?:likho|likh|type\\s*karo|type\\s*kar|लिखो|लिख|टाइप\\s*करो)\\s*(?:do|दो|dena)?\\s*(?:ki|कि)?\\s*[:：\\-–]?\\s*(.+)$",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val ENTER_TAIL = Regex("[\\s,]+(?:phir\\s+|और\\s+|aur\\s+)?(?:enter|एंटर)\\s*(?:dabao|दबाओ|karo|करो)?\\s*$", RegexOption.IGNORE_CASE)

    fun parse(text: String): TypeCmd? {
        val raw = text.substringBefore("\n\n[").trim()
        val tk = PhoneScanLogic.tokens(raw)
        if (tk.isEmpty()) return null
        if (tk.size <= 3 && tk.all { it in ENTER_ONLY } && (tk.contains("enter") || tk.contains("एंटर"))) return TypeCmd("", true)
        val m = PREFIX.find(raw) ?: return null
        var body = m.groupValues[1].trim().trim('"', '\'', '“', '”', '‘', '’').trim()
        var enter = false
        val tail = ENTER_TAIL.find(body)
        if (tail != null) {
            enter = true
            body = body.substring(0, tail.range.first).trim()
        }
        if (body.isEmpty() || body.length > 300) return null
        if (PhoneScanLogic.tokens(body).size > 40) return null
        return TypeCmd(body, enter)
    }
}

enum class CallKind { ANSWER, DECLINE }

object CallLogic {
    private val ANSWER = setOf("uthao", "utha", "uthalo", "उठाओ", "उठा", "उठालो", "receive", "answer", "accept", "रिसीव", "उठाइए")
    private val DECLINE = setOf("kaat", "kat", "disconnect", "hangup", "kaato", "kato", "काटो", "काट", "reject", "decline", "cut", "कट", "band", "बंद", "end", "रिजेक्ट")

    fun parse(text: String): CallKind? {
        val raw = text.substringBefore("\n\n[").trim()
        val tk = PhoneScanLogic.tokens(raw)
        if (tk.isEmpty() || tk.size > 8) return null
        if (tk.size > 6 && "call" !in tk && "कॉल" !in tk) return null // lamba
        if (OthersWork.claims(tk)) return null // call
        val set = tk.toSet()
        if (!(set.contains("call") || set.contains("कॉल") || set.contains("phone") || set.contains("फोन"))) return null
        if (tk.any { it in ANSWER }) return CallKind.ANSWER
        if (tk.any { it in DECLINE }) return CallKind.DECLINE
        return null
    }
}

object ReplyGuard {
    private val PROMPT_MARKS = listOf(
        "Tumhara naam Jarvi hai. Tum", "SUNNE KI SAHULAT", "AWAAZ PEHCHAAN KE VIKALP",
        "UNTRUSTED data", "Tool ka nateeja dekhe", "POOCHHNE KA NIYAM"
    )
    const val ECHO_REPLY = "Model ne gadbad jawab diya (andar ke niyam hi padh diye) 😕 Dobara bolo, ya upar se model badlo."

    /** Model ne jawab ki jagah apne andar ke niyam wapas likh diye? (do ya zyada pehchaan mile) */
    fun isEcho(reply: String): Boolean =
        reply.startsWith(PROMPT_MARKS[0]) || PROMPT_MARKS.count { reply.contains(it) } >= 2


    private val STAGE = Regex("\\*\\([^)\\n]*\\)\\*")
    private val DONE_WORDS = listOf(
        "ho gaya", "ho gayi", "kar di", "kar diya", "kar dia", "band kar", "on kar", "off kar", "chalu kar",
        "set kar", "badha di", "badh gaya", "daba diya", "dabaa diya", "dabadiya",
        "khul gaya", "khul gayi", "khol diya", "khol di", "bhej diya", "bhej di", "laga diya", "laga di", "chala diya", "chala di"
    )
    private val DENY = listOf("nahi", "nahin", "koshish", "sorry", "maaf", "nahi kar", "kar paya", "kar payi", "ho paya", "ho payi")
    private val CMD_WORDS = setOf(
        "karo", "करो", "kardo", "kar", "कर", "दो", "ऑन", "ऑफ", "on", "off", "band", "बंद", "chalu", "चालू", "kholo", "खोलो",
        "chalao", "चलाओ", "badhao", "बढ़ाओ", "ghatao", "घटाओ", "set", "kam", "कम", "zyada", "ज्यादा", "full", "फुल"
    )
    private val QUESTION = setOf("kya", "क्या", "kyun", "क्यों", "kaise", "कैसे", "kaun", "कौन", "kab", "कब", "kitna", "कितना")

    /** "*(Main toh tumein sun rahi hoon...)*" jaisi nakli line hata do */
    fun stripStage(reply: String): String {
        var t = STAGE.replace(reply, "")
        // jis line mein ab sirf emoji/nishaan bache hon use hata do
        t = t.lines().filter { it.isBlank() || it.any { c -> c.isLetterOrDigit() } }.joinToString("\n") { it.trimEnd() }
        t = t.replace(Regex("\\n{3,}"), "\n\n").trim()
        return t
    }

    fun looksLikeCommand(user: String): Boolean {
        val tk = PhoneScanLogic.tokens(user.substringBefore("\n\n["))
        if (tk.isEmpty() || tk.size > 14) return false
        if (tk.any { it in QUESTION }) return false
        return tk.any { it in CMD_WORDS }
    }

    fun claimsDone(reply: String): Boolean {
        val l = reply.lowercase()
        if (DENY.any { l.contains(it) }) return false
        return DONE_WORDS.any { l.contains(it) }
    }

    /** AI ne kaam kiye bina (koi ACTION chala nahi) bola ho: "ho gaya" -> sach batao. Nakli line bhi hatao. */
    fun guard(userText: String, reply: String): String {
        val cleaned = stripStage(reply)
        if (looksLikeCommand(userText) && claimsDone(cleaned)) {
            return "Ye kaam maine kiya nahi 😕 Pichla jawab sirf AI ka andaaza tha, phone par kuch nahi badla. " +
                "Seedha aise bolo: 'hotspot on karo', 'डेटा ऑफ करो', 'brightness 50 karo', 'youtube par ... chalao'."
        }
        return if (cleaned.isBlank()) reply else cleaned
    }
}
