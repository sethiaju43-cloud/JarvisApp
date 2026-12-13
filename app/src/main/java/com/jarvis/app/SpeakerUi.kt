package com.jarvis.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer

/** Mic se vakya sunta hai aur har vakya ka text + voice print deta hai. Callbacks background thread par aate hain. */
class SpeakerRecorder(
    private val ctx: Context,
    private val onPartial: (String) -> Unit,
    private val onUtterance: (String, FloatArray?) -> Unit,
    private val onError: (String) -> Unit
) {
    @Volatile
    var running = false
        private set

    fun start() {
        if (running) return
        running = true
        Thread { work() }.start()
    }

    fun stop() {
        running = false
    }

    @SuppressLint("MissingPermission")
    private fun work() {
        var m: Model? = null
        var rec: Recognizer? = null
        var ar: AudioRecord? = null
        try {
            val dir = SpeakerLock.baseDir(ctx)
            val spk = SpeakerLock.model(ctx)
            if (dir == null || spk == null) {
                onError("Pehle offline mic (Hindi/English) aur awaaz-pehchaan model download karo")
                return
            }
            val model = Model(dir.absolutePath)
            m = model
            val r = Recognizer(model, 16000f, spk)
            rec = r
            val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rcd = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, 16384)
            )
            ar = rcd
            if (rcd.state != AudioRecord.STATE_INITIALIZED) {
                onError("Mic abhi busy hai, thodi der baad try karo")
                return
            }
            rcd.startRecording()
            val buf = ShortArray(1600)
            while (running) {
                val n = rcd.read(buf, 0, buf.size)
                if (n < 0) {
                    onError("Mic mein dikkat aayi")
                    break
                }
                if (n == 0) continue
                if (r.acceptWaveForm(buf, n)) {
                    val json = r.result
                    val text = try {
                        JSONObject(json).optString("text", "").trim()
                    } catch (e: Exception) {
                        ""
                    }
                    if (text.isNotBlank()) onUtterance(text, SpeakerLock.vectorOf(json))
                } else {
                    val p = try {
                        JSONObject(r.partialResult).optString("partial", "")
                    } catch (e: Exception) {
                        ""
                    }
                    if (p.isNotBlank()) onPartial(p)
                }
            }
        } catch (e: Throwable) {
            onError("Mic chalu nahi hua: " + (e.message ?: e.javaClass.simpleName))
        } finally {
            running = false
            try {
                ar?.stop()
            } catch (e: Throwable) {
            }
            try {
                ar?.release()
            } catch (e: Throwable) {
            }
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
}

/** Settings se khulne wale dialog: awaaz sikhana aur awaaz test */
object SpeakerUi {

    private val PROMPTS = listOf(
        "Jarvis, aaj ka mausam kaisa hai?",
        "Mummy ko call lagao.",
        "YouTube par naya gaana chalao.",
        "Subah saat baje ka alarm laga do.",
        "WhatsApp kholo aur message bhejo.",
        "Volume thoda kam kar do.",
        "Mujhe abhi ka time batao.",
        "Torch jala do aur gallery kholo."
    )

    fun hasMic(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun box(act: Activity): LinearLayout {
        val b = LinearLayout(act)
        b.orientation = LinearLayout.VERTICAL
        val p = UiKit.dp(act, 20)
        b.setPadding(p, UiKit.dp(act, 8), p, 0)
        return b
    }

    /** NEEDED vakya sunkar awaaz sikhata hai. Ho jaye to onDone() */
    fun enroll(act: Activity, onDone: () -> Unit) {
        val needed = SpeakerLogic.NEEDED
        val samples = ArrayList<FloatArray>()
        val title = UiKit.text(act, "", 15f, bold = true)
        val hint = UiKit.text(act, "Mic sun raha hai\u2026", 13f, dim = true)
        val bar = UiKit.progress(act)
        bar.max = needed
        val b = box(act)
        b.addView(title)
        b.addView(bar)
        b.addView(hint)
        var finished = false
        var rec: SpeakerRecorder? = null

        fun prompt() {
            title.text = "Bolo (" + (samples.size + 1) + "/" + needed + "): " + PROMPTS[samples.size % PROMPTS.size]
        }
        prompt()

        val dlg = AlertDialog.Builder(act)
            .setTitle("\uD83C\uDF99 Meri awaaz sikhao")
            .setView(b)
            .setCancelable(false)
            .setNegativeButton("Roko") { _, _ -> rec?.stop() }
            .create()

        rec = SpeakerRecorder(
            act.applicationContext,
            { p -> act.runOnUiThread { if (!finished) hint.text = "\u2026 " + p } },
            { text, vec ->
                act.runOnUiThread {
                    if (!finished) {
                        if (vec == null) {
                            hint.text = "\"" + text + "\" thoda chhota tha, aaram se poora vakya bolo"
                        } else {
                            samples.add(vec)
                            bar.progress = samples.size
                            if (samples.size >= needed) {
                                finished = true
                                rec?.stop()
                                val thr = SpeakerLogic.suggestedThreshold(samples)
                                SpeakerLock.saveEnrolled(act, samples, thr)
                                dlg.dismiss()
                                UiKit.toast(act, "Ho gaya \u2705 Tumhari awaaz sikh li (tolerance " + (thr * 100).toInt() + "). Lock ON hai.")
                                onDone()
                            } else {
                                prompt()
                                hint.text = "\"" + text + "\" \u2713"
                            }
                        }
                    }
                }
            },
            { msg ->
                act.runOnUiThread {
                    if (!finished) {
                        finished = true
                        rec?.stop()
                        dlg.dismiss()
                        UiKit.toast(act, msg)
                    }
                }
            }
        )
        dlg.show()
        rec?.start()
    }

    /** Ek vakya bolo, dikhata hai ki tumhari awaaz se kitni milti hai */
    fun test(act: Activity) {
        val title = UiKit.text(act, "Koi bhi ek vakya bolo\u2026", 15f, bold = true)
        val hint = UiKit.text(act, "", 13f, dim = true)
        val b = box(act)
        b.addView(title)
        b.addView(hint)
        var finished = false
        var rec: SpeakerRecorder? = null
        val dlg = AlertDialog.Builder(act)
            .setTitle("\uD83E\uDDEA Awaaz test")
            .setView(b)
            .setCancelable(false)
            .setNegativeButton("Band karo") { _, _ -> rec?.stop() }
            .create()
        rec = SpeakerRecorder(
            act.applicationContext,
            { p -> act.runOnUiThread { if (!finished) hint.text = "\u2026 " + p } },
            { text, vec ->
                act.runOnUiThread {
                    if (!finished) {
                        if (vec == null) {
                            hint.text = "\"" + text + "\" thoda chhota tha, dobara lamba bolo"
                        } else {
                            finished = true
                            rec?.stop()
                            val sc = SpeakerLogic.score(vec, SpeakerLock.prints(act))
                            val thr = SpeakerLock.threshold(act)
                            val ok = sc <= thr
                            title.text = if (ok) "\u2705 Tumhari awaaz" else "\u274c Ye awaaz tumhari nahi lagi"
                            hint.text = "Doori " + String.format(java.util.Locale.US, "%.2f", sc) +
                                " (limit " + String.format(java.util.Locale.US, "%.2f", thr) + "). Kam = zyada milti hai."
                        }
                    }
                }
            },
            { msg ->
                act.runOnUiThread {
                    if (!finished) {
                        finished = true
                        rec?.stop()
                        dlg.dismiss()
                        UiKit.toast(act, msg)
                    }
                }
            }
        )
        dlg.show()
        rec?.start()
    }
}
