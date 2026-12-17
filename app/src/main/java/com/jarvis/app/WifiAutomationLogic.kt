package com.jarvis.app

/** "Ghar ke Wi-Fi se judte hi ek kaam" ka bina-Android hissa (JVM test mein chalta hai). */
object WifiAutomationLogic {
    const val MIN_GAP_MS = 30 * 60 * 1000L

    /** WifiManager ka naam aksar "\"Ghar\"" ya "<unknown ssid>" aata hai; saaf naam ya khali */
    fun cleanSsid(raw: String?): String {
        val s = raw.orEmpty().trim().trim('"').trim()
        return if (s.isEmpty() || s == "<unknown ssid>" || s == "0x") "" else s
    }

    fun sameNetwork(current: String, wanted: String): Boolean {
        val w = wanted.trim()
        return current.isNotEmpty() && w.isNotEmpty() && current.equals(w, ignoreCase = true)
    }

    /** chalana hai ya nahi: switch ON, naam aur kaam bhare hon, wahi Wi-Fi ho, aur pichhli baar se 30 minute guzar gaye hon */
    fun shouldRun(on: Boolean, wanted: String, sentence: String, current: String, now: Long, last: Long, gapMs: Long = MIN_GAP_MS): Boolean =
        on && sentence.isNotBlank() && sameNetwork(current, wanted) && now - last >= gapMs
}
