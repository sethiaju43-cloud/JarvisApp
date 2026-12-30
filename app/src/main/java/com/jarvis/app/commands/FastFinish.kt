package com.jarvis.app

/**
 * Ek seedha, saaf kaam par dusra model call bachana: tool ka apna jawab hi final jawab.
 * Sirf chhote "karne wale" tools, sirf chhota ek-kadam wala command, aur sirf pehle round mein.
 * Android ka koi code nahi, isliye JVM test mein chalta hai.
 */
object FastFinish {
    private val TOOLS = setOf(
        "open_app", "set_alarm", "set_timer", "set_torch", "adjust_volume", "set_volume", "set_ringer_mode",
        "media_control", "copy_to_clipboard", "lock_device", "open_dialer", "take_screenshot",
        "go_home", "go_back", "open_recents"
    )

    /** In shabdon ka matlab hai ki agla kadam bhi hai: model ko dobara bulana padega */
    private val CHAIN = listOf(
        " aur ", " और ", " phir ", " फिर ", " then ", " and ", " uske baad ", " उसके बाद ",
        " ke baad ", " के बाद ", " bhi ", " भी ", " saath ", " साथ ", ",", "।", " fir "
    )

    fun ok(tool: String, commandIn: String, out: String): Boolean {
        if (tool !in TOOLS) return false
        val c = " " + commandIn.lowercase().trim() + " "
        if (c.trim().length > 60 || CHAIN.any { c.contains(it) }) return false
        val o = out.trim()
        if (o.isEmpty() || o.length > 200) return false
        // Purani ACTION:/OPEN: line Brain dobara chala deta, isliye use kabhi seedha final mat banao
        return !o.startsWith("ACTION:") && !o.startsWith("OPEN:")
    }
}
