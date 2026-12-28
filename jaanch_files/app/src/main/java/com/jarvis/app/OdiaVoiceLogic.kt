package com.jarvis.app

import java.text.Normalizer
import kotlin.math.*

/** Indic Tiny TTS (Odia) ka pure hisaab. Model: Sulabh Katiyar (CC-BY-4.0), data: AI4Bharat Rasa. */
object OdiaVoiceLogic {
    /** Akshar se number; har akshar ke aage-peeche 0 (blank). Anjaan akshar chhoot jate hain. */
    private val digits = listOf("ଶୂନ", "ଏକ", "ଦୁଇ", "ତିନି", "ଚାରି", "ପାଞ୍ଚ", "ଛଅ", "ସାତ", "ଆଠ", "ନଅ")

    /** Model ank nahi padhta, isliye ek-ek ank shabd mein */
    fun spellDigits(text: String): String = buildString {
        for (ch in text) {
            val d = when (ch) { in '0'..'9' -> ch - '0'; in '୦'..'୯' -> ch - '୦'; else -> -1 }
            if (d < 0) append(ch) else append(' ').append(digits[d]).append(' ')
        }
    }.replace(Regex(" {2,}"), " ").trim()

    fun ids(text: String, symbols: List<String>): LongArray {
        val map = symbols.withIndex().associate { it.value to it.index.toLong() }
        val known = Normalizer.normalize(spellDigits(text), Normalizer.Form.NFC).mapNotNull { map["c:$it"] }
        if (known.isEmpty()) return LongArray(0)
        val out = LongArray(known.size * 2 + 1)
        known.forEachIndexed { i, v -> out[i * 2 + 1] = v }
        return out
    }

    /** Odia akshar Roman se zyada hon tabhi nayi awaaz */
    fun isOdia(text: String): Boolean {
        val odia = text.count { it in '\u0B00'..'\u0B7F' }
        return odia > 0 && odia > text.count { it in 'a'..'z' || it in 'A'..'Z' }
    }

    /** Lambe jawab ko chhote vaakyon mein */
    fun sentences(text: String, max: Int = 160): List<String> =
        text.split(Regex("(?<=[।?!.\\n])")).map { it.trim() }.filter { it.isNotEmpty() }.flatMap { s ->
            val out = mutableListOf("")
            for (word in s.split(' ')) {
                if (out.last().isNotEmpty() && out.last().length + word.length >= max) out.add("")
                out[out.lastIndex] = (out.last() + " " + word).trim()
            }
            out
        }

    fun durations(logw: FloatArray, scale: Float): FloatArray =
        FloatArray(logw.size) { ceil(exp(logw[it])) * scale }

    /** Har frame kis token ka hai */
    fun frameTokens(w: FloatArray, frames: Int): IntArray {
        var i = 0
        var cum = w[0].toDouble()
        return IntArray(frames) { j ->
            while (j >= cum.toFloat() && i < w.size - 1) { i++; cum += w[i] }
            i
        }
    }

    /** Inverse FFT (size 2 ki power), jagah par */
    private fun ifft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) {
                re[i] = re[j].also { re[j] = re[i] }
                im[i] = im[j].also { im[j] = im[i] }
            }
        }
        var len = 2
        while (len <= n) {
            val a = 2 * PI / len
            for (k in 0 until len / 2) {
                val wr = cos(a * k)
                val wi = sin(a * k)
                var s = k
                while (s < n) {
                    val t = s + len / 2
                    val xr = re[t] * wr - im[t] * wi
                    val xi = re[t] * wi + im[t] * wr
                    re[t] = re[s] - xr; im[t] = im[s] - xi
                    re[s] += xr; im[s] += xi
                    s += len
                }
            }
            len *= 2
        }
        for (i in 0 until n) { re[i] /= n.toDouble(); im[i] /= n.toDouble() }
    }

    /** spectrum [bin][time] se awaaz (center padding, hann window) */
    fun istft(real: Array<FloatArray>, imag: Array<FloatArray>, nFft: Int, hop: Int): FloatArray {
        val frames = real[0].size
        val total = nFft + hop * (frames - 1)
        val y = DoubleArray(total)
        val env = DoubleArray(total)
        val win = DoubleArray(nFft) { 0.5 - 0.5 * cos(2 * PI * it / nFft) }
        val re = DoubleArray(nFft)
        val im = DoubleArray(nFft)
        val half = nFft / 2
        for (t in 0 until frames) {
            for (k in 0..half) {
                re[k] = real[k][t].toDouble()
                im[k] = if (k == 0 || k == half) 0.0 else imag[k][t].toDouble()
                if (k > 0 && k < half) { re[nFft - k] = re[k]; im[nFft - k] = -im[k] }
            }
            ifft(re, im)
            for (n in 0 until nFft) {
                y[t * hop + n] += re[n] * win[n]
                env[t * hop + n] += win[n] * win[n]
            }
        }
        return FloatArray(total - nFft) { (y[it + half] / max(env[it + half], 1e-11)).coerceIn(-1.0, 1.0).toFloat() }
    }
}
