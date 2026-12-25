package com.jarvis.app

/**
 * "udisa ka song play karo", "उड़ीसा का सॉन्ग सुनाओ", "all song play karo": "YouTube" bole bina bhi gaana chalana.
 * Pure code (Android ke bina). "Sab gaane" = lamba jukebox video, jisme ek ke baad ek gaane chalte hain.
 */
object YtSongLogic {
    private fun words(s: String): Set<String> = s.split(" ").toSet()

    private val SONG = words("song songs gaana gaane gana gane geet bhajan सॉन्ग सोंग सांग सॉन्ग्स गाना गाने गीत भजन")
    val ALL = words("all sare saare saari sabhi sab ऑल सारे सारी सभी सब")
    private val ANY = words("koi कोई")
    private val PLAY = words("play प्ले chalao चलाओ chala चला bajao बजाओ baja बजा sunao सुनाओ suna सुना lagao लगाओ laga लगा")
    private val SEARCH = words("search सर्च serch dhundo ढूंढो")
    private val BLOCK = words(
        "spotify whatsapp gallery ringtone download likho लिखो type call band बंद pause roko रोको next agla अगला pichla पिछला " +
            "like subscribe delete bhejo भेजो record"
    )
    private val EXTRA = words(
        "bhi भी koi कोई achha accha अच्छा apne अपने pasand पसंद yaar यार yah ye यह वह wo mere मेरे kuch कुछ bas बस sirf " +
            "bolta bolti hun hu हूं हूँ ki कि main mai मैं sun suno सुनो de दे kardo"
    )

    private val STAND = words("khade khadi khada खड़े खड़ी खड़ा")
    private val PLACE = words("yahan yaha yahaan jahan jaha jahaan यहाँ यहां यहा जहाँ जहां")
    private val THAT = words("wala wali waala वाला वाली")
    private val VIDEO = words("video वीडियो")

    /** "jahan khadi ho wahi wala gaana play karo": naam se search nahi, Jarvi ke pair wala video dabana hai */
    fun isHere(tk: List<String>): Boolean {
        if (tk.isEmpty() || tk.size > 24 || tk.any { it in BLOCK }) return false
        // ड़ do tarah se likha aata hai, ek jaisa karo
        val w = tk.map { it.replace("\u095C", "\u0921\u093C") }
        if (w.none { it in PLAY }) return false
        if (w.none { it in SONG || it in VIDEO }) return false
        val stand = STAND.map { it.replace("\u095C", "\u0921\u093C") }
        return w.any { it in stand } || (w.any { it in PLACE } && w.any { it in THAT })
    }

    @Volatile private var lastTopic = ""

    fun parse(tk: List<String>): YtCmd? {
        if (tk.isEmpty() || tk.size > 24 || tk.any { it in BLOCK }) return null
        if (tk.none { it in SONG }) return null
        val play = tk.any { it in PLAY }
        if (!play && tk.none { it in SEARCH }) return null
        val all = tk.any { it in ALL }
        val topic = YouTubeLogic.cleanQuery(tk).split(" ")
            .filter { it.isNotBlank() && it !in SONG && it !in ALL && it !in EXTRA && it !in PLAY && it !in SEARCH }
        if (topic.size > 6) return null
        if (topic.isEmpty()) {
            if (all) {
                val base = lastTopic.ifBlank { "latest hindi" }
                return YtCmd(YtKind.SEARCH_PLAY, query = base + " songs jukebox nonstop")
            }
            if (play && tk.any { it in ANY }) return YtCmd(YtKind.SEARCH_PLAY, query = "latest hindi songs jukebox")
            return null
        }
        val name = topic.joinToString(" ")
        lastTopic = name
        val query = if (all) "$name songs jukebox nonstop" else "$name song"
        return YtCmd(if (play) YtKind.SEARCH_PLAY else YtKind.SEARCH, query = query)
    }
}
