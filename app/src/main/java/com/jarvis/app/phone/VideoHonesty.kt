package com.jarvis.app

/** AI video dekh-sun nahi sakta. Video samjhane ke jawab par ye baat saaf likh do (pure code, test mein chalta hai). */
object VideoHonesty {
    const val NOTE = "⚠️ Maine video dekha-suna nahi hai. Ye naam ya likhi hui baat se andaaza hai.\n"
    private const val RECENT_MS = 10L * 60L * 1000L

    private val POINT = setOf("ye", "yeh", "yah", "is", "us", "uss", "iss", "यह", "ये", "इस", "उस")
    private val VIDEO = setOf("video", "वीडियो", "विडियो")
    private val WALA = setOf("wala", "wale", "wali", "वाला", "वाले", "वाली")
    private val EXPLAIN = listOf("samjha", "समझा", "summary", "saransh", "सारांश", "bare mein", "baare mein", "बारे में", "kya bata", "क्या बता", "kya hai", "क्या है")

    @Volatile private var playedAt = 0L

    /** Jarvi ka har seedha jawab yahan se guzarta hai: video chalaya ho to samay yaad rakho */
    fun noteReply(reply: String, now: Long) {
        if (reply.startsWith("▶️ Chal raha hai")) playedAt = now
    }

    const val CANT_SEE = "\nVideo ke andar kya hai, wo main dekh-sun nahi sakti. Naam se andaaza chahiye to bolo: \"yah wala video samjhao\"."

    /** "video play karo AUR samjhao": chalane ke jawab mein samjhane wali baat ka bhi jawab do */
    fun afterPlay(user: String, reply: String): String {
        val t = user.lowercase()
        return if (reply.startsWith("▶️") && EXPLAIN.any { t.contains(it) }) reply + CANT_SEE else reply
    }

    fun needsNote(user: String, now: Long): Boolean {
        val t = user.lowercase()
        if (t.length > 160 || EXPLAIN.none { t.contains(it) }) return false
        val w = t.split(' ', ',', '.', '?', '!', '।').filter { it.isNotBlank() }
        if (w.none { it in POINT }) return false
        if (w.any { it in VIDEO }) return true
        // "ye wala samjhao": sirf tab jab abhi-abhi video chalaya ho
        return w.any { it in WALA } && playedAt > 0L && now - playedAt < RECENT_MS
    }
}
