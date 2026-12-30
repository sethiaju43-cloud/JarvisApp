package com.jarvis.app

/**
 * "Ye kaam kisi aur ka hai": message bhejna, ChatGPT/Gemini se poochhna, ya likhwana.
 * Aise vaakya ke andar "torch band" ya "volume kam" likha ho to bhi phone ke ustad haath nahi uthate.
 */
object OthersWork {
    private fun words(s: String): Set<String> = s.split(" ").toSet()

    private val MESSAGE = words("message messages msg sms whatsapp email mail मैसेज मेसेज व्हाट्सएप व्हाट्सऐप वॉट्सऐप ईमेल")
    private val SEND = words("bhejo bhej bhejdo karo kar likho likh bolo भेजो भेज करो कर लिखो लिख बोलो")
    private val KO = words("ko को")
    private val OTHER_AI = words("chatgpt gemini gpt जेमिनी जैमिनी")
    private val ASK = words("se से poocho pucho puchho पूछो")
    private val TYPE = words("type likho टाइप लिखो")

    fun claims(tk: List<String>): Boolean {
        if (tk.isEmpty()) return false
        if (tk.first() in TYPE) return true
        if (tk.any { it in OTHER_AI } && tk.any { it in ASK }) return true
        return tk.any { it in KO } && tk.any { it in MESSAGE } && tk.any { it in SEND }
    }
}
