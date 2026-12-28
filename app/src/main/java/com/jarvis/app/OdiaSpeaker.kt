package com.jarvis.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Odia awaaz banata aur bajata hai (test screen aur chat dono). */
object OdiaSpeaker {
    private val turn = AtomicInteger()
    /** Is number tak ke bol naye jawab ne badal diye: unka callback naye ko na chhede */
    private val replaced = AtomicInteger()

    fun local(ctx: Context, name: String) = File(ctx.filesDir, "odia_tts/" + name.substringAfterLast('/'))

    fun ready(ctx: Context) = listOf("config.json", "onnx_manifest.json", "text_encoder.onnx",
        "flow_decoder.onnx", "vocoder.onnx").all { local(ctx, it).exists() }

    fun stop() { turn.incrementAndGet() }

    /** Bolne ki raftaar: naam aur lambai ka guna (chhota = tez) */
    val SPEEDS = listOf("Dheere" to 1.2f, "Normal" to 1.0f, "Tez" to 0.85f)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("odia_voice", Context.MODE_PRIVATE)

    fun speed(ctx: Context) = prefs(ctx).getInt("speed", 1).coerceIn(0, SPEEDS.size - 1)

    fun nextSpeed(ctx: Context) {
        prefs(ctx).edit().putInt("speed", (speed(ctx) + 1) % SPEEDS.size).apply()
    }

    /** Awaaz ki files hatao (jagah khali). Ban rahi awaaz khatam hone ke baad. */
    @Synchronized
    fun remove(ctx: Context) {
        stop()
        close()
        local(ctx, "x").parentFile?.deleteRecursively()
    }

    private fun note(ctx: Context, m: String) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { UiKit.toast(ctx, m) }
    }

    /** true = Odia jawab hai, phone wali awaaz ko nahi dena. done(true) = poora bol diya. */
    fun take(ctx: Context, text: String, done: (Boolean) -> Unit): Boolean {
        replaced.set(turn.get())
        stop()
        if (!OdiaVoiceLogic.isOdia(text)) return false
        val app = ctx.applicationContext
        if (!ready(app)) {
            note(app, "Odia awaaz ki files nahi hain. Odia awaaz (test) mein Bolo dabao.")
            android.os.Handler(android.os.Looper.getMainLooper()).post { done(false) }
        } else {
            say(app, text, done)
        }
        return true
    }

    fun playNow(ctx: Context, wav: FloatArray) = play(ctx, wav, turn.incrementAndGet())

    /** end(true) = poora bola, end(false) = roka gaya ya galti */
    fun say(ctx: Context, text: String, end: (Boolean) -> Unit) {
        val mine = turn.incrementAndGet()
        val app = ctx.applicationContext
        // Ek thread agla vaakya banata hai, doosra pichhla bolta hai
        val queue = ArrayBlockingQueue<Any>(1)
        fun put(item: Any) {
            while (turn.get() == mine) if (queue.offer(item, 100, TimeUnit.MILLISECONDS)) return
        }
        Thread {
            try {
                for (part in OdiaVoiceLogic.sentences(text)) {
                    if (turn.get() != mine) break
                    put(synth(app, part))
                }
                put(Unit)
            } catch (e: Throwable) {
                put(e)
            }
        }.start()
        Thread {
            var done = false
            try {
                while (turn.get() == mine) {
                    val item = queue.poll(100, TimeUnit.MILLISECONDS) ?: continue
                    if (item is Throwable) throw item
                    if (item !is FloatArray) break
                    if (item.isNotEmpty()) play(app, item, mine)
                }
                done = turn.get() == mine
            } catch (e: Throwable) {
                android.util.Log.w("OdiaSpeaker", e)
                note(app, "❌ Odia awaaz: " + (e.message ?: e.javaClass.simpleName))
            }
            if (mine > replaced.get()) end(done)
        }.start()
    }

    /** Model 2 minute khula rehta hai, phir RAM khali */
    private val open = HashMap<String, OrtSession>()
    private val idle = Handler(Looper.getMainLooper())
    private val closeLater = Runnable { Thread { close() }.start() }

    private fun session(ctx: Context, name: String): OrtSession =
        open.getOrPut(name) {
            try {
                OrtEnvironment.getEnvironment().createSession(local(ctx, name).path, OrtSession.SessionOptions())
            } catch (e: Exception) {
                // Kharab file hamesha fail karti rahegi: hata do, taaki dobara download ho
                local(ctx, name).delete()
                throw Exception("Model file kharab thi. Odia awaaz (test) mein Bolo dabakar dobara download karo.")
            }
        }

    @Synchronized
    private fun close() {
        open.values.forEach { it.close() }
        open.clear()
    }

    private fun play(ctx: Context, wav: FloatArray, mine: Int) {
        val pcm = ShortArray(wav.size) { (wav[it] * 32767).toInt().toShort() }
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(24000)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2).build()
        try {
            t.write(pcm, 0, pcm.size)
            t.setVolume(QuietMode.params(ctx)?.getFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME) ?: 1f)
            t.play()
            var left = pcm.size / 24L + 150
            while (left > 0 && turn.get() == mine) { Thread.sleep(50); left -= 50 }
        } finally {
            t.release()
        }
    }

    @Synchronized
    fun synth(ctx: Context, text: String): FloatArray {
        idle.removeCallbacks(closeLater)
        idle.postDelayed(closeLater, 120_000)
        val cfg = JSONObject(local(ctx, "config.json").readText())
        val multiple = JSONObject(local(ctx, "onnx_manifest.json").readText()).getInt("frame_multiple")
        val sym = cfg.getJSONObject("vocab").getJSONArray("symbols")
        val ids = OdiaVoiceLogic.ids(text, List(sym.length()) { sym.getString(it) })
        if (ids.isEmpty()) return FloatArray(0)
        val syn = cfg.getJSONObject("synthesis")
        val idt = cfg.getJSONObject("ids")
        val env = OrtEnvironment.getEnvironment()
        fun floats(a: FloatArray, vararg s: Long) = OnnxTensor.createTensor(env, FloatBuffer.wrap(a), s)
        fun longs(a: LongArray, vararg s: Long) = OnnxTensor.createTensor(env, LongBuffer.wrap(a), s)
        fun read(t: OnnxTensor): FloatArray = t.floatBuffer.let { b -> FloatArray(b.remaining()).also { b.get(it) } }

        session(ctx, "text_encoder.onnx").let { enc ->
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
                val w = OdiaVoiceLogic.durations(logw, syn.getJSONObject("length_scale").getDouble("or_F").toFloat() * SPEEDS[speed(ctx)].second)
                val len = maxOf(w.sum().toInt(), 2)
                val pad = (len + multiple - 1) / multiple * multiple
                val tok = OdiaVoiceLogic.frameTokens(w, pad)
                val mu = FloatArray(bins * pad) { val f = it % pad; if (f < len) muX[it / pad * ids.size + tok[f]] else 0f }
                val mask = FloatArray(pad) { if (it < len) 1f else 0f }
                val rnd = java.util.Random()
                val temp = syn.getDouble("temperature").toFloat()
                val x = FloatArray(bins * pad) { rnd.nextGaussian().toFloat() * temp }
                val steps = syn.getInt("n_timesteps")
                session(ctx, "flow_decoder.onnx").let { dec ->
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
                session(ctx, "vocoder.onnx").let { voc ->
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
}
