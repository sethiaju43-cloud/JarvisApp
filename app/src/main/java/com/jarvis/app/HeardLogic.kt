package com.jarvis.app

/** Mic galat shabd likhe to user sikhata hai: "yaad rakho City matlab Sethi" */
object HeardLogic {
    private val TEACH = Regex(
        "^\\s*(?:yaad rakh(?:o|na)|याद रख(?:ो|ना))[,:]?\\s+(?:ki |कि )?(.{2,30}?)\\s+(?:matlab|मतलब)\\s+(.{2,30}?)(?:\\s+(?:hai|है))?\\s*[.।]?\\s*$",
        RegexOption.IGNORE_CASE
    )

    /** (suna gaya, sahi) */
    fun teach(text: String): Pair<String, String>? {
        val m = TEACH.find(text) ?: return null
        val heard = m.groupValues[1].trim().lowercase()
        val right = m.groupValues[2].trim()
        return if (heard == right.lowercase()) null else heard to right
    }

    /** Sirf poore shabd badalte hain, shabd ke andar ka hissa nahi */
    fun apply(text: String, words: Map<String, String>): String {
        var out = text
        for ((heard, right) in words.entries.sortedByDescending { it.key.length }) {
            val whole = Regex("(?<![\\p{L}\\p{M}\\p{N}])" + Regex.escape(heard) + "(?![\\p{L}\\p{M}\\p{N}])", RegexOption.IGNORE_CASE)
            out = whole.replace(out) { right }
        }
        return out
    }
}
