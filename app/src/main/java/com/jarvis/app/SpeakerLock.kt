package com.jarvis.app

import android.content.Context
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.SpeakerModel
import java.io.File

/**
 * "Sirf meri awaaz": ek chhota offline speaker model (Vosk, ~14 MB) har vakya se voice print banata hai.
 * Tum kuch vakya bolkar apni awaaz sikhate ho; baad mein mic ka jawab tabhi aata hai jab bolne wali awaaz tumhari awaaz ke paas ho.
 * Sab phone par chalta hai, kuch bahar nahi jaata. Yeh TV/doosre logon ko chhaanne ki suvidha hai, security nahi.
 */
object SpeakerLock {
    private const val RATE = 16000f

    @Volatile
    private var spkModel: SpeakerModel? = null

    class Verdict(val ok: Boolean, val score: Double?, val msg: String)

    fun installed(ctx: Context): Boolean = VoskModels.isInstalled(ctx, VoskModels.spk)

    /** Recogniser banane ke liye koi ek bhasha model chahiye (Hindi pehle, warna English) */
    fun baseDir(ctx: Context): File? = when {
        VoskModels.isInstalled(ctx, VoskModels.hi) -> VoskModels.dir(ctx, VoskModels.hi)
        VoskModels.isInstalled(ctx, VoskModels.en) -> VoskModels.dir(ctx, VoskModels.en)
        else -> null
    }

    @Synchronized
    fun model(ctx: Context): SpeakerModel? {
        if (!installed(ctx)) return null
        val m = spkModel
        if (m != null) return m
        return try {
            SpeakerModel(VoskModels.dir(ctx, VoskModels.spk).absolutePath).also { spkModel = it }
        } catch (e: Throwable) {
            null
        }
    }

    fun prints(ctx: Context): List<FloatArray> = SpeakerLogic.decode(Prefs.str(ctx, "spk_prints", ""))

    fun count(ctx: Context): Int = prints(ctx).size

    fun enrolled(ctx: Context): Boolean = count(ctx) >= SpeakerLogic.MIN_PRINTS

    fun switchedOn(ctx: Context): Boolean = Prefs.bool(ctx, "speaker_lock", false)

    /** Is doori tak awaaz "meri" maani jaati hai (0.35 sakht ... 0.65 dheela) */
    fun threshold(ctx: Context): Double = Prefs.int(ctx, "speaker_strict", 50) / 100.0

    /** Sab kuch tayyar hai (model, sikhayi hui awaaz, bhasha model)? */
    fun ready(ctx: Context): Boolean = installed(ctx) && enrolled(ctx) && baseDir(ctx) != null

    /** Lock sach mein kaam kar raha hai: switch ON aur sab tayyar */
    fun active(ctx: Context): Boolean = switchedOn(ctx) && ready(ctx)

    fun notReadyMsg(ctx: Context): String = when {
        baseDir(ctx) == null -> "Pehle offline Hindi + English mic download karo (Voice section mein)"
        !installed(ctx) -> "Pehle awaaz-pehchaan model download karo"
        else -> "Pehle 'Meri awaaz sikhao' karo"
    }

    fun statusText(ctx: Context): String {
        val model = if (installed(ctx)) "\u2705" else "\u274c"
        val base = if (baseDir(ctx) != null) "\u2705" else "\u274c"
        val n = count(ctx)
        val on = if (active(ctx)) "ON \uD83D\uDD12" else "band"
        return "Awaaz model $model  |  offline mic $base  |  sikhayi hui awaaz: $n  |  lock: $on"
    }

    fun saveEnrolled(ctx: Context, list: List<FloatArray>, threshold: Double) {
        Prefs.setStr(ctx, "spk_prints", SpeakerLogic.encode(list))
        Prefs.setInt(ctx, "speaker_strict", (threshold * 100).toInt())
        Prefs.setBool(ctx, "speaker_lock", true)
    }

    fun clear(ctx: Context) {
        Prefs.setStr(ctx, "spk_prints", "")
        Prefs.setBool(ctx, "speaker_lock", false)
    }

    /** withSpeaker = true ho to result mein voice print ("spk") bhi aata hai */
    fun newRecognizer(ctx: Context, m: Model, withSpeaker: Boolean): Recognizer {
        val s = if (withSpeaker) model(ctx) else null
        return if (s != null) Recognizer(m, RATE, s) else Recognizer(m, RATE)
    }

    /** Recogniser ke final result se voice print; null = awaaz bahut chhoti ya speaker model nahi */
    fun vectorOf(json: String): FloatArray? {
        return try {
            val j = JSONObject(json)
            val arr = j.optJSONArray("spk")
            if (arr == null || j.optInt("spk_frames", 0) < SpeakerLogic.MIN_FRAMES) {
                null
            } else {
                FloatArray(arr.length()) { arr.getDouble(it).toFloat() }
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Poori record ki hui awaaz (16 kHz mono PCM) ka voice print. Thoda waqt lagta hai (model load). */
    fun vectorOfPcm(ctx: Context, pcm: ByteArray): FloatArray? {
        val dir = baseDir(ctx) ?: return null
        var m: Model? = null
        var rec: Recognizer? = null
        return try {
            m = Model(dir.absolutePath)
            rec = newRecognizer(ctx, m, true)
            var i = 0
            while (i < pcm.size) {
                val n = minOf(3200, pcm.size - i)
                rec.acceptWaveForm(pcm.copyOfRange(i, i + n), n)
                i += n
            }
            vectorOf(rec.finalResult)
        } catch (e: Throwable) {
            null
        } finally {
            try {
                rec?.close()
            } catch (e: Throwable) {
            }
            try {
                m?.close()
            } catch (e: Throwable) {
            }
        }
    }

    /** Awaaz tumhari hai ya nahi. Saaf pehchani hui awaaz se profile thoda sudharta bhi hai. */
    fun check(ctx: Context, vec: FloatArray?): Verdict {
        if (vec == null) {
            return Verdict(false, null, "Awaaz thodi chhoti ya dheemi thi, thoda lamba aur saaf bolo \uD83D\uDD12")
        }
        val list = prints(ctx)
        val sc = SpeakerLogic.score(vec, list)
        val thr = threshold(ctx)
        if (sc > thr) return Verdict(false, sc, "Ye awaaz tumhari nahi lagi, isliye nahi suna \uD83D\uDD12")
        if (sc <= thr * 0.7) {
            try {
                Prefs.setStr(ctx, "spk_prints", SpeakerLogic.encode(SpeakerLogic.withLearned(list, vec)))
            } catch (e: Exception) {
            }
        }
        return Verdict(true, sc, "")
    }
}
