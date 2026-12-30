package com.jarvis.app

/** "mummy ko phone lagao" jaisa bolna: pehle ye AI tak jaata tha (dheere). Ab seedha "ACTION: CALL naam". */
object CallPhrase {
    private val RE = Regex("^(.+?)\\s+ko\\s+(?:phone|fone)\\s+(?:lagao|laga\\s+do|lagana|karo|kar\\s+do|kardo|milao|mila\\s+do)$")
    private val LEAD = Regex("^(?:mujhe|please|plz|jarvis|jarvi|zara|ek)\\s+")

    fun parse(t: String): String? {
        val m = RE.find(t.trim()) ?: return null
        var name = m.groupValues[1].trim()
        var prev: String
        do {
            prev = name
            name = LEAD.replace(name, "").trim()
        } while (name != prev)
        if (name.isBlank() || name.split(" ").size > 3) return null
        return "ACTION: CALL " + name
    }
}
