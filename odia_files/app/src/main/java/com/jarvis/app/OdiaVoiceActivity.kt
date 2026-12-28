package com.jarvis.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer

/** Test screen: Odia awaaz download karke ek vaakya bolo. Jawabon mein abhi judi nahi. */
class OdiaVoiceActivity : ScreenActivity() {

    private val base = "https://huggingface.co/sulabhkatiyar/indic-tiny-tts-odia/resolve/e1791a9da17c5f9c53128823b1b3d2b4046525bf/"
    private val files = listOf("config.json", "onnx/onnx_manifest.json", "onnx/text_encoder.onnx",
        "onnx/flow_decoder.onnx", "onnx/vocoder.onnx")
    @Volatile private var busy = false
    private var track: AudioTrack? = null

    override fun screenTitle() = "Odia awaaz (test)"

    override fun build() {
        val c = this
        val input = UiKit.input(c, "Odia vaakya", "ନମସ୍କାର! ଆଜି ପାଗ ବହୁତ ଭଲ ଅଛି।")
        val status = UiKit.text(c, "Pehli baar internet se lagbhag 90 MB download hoga.", 13f)
        container.addView(input)
        container.addView(UiKit.button(c, "▶ Bolo") {
            if (!busy) {
                busy = true
                val text = input.text.toString().take(200)
                Thread {
                    try {
                        download { show(status, it) }
                        show(status, "Awaaz ban rahi hai...")
                        val t0 = System.currentTimeMillis()
                        val wav = speak(text)
                        val secs = (System.currentTimeMillis() - t0) / 1000.0
                        show(status, "✅ %.1f sec ki awaaz, %.1f sec mein bani".format(wav.size / 24000.0, secs))
                        play(wav)
                    } catch (e: Throwable) {
                        show(status, "❌ " + (e.message ?: e.javaClass.simpleName))
                    } finally {
                        busy = false
                    }
                }.start()
            }
        })
        container.addView(status)
        container.addView(UiKit.text(c, "Model: Indic Tiny TTS Odia, Sulabh Katiyar (CC-BY-4.0). Data: AI4Bharat Rasa.", 11f, dim = true))
    }

    private fun show(v: android.widget.TextView, m: String) = runOnUiThread { v.text = m }

    private fun local(name: String) = File(filesDir, "odia_tts/" + name.substringAfterLast('/'))

    private fun download(progress: (String) -> Unit) {
        val client = OkHttpClient()
        files.forEachIndexed { i, name ->
            val out = local(name)
            if (out.exists()) return@forEachIndexed
            progress("Download ${i + 1}/${files.size}...")
            out.parentFile?.mkdirs()
            val part = File(out.path + ".part")
            client.newCall(Request.Builder().url(base + name).build()).execute().use { r ->
                val body = r.body
                if (!r.isSuccessful || body == null) throw Exception("Download fail: " + r.code)
                part.outputStream().use { body.byteStream().copyTo(it) }
                if (body.contentLength() > 0 && part.length() != body.contentLength()) throw Exception("Download adhoora raha")
            }
            if (!part.renameTo(out)) throw Exception("File save nahi hui")
        }
    }

    private fun speak(text: String): FloatArray {
        val cfg = JSONObject(local("config.json").readText())
        val multiple = JSONObject(local("onnx_manifest.json").readText()).getInt("frame_multiple")
        val sym = cfg.getJSONObject("vocab").getJSONArray("symbols")
        val ids = OdiaVoiceLogic.ids(text, List(sym.length()) { sym.getString(it) })
        if (ids.isEmpty()) throw Exception("Odia akshar likhiye")
        val syn = cfg.getJSONObject("synthesis")
        val idt = cfg.getJSONObject("ids")
        val env = OrtEnvironment.getEnvironment()
        fun floats(a: FloatArray, vararg s: Long) = OnnxTensor.createTensor(env, FloatBuffer.wrap(a), s)
        fun longs(a: LongArray, vararg s: Long) = OnnxTensor.createTensor(env, LongBuffer.wrap(a), s)
        fun open(n: String): OrtSession = env.createSession(local(n).path, OrtSession.SessionOptions())
        fun read(t: OnnxTensor): FloatArray = t.floatBuffer.let { b -> FloatArray(b.remaining()).also { b.get(it) } }

        open("text_encoder.onnx").use { enc ->
            val inputs = mapOf(
                "tokens" to longs(ids, 1, ids.size.toLong()),
                "token_lengths" to longs(longArrayOf(ids.size.toLong()), 1),
                "language" to longs(longArrayOf(idt.getLong("language")), 1),
                "speaker" to longs(longArrayOf(idt.getJSONObject("speakers").getLong("or_F")), 1),
                "style" to longs(longArrayOf(idt.getJSONObject("styles").getLong("read")), 1))
            enc.run(inputs).use { res ->
                val muX = read(res.get("mu_x").get() as OnnxTensor)
                val logw = read(res.get("logw").get() as OnnxTensor)
                val cond = res.get("cond").get() as OnnxTensor
                val bins = muX.size / ids.size
                val w = OdiaVoiceLogic.durations(logw, syn.getJSONObject("length_scale").getDouble("or_F").toFloat())
                val len = maxOf(w.sum().toInt(), 2)
                val pad = (len + multiple - 1) / multiple * multiple
                val tok = OdiaVoiceLogic.frameTokens(w, pad)
                val mu = FloatArray(bins * pad) { val f = it % pad; if (f < len) muX[it / pad * ids.size + tok[f]] else 0f }
                val mask = FloatArray(pad) { if (it < len) 1f else 0f }
                val rnd = java.util.Random()
                val temp = syn.getDouble("temperature").toFloat()
                val x = FloatArray(bins * pad) { rnd.nextGaussian().toFloat() * temp }
                val steps = syn.getInt("n_timesteps")
                open("flow_decoder.onnx").use { dec ->
                    for (s in 0 until steps) {
                        val step = mapOf("x" to floats(x, 1, bins.toLong(), pad.toLong()),
                            "mask" to floats(mask, 1, 1, pad.toLong()),
                            "mu" to floats(mu, 1, bins.toLong(), pad.toLong()),
                            "t" to floats(floatArrayOf(s.toFloat() / steps), 1), "cond" to cond)
                        dec.run(step).use { out ->
                            val v = read(out.get(0) as OnnxTensor)
                            for (i in x.indices) x[i] += v[i] / steps
                        }
                    }
                }
                val stats = cfg.getJSONArray("mel_stats")
                val mean = stats.getDouble(0).toFloat()
                val std = stats.getDouble(1).toFloat()
                val mel = FloatArray(bins * len) { x[it / len * pad + it % len] * std + mean }
                open("vocoder.onnx").use { voc ->
                    voc.run(mapOf("mel" to floats(mel, 1, bins.toLong(), len.toLong()))).use { out ->
                        @Suppress("UNCHECKED_CAST")
                        val re = (out.get("real").get().value as Array<Array<FloatArray>>)[0]
                        @Suppress("UNCHECKED_CAST")
                        val im = (out.get("imag").get().value as Array<Array<FloatArray>>)[0]
                        return OdiaVoiceLogic.istft(re, im, 1024, 256)
                    }
                }
            }
        }
    }

    private fun play(wav: FloatArray) {
        track?.release()
        val pcm = ShortArray(wav.size) { (wav[it] * 32767).toInt().toShort() }
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(24000)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(maxOf(pcm.size * 2, 2)).build()
        t.write(pcm, 0, pcm.size)
        t.play()
        track = t
    }

    override fun onDestroy() {
        track?.release()
        track = null
        super.onDestroy()
    }
}
