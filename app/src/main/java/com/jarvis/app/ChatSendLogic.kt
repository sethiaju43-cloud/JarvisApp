package com.jarvis.app

/** "... chat kholo, usko hi likh kar send karo": kahan tak chat ki baat hai, aur message kya hai */
object ChatSendLogic {
    data class Parts(val head: String, val message: String)

    private val TAIL = Regex("(?:\\s+(?:ठीक है|theek hai|thik hai))+$", RegexOption.IGNORE_CASE)
    private val SEND = Regex(
        "^(.+?)\\s*(?:लिख ?कर|लिख ?के|likh ?kar|likh ?ke) (?:सेंड|send|भेज|bhej)(?: ?(?:करो|कर दो|कर दे|दो|karo|kar do|do))?$",
        RegexOption.IGNORE_CASE
    )
    private val SPLIT = Regex(
        "(?:^|\\s)(?:उसको|उसे|usko|(?:चैट|chat) (?:ओपन करो|खोलो|kholo|open karo))(?=\\s)",
        RegexOption.IGNORE_CASE
    )

    fun parse(said: String): Parts? {
        val clean = said.trim().trimEnd('.', '?', '!', '।').replace(TAIL, "")
        val before = SEND.find(clean)?.groupValues?.get(1)?.trim() ?: return null
        val cut = SPLIT.findAll(before).lastOrNull()
        if (cut == null) return Parts("", before)
        // head mein "chat kholo" wale shabd rehne do, "usko" nahi
        val word = cut.value.trim().lowercase()
        val end = if (word == "उसको" || word == "उसे" || word == "usko") cut.range.first else cut.range.last + 1
        var message = before.substring(cut.range.last + 1).trim()
        for (w in listOf("उसको ", "उसे ", "usko ")) message = message.removePrefix(w)
        if (message.isBlank()) return null
        return Parts(before.substring(0, end).trim(), message.trim())
    }
}
