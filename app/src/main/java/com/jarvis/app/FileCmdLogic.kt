package com.jarvis.app

/** File/folder kholne aur delete karne ke hukm (pure code) */
object FileCmdLogic {
    enum class Act { OPEN, DELETE, FOLDER, SEND }
    data class Cmd(val act: Act, val words: List<String>)

    private val FILE = setOf("file", "फाइल", "फ़ाइल", "फाईल", "pdf", "पीडीएफ")
    private val FOLDER = setOf("folder", "फोल्डर", "फ़ोल्डर")
    private val OPEN = setOf("open", "kholo", "khol", "kholdo", "खोलो", "खोल", "ओपन")
    private val DELETE = setOf("delete", "डिलीट", "hatao", "हटाओ", "mitao", "मिटाओ")
    private val STOP = setOf("mat", "मत", "nahi", "नहीं", "manager", "मैनेजर", "kaise", "कैसे", "kyun", "क्यों")
    private val FILLER = setOf(
        "jarvi", "जार्वी", "meri", "mera", "mere", "मेरी", "मेरा", "मेरे", "wali", "wala", "वाली", "वाला", "naam", "नाम",
        "ki", "ka", "की", "का", "ke", "के", "ko", "को", "karo", "करो", "kar", "कर", "do", "दो", "de", "दे", "zara", "जरा",
        "phone", "फोन", "mein", "में", "us", "is", "उस", "इस", "jo", "जो", "hai", "है"
    )
    private val SEND = setOf("bhejo", "bhej", "bhejdo", "send", "भेजो", "भेज", "सेंड")
    private val WHATSAPP = setOf("whatsapp", "व्हाट्सएप", "व्हाट्सऐप", "वॉट्सऐप", "वाट्सएप", "व्हाट्सअप")

    /**
     * "resume file whatsapp par bhejo". Hukm bhejne wale shabd par hi khatam ho aur "ki" na ho,
     * taaki "Ramesh ko whatsapp bhejo ki file mil gayi" message hi rahe.
     */
    private fun parseSend(all: List<String>): Cmd? {
        // aakhir ka "theek hai" hukm ka hissa nahi
        var w = all
        while (w.size > 2 && w[w.size - 2] in setOf("theek", "thik", "ठीक") && w.last() in setOf("hai", "है")) w = w.dropLast(2)
        if (w.none { it in WHATSAPP } || w.none { it in FILE }) return null
        if (w.any { it == "ki" || it == "कि" }) return null
        val last = if (w.last() in setOf("do", "de", "karo", "दो", "दे", "करो")) w.dropLast(1) else w
        if (last.lastOrNull() !in SEND) return null
        // "ramesh ko": aadmi ka naam file ka naam nahi (chat WhatsApp mein chunte hain)
        val person = w.indices.filter { i -> i + 1 < w.size && w[i + 1] in setOf("ko", "को") && w[i] !in FILE }
        val skip = SEND + WHATSAPP + FILLER + setOf("par", "pe", "पर", "पे")
        val rest = w.filterIndexed { i, it -> i !in person && it !in skip && (it !in FILE || it == "pdf" || it == "पीडीएफ") }
        return Cmd(Act.SEND, rest.map { FileFindLogic.ENGLISH[it] ?: it })
    }

    // bola hua naam -> asli folder
    val FOLDERS = mapOf(
        "download" to "Download", "downloads" to "Download", "डाउनलोड" to "Download", "डाउनलोड्स" to "Download",
        "camera" to "DCIM", "dcim" to "DCIM", "कैमरा" to "DCIM", "picture" to "Pictures", "pictures" to "Pictures",
        "document" to "Documents", "documents" to "Documents", "डॉक्यूमेंट" to "Documents",
        "music" to "Music", "म्यूजिक" to "Music", "movie" to "Movies", "movies" to "Movies", "trash" to "JarviTrash"
    )

    private fun words(text: String) = text.lowercase().split(' ', ',', '?', '!', '।')
        .map { it.trim('.', '"', '\'') }.filter { it.isNotBlank() }

    fun parse(text: String): Cmd? {
        val w = words(text)
        if (w.size > 10 || w.any { it in STOP }) return null
        parseSend(w)?.let { return it }
        val open = w.any { it in OPEN }
        val del = w.any { it in DELETE }
        if (open == del) return null
        val name = w.filter { it !in OPEN && it !in DELETE && it !in FILLER }
        val folderWord = w.any { it in FOLDER }
        val known = name.filter { it !in FOLDER }.singleOrNull()?.let { FOLDERS[it] }
        // "download folder kholo" ya sirf "downloads kholo"
        if (open && known != null && (folderWord || known == "Download")) return Cmd(Act.FOLDER, listOf(known))
        if (folderWord || w.none { it in FILE }) return null
        val rest = name.filter { it !in FILE || it == "pdf" || it == "पीडीएफ" }.map { FileFindLogic.ENGLISH[it] ?: it }
        return Cmd(if (del) Act.DELETE else Act.OPEN, rest)
    }

    /** "2" / "pehla wala" = list ka number (0 se). Na samjhe to null */
    fun pick(said: String, size: Int): Int? {
        val w = words(said)
        if (w.size <= 2) {
            val n = w.firstOrNull()?.toIntOrNull()
            if (n != null && n in 1..size) return n - 1
        }
        val names = (0 until size).map { it.toString() }
        return WhatsAppLogic.chooseByNumber(names, said)?.toInt()
    }

    fun yes(said: String): Boolean = words(said).size <= 4 && WhatsAppLogic.isYes(said)

    fun no(said: String): Boolean = words(said).let { w ->
        w.size <= 4 && w.any { it == "nahi" || it == "नहीं" || it == "cancel" || it == "no" || it == "रहने" || it == "rehne" }
    }
}
