package com.jarvis.app

import android.content.Context
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Mic button ki awaaz Groq Whisper se text mein. Recording bhejne ke baad delete hoti hai. */
class GroqStt(private val ctx: Context, private val key: String, private val cb: VoiceInput.Callback) {
    private val main = Handler(Looper.getMainLooper())
    private val file = File(ctx.cacheDir, "voice_groq.m4a")
    private var rec: MediaRecorder? = null
    @Volatile private var dead = false
    private var ticks = 0
    private var quiet = 0
    private var heard = false

    @Suppress("DEPRECATION")
    fun start() {
        try {
            val r = MediaRecorder()
            rec = r
            r.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16000)
            r.setAudioEncodingBitRate(64000)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            cb.onPartial("Sun rahi hoon… aaram se boliye")
            main.postDelayed(tick, 200)
        } catch (e: Exception) {
            release()
            cb.onError("Mic shuru nahi hua 😕")
        }
    }

    // Atak kar bolne par jaldi na kaate: 2.5 second chup rehne par hi rukta hai
    private val tick = object : Runnable {
        override fun run() {
            val r = rec ?: return
            ticks++
            if (r.maxAmplitude > 1800) { heard = true; quiet = 0 } else quiet++
            val done = (heard && quiet >= 12) || (!heard && ticks >= 40) || ticks >= 150
            if (done) stop() else main.postDelayed(this, 200)
        }
    }

    private fun release() {
        main.removeCallbacks(tick)
        val r = rec ?: return
        rec = null
        try { r.stop() } catch (e: Exception) {}
        r.release()
    }

    fun stop() {
        if (rec == null) return
        release()
        Thread {
            var text = ""
            var err = "Kuch sunai nahi diya 🥺"
            try {
                text = upload()
            } catch (e: Exception) {
                err = "Groq se awaaz samajh nahi aayi (internet ya key check karo) 😕"
            }
            file.delete()
            main.post {
                if (!dead) { if (text.isBlank()) cb.onError(err) else cb.onFinal(text) }
            }
        }.start()
    }

    fun cancel() {
        dead = true
        release()
        file.delete()
    }

    private fun upload(): String {
        val b = "jarvis" + System.currentTimeMillis()
        val c = URL("https://api.groq.com/openai/v1/audio/transcriptions").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.doOutput = true
        c.setRequestProperty("Authorization", "Bearer $key")
        c.setRequestProperty("Content-Type", "multipart/form-data; boundary=$b")
        val fields = mutableMapOf(
            "model" to "whisper-large-v3",
            "prompt" to "Jarvis, ChatGPT, Gemini, YouTube, WhatsApp. चैट जीपीटी खोलो, वॉलपेपर बनाओ।"
        )
        if (Prefs.str(ctx, "lang", "hi-IN").startsWith("hi")) fields["language"] = "hi"
        c.outputStream.use { o ->
            for ((k, v) in fields) {
                o.write("--$b\r\nContent-Disposition: form-data; name=\"$k\"\r\n\r\n$v\r\n".toByteArray())
            }
            o.write(("--$b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"v.m4a\"\r\n" +
                "Content-Type: audio/mp4\r\n\r\n").toByteArray())
            file.inputStream().use { it.copyTo(o) }
            o.write("\r\n--$b--\r\n".toByteArray())
        }
        try {
            val body = c.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(body).optString("text").trim()
        } finally {
            c.disconnect()
        }
    }
}
