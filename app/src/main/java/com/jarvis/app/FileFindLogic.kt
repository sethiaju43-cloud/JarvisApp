package com.jarvis.app

/** "meri resume file kahan hai" samajhna (pure code). Sirf dhoondhna: delete/bhejne wali baat yahan nahi aati */
object FileFindLogic {
    private val FILE = setOf("file", "files", "फाइल", "फ़ाइल", "फाईल", "pdf", "पीडीएफ")
    private val ASK = setOf(
        "kahan", "kaha", "kahaan", "kidhar", "dhoondho", "dhoondo", "dhundo", "dhundho", "khojo", "find",
        "कहां", "कहाँ", "कहा", "किधर", "ढूंढो", "ढूँढो", "ढूंढ", "खोजो"
    )
    private val NOT = setOf("delete", "डिलीट", "hatao", "हटाओ", "mitao", "मिटाओ", "bhejo", "भेजो", "manager", "मैनेजर", "mat", "मत")
    private val FILLER = setOf(
        "jarvi", "जार्वी", "meri", "mera", "mere", "मेरी", "मेरा", "मेरे", "wali", "wala", "वाली", "वाला", "naam", "नाम",
        "ki", "ka", "की", "का", "ke", "के", "ko", "को", "hai", "है", "rakhi", "rakha", "रखी", "रखा", "padi", "पड़ी",
        "karo", "करो", "kar", "कर", "do", "दो", "de", "दे", "zara", "जरा", "batao", "बताओ", "phone", "फोन", "mein", "में"
    )
    private val ENGLISH = mapOf(
        "रिज्यूम" to "resume", "रिज्यूमे" to "resume", "रेज्यूमे" to "resume", "बायोडाटा" to "biodata",
        "आधार" to "aadha", "पैन" to "pan", "बिल" to "bill", "फॉर्म" to "form", "टिकट" to "ticket",
        "फोटो" to "photo", "रिपोर्ट" to "report", "पीडीएफ" to "pdf"
    )

    /** null = ye file dhoondhne ka hukm nahi; khali list = naam nahi bataya */
    fun query(text: String): List<String>? {
        val w = text.lowercase().split(' ', ',', '?', '!', '।').map { it.trim('.', '"', '\'') }.filter { it.isNotBlank() }
        if (w.size > 10 || w.any { it in NOT }) return null
        if (w.none { it in FILE } || w.none { it in ASK }) return null
        return w.filter { it !in ASK && it !in FILLER && (it !in FILE || it == "pdf" || it == "पीडीएफ") }.map { ENGLISH[it] ?: it }
    }

    fun matches(fileName: String, words: List<String>): Boolean {
        val n = fileName.lowercase()
        return words.isNotEmpty() && words.all { n.contains(it) }
    }
}
