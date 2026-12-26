package com.jarvis.app

/** Quiet mode ka bina-Android hissa (JVM test mein chalta hai): raat ka samay aur awaaz ka hisaab. */
object QuietLogic {
    const val DEFAULT_FROM = 22 * 60
    const val DEFAULT_TO = 7 * 60

    /** "22:30" -> 1350. Samajh na aaye to fallback */
    fun minutes(s: String, fallback: Int): Int {
        val p = s.trim().split(":")
        val h = p.getOrNull(0)?.toIntOrNull() ?: return fallback
        val m = p.getOrNull(1)?.toIntOrNull() ?: 0
        return h.coerceIn(0, 23) * 60 + m.coerceIn(0, 59)
    }

    fun fmt(min: Int): String {
        val t = ((min % 1440) + 1440) % 1440
        return String.format("%02d:%02d", t / 60, t % 60)
    }

    /** raat 22:00 se subah 07:00 jaise samay (aadhi raat paar karte hue) bhi theek chalte hain */
    fun inWindow(now: Int, from: Int, to: Int): Boolean =
        if (from <= to) now in from until to else (now >= from || now < to)

    /** 1.0 normal; Quiet mode ON aur raat ka samay ho to jitna % rakha (5% se kam nahi) */
    fun factor(on: Boolean, inWin: Boolean, volPercent: Int): Float =
        if (on && inWin) (volPercent / 100f).coerceIn(0.05f, 1f) else 1f

    private val QUIET = setOf("quiet", "क्वाइट", "क्वायट", "क्वाईट")
    private val MODE = setOf("mode", "मोड")
    private val ON = setOf("on", "chalu", "chaalu", "shuru", "lagao", "ऑन", "आन", "चालू", "शुरू", "लगाओ")
    private val OFF = setOf("off", "of", "band", "bandh", "hatao", "ऑफ", "बंद", "हटाओ")
    private val NOT = setOf("mat", "nahi", "nahin", "मत", "नहीं", "नही", "kya", "क्या")

    /** "quiet mode on karo" = true, "quiet mode band karo" = false, baaki sab null */
    fun command(text: String): Boolean? {
        val w = text.lowercase().split(' ', ',', '.', '?', '!', '।').filter { it.isNotBlank() }
        if (w.size > 7 || w.none { it in QUIET } || w.none { it in MODE } || w.any { it in NOT }) return null
        val on = w.any { it in ON }
        val off = w.any { it in OFF }
        return if (on == off) null else on
    }

    const val PROMPT_LINE =
        "Abhi raat ka shaant samay hai (Quiet mode): jawab bahut chhote (1-2 vakya), narm aur shaant lehje mein do, lambi baat mat karo. "
}
