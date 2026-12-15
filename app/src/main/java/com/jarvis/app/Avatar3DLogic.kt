package com.jarvis.app

/** 3D character ka bina-Android hissa (JVM test mein chalta hai): file ki jaanch aur jawab ke hisaab se bhaav. */
object Avatar3DLogic {

    const val MAX_MODEL_BYTES = 150L * 1024 * 1024
    const val MIN_MODEL_BYTES = 1000L

    /** VRM asal mein glTF binary hai: shuru ke 4 byte "glTF" hone chahiye */
    fun looksLikeGlb(head: ByteArray): Boolean =
        head.size >= 4 && head[0] == 'g'.code.toByte() && head[1] == 'l'.code.toByte() &&
            head[2] == 'T'.code.toByte() && head[3] == 'F'.code.toByte()

    fun sizeOk(bytes: Long): Boolean = bytes in MIN_MODEL_BYTES..MAX_MODEL_BYTES

    val emotions = listOf("neutral", "happy", "sad", "angry", "surprised", "relaxed")

    private val happy = listOf("haha", "hehe", "😄", "😊", "😂", "🎉", "badhai", "mubarak", "shukriya", "dhanyavaad", "khushi",
        "badhiya", "badiya", "mast", "kamaal", "zabardast", "great", "congrat", "awesome", "thank")
    private val sad = listOf("maaf", "sorry", "dukh", "afsos", "udaas", "😢", "😞", "nahi ho saka", "nahi mil", "nahi kar paya",
        "unfortunately", "galti")
    private val angry = listOf("gussa", "bakwas", "😡", "bardasht")
    private val surprised = listOf("arre", "arey", "wow", "😮", "😲", "sach mein", "sach me", "hairan", "kya baat")
    private val relaxed = listOf("aaram", "shaanti", "shanti", "relax", "koi baat nahi", "theek hai", "thik hai", "chinta mat")

    /** jawab ke shabdon se ek bhaav chuno; samajh na aaye to "neutral". Sirf upar ki list ke naam hi wapas aate hain. */
    fun emotionFor(text: String): String {
        val t = text.lowercase()
        val score = linkedMapOf(
            "happy" to happy.count { t.contains(it) },
            "sad" to sad.count { t.contains(it) },
            "angry" to angry.count { t.contains(it) },
            "surprised" to surprised.count { t.contains(it) },
            "relaxed" to relaxed.count { t.contains(it) },
        )
        val best = score.maxByOrNull { it.value } ?: return "neutral"
        return if (best.value > 0) best.key else "neutral"
    }

    private val greetings = listOf("namaste", "namaskar", "pranam", "hello", "hi ", "hey", "salaam", "salam", "good morning",
        "good evening", "good night", "ram ram", "sat sri akal")

    /** jawab "namaste/hello" jaise shabd se shuru ho to haath hilao */
    fun isGreeting(text: String): Boolean {
        val t = (text.trim().lowercase() + " ").take(30)
        return greetings.any { t.startsWith(it) }
    }
}
