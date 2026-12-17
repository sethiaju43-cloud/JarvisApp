package com.jarvis.app

/**
 * Lambe jawab (kahani) ko bolne ke liye chhote tukdon mein todta hai. Pehle jawab 3500 akshar par kaat diya jata tha,
 * isliye lambi kahani beech mein ruk jati thi. Ab poora text vakya-vakya karke queue mein jata hai.
 * Android ka koi code nahi, isliye JVM test mein chalta hai.
 */
object TtsChunker {
    /** Itne se lamba text bolne ke liye nahi bheja jata (lagbhag 15-20 minute ki awaaz) */
    const val MAX_TOTAL = 12000

    /** Ek tukde mein zyada se zyada itne akshar (engine ki seema 4000 hai, chhota tukda jaldi shuru hota hai) */
    const val CHUNK = 900

    private val MID = Regex("_c\\d+$")

    /** Beech ke tukde ki id ("jarvis_c0", "jarvis_c1"...). Aakhri tukde ki id seedhi "jarvis"/"jarvi" rehti hai. */
    fun isMid(id: String?): Boolean = id != null && MID.containsMatchIn(id)

    fun split(text: String, max: Int = CHUNK): List<String> {
        val t = text.trim()
        if (t.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        var rest = t
        while (rest.length > max) {
            var cut = lastBreak(rest, max)
            if (cut <= 0) cut = max
            out.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) out.add(rest)
        return out.filter { it.isNotEmpty() }
    }

    /** Pehle tukde ki seema: chhota rakho taaki awaaz jaldi shuru ho */
    const val FIRST = 160

    /** Pehla tukda chhota (jaldi bolna shuru), baaki split() jaise CHUNK size ke */
    fun splitFast(text: String): List<String> {
        val t = text.trim()
        if (t.length <= FIRST) return split(t)
        var cut = lastBreak(t, FIRST)
        if (cut <= 0) cut = FIRST
        val head = t.substring(0, cut).trim()
        val tail = t.substring(cut).trim()
        return (listOf(head) + split(tail)).filter { it.isNotEmpty() }
    }

    /** max ke andar sabse door ka vakya-ant, warna , ; : , warna space. 0 = kuch nahi mila */
    private fun lastBreak(s: String, max: Int): Int {
        val minPos = max / 3
        for (p in max - 1 downTo minPos) {
            if (".!?\u0964\n".indexOf(s[p]) >= 0) return p + 1
        }
        for (p in max - 1 downTo minPos) {
            if (",;:".indexOf(s[p]) >= 0) return p + 1
        }
        val sp = s.lastIndexOf(' ', max - 1)
        return if (sp >= minPos) sp + 1 else 0
    }
}
