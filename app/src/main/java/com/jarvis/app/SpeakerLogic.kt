package com.jarvis.app

import kotlin.math.sqrt

/**
 * "Sirf meri awaaz" ka hisaab. Android ka koi code nahi, isliye JVM unit test mein chalta hai.
 * Awaaz ko Vosk ka speaker model ek lambi sankhya-list (voice print) mein badalta hai. Do awaazon ka
 * fark "cosine distance" se napte hain: 0 = ek jaisi, jitna bada utni alag.
 */
object SpeakerLogic {
    /** Awaaz sikhane ke liye kitne vakya chahiye */
    const val NEEDED = 8

    /** Is se kam sample hon to awaaz "sikhayi hui" nahi maani jaati */
    const val MIN_PRINTS = 3

    /** Chalte-chalte sikhne par kul kitne sample rakhte hain (pehle NEEDED hamesha rehte hain) */
    const val MAX_PRINTS = 24

    /** Vosk ke itne se kam frame wali awaaz se voice print nahi banta */
    const val MIN_FRAMES = 20

    fun distance(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size) return 2.0
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        return if (na == 0.0 || nb == 0.0) 2.0 else 1.0 - dot / (sqrt(na) * sqrt(nb))
    }

    /** Kai voice print ka beech (har ek ko pehle barabar lambai par laate hain) */
    fun average(list: List<FloatArray>): FloatArray {
        val out = FloatArray(list[0].size)
        for (v in list) {
            var s = 0.0
            for (x in v) s += x * x
            val n = sqrt(s).toFloat().coerceAtLeast(1e-6f)
            for (i in v.indices) out[i] += v[i] / n / list.size
        }
        return out
    }

    /**
     * Naya voice print tumhari awaaz se kitna door hai (kam = zyada milta hai): "beech se doori" aur
     * "sabse paas ke 3 sample ki doori" mein se jo behtar ho. Sirf beech wala thoda sakht hota hai jab awaaz thaki ya door ho.
     */
    fun score(v: FloatArray, prints: List<FloatArray>): Double {
        if (prints.isEmpty()) return 9.0
        val dMean = distance(v, average(prints))
        val ds = prints.map { distance(v, it) }.sorted()
        val knn = if (ds.size >= 3) ds.take(3).average() else dMean
        return minOf(dMean, knn)
    }

    /** Apne hi samplon ke failav se tolerance: har sample ko baaki ke beech se napo, (avg + 3 x fark) x 1.2, 0.35 se 0.65 ke beech */
    fun suggestedThreshold(prints: List<FloatArray>): Double {
        if (prints.size < MIN_PRINTS) return 0.5
        val loo = prints.indices.map { i ->
            distance(prints[i], average(prints.filterIndexed { j, _ -> j != i }))
        }
        val avg = loo.average()
        val sd = sqrt(loo.map { (it - avg) * (it - avg) }.average())
        return ((avg + 3 * sd) * 1.2).coerceIn(0.35, 0.65)
    }

    /** Saaf pehchani hui awaaz se profile thoda sudharta hai: naya sample judta hai, sabse purane seekhe hue hat jaate hain */
    fun withLearned(list: List<FloatArray>, v: FloatArray, keep: Int = NEEDED, cap: Int = MAX_PRINTS): List<FloatArray> {
        if (list.isEmpty()) return list
        val out = list.toMutableList()
        out.add(v)
        while (out.size > cap) out.removeAt(keep.coerceAtMost(out.size - 1))
        return out
    }

    /** Prefs mein rakhne ke liye: sample ';' se, sankhyayein ',' se alag */
    fun encode(list: List<FloatArray>): String = list.joinToString(";") { v -> v.joinToString(",") }

    fun decode(s: String): List<FloatArray> {
        if (s.isBlank()) return emptyList()
        return s.split(";").mapNotNull { part ->
            val f = part.split(",").mapNotNull { it.toFloatOrNull() }
            if (f.isEmpty()) null else f.toFloatArray()
        }
    }

    /** 16-bit mono PCM ko WAV file ke bytes mein badlo (Groq ko bhejne ke liye) */
    fun wavBytes(pcm: ByteArray, rate: Int): ByteArray {
        val h = ByteArray(44)
        fun put(off: Int, s: String) {
            for (i in s.indices) h[off + i] = s[i].code.toByte()
        }
        fun le32(off: Int, v: Int) {
            h[off] = (v and 0xff).toByte()
            h[off + 1] = ((v shr 8) and 0xff).toByte()
            h[off + 2] = ((v shr 16) and 0xff).toByte()
            h[off + 3] = ((v shr 24) and 0xff).toByte()
        }
        fun le16(off: Int, v: Int) {
            h[off] = (v and 0xff).toByte()
            h[off + 1] = ((v shr 8) and 0xff).toByte()
        }
        put(0, "RIFF")
        le32(4, pcm.size + 36)
        put(8, "WAVE")
        put(12, "fmt ")
        le32(16, 16)
        le16(20, 1)
        le16(22, 1)
        le32(24, rate)
        le32(28, rate * 2)
        le16(32, 2)
        le16(34, 16)
        put(36, "data")
        le32(40, pcm.size)
        return h + pcm
    }
}
