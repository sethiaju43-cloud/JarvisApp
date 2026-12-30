package com.jarvis.app

/**
 * Phone turant khud kaam kare sirf tab, jab vaakya seedha command ho.
 * Baaki vaakya (jaise "home ka address batao") AI ke paas jaate hain.
 */
object DirectControl {

    private fun set(s: String) = s.split(" ").toSet()

    private val filler = set(
        "karo kar karna kardo do de jao jaao chalo chale please plz jaan jarvi jarvis yaar ab abhi zara thoda " +
            "arre oye na ji करो कर दो जाओ चलो पर पे में स्क्रीन थोड़ा ज़रा"
    )
    private val control = set(
        "back home recent recents scroll peeche piche neeche niche upar up down screen page app apps " +
            "par pe per mein me wapas raho lagatar baar bar dafa times ek teen char paanch dikhao kholo khol"
    )
    private val stopWords = set("ruko ruk stop bas")
    private val stopExtra = set("jao raho ek minute scroll scrolling bolna band रुको रुक बस")

    fun isStop(words: List<String>): Boolean =
        words.any { it in stopWords } && words.all { it in stopWords || it in filler || it in stopExtra }

    fun isControl(words: List<String>): Boolean {
        if (words.contains("click") || words.contains("tap")) {
            // "send par tap karo" haan; "tap water ke fayde" nahi
            val last = words.lastOrNull { it !in filler }
            return last == "click" || last == "tap"
        }
        return words.all { w -> w in control || w in filler || w.all { it.isDigit() } }
    }
}
