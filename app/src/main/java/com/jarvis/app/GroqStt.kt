package com.jarvis.app

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.ByteArrayOutputStream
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

    // Speaker lock ON ho to awaaz PCM mein record hoti hai (voice print ke liye), phir WAV banakar Groq ko jaati hai
    @Volatile private var pcmRun = false
    @Volatile private var pcmThread: Thread? = null
    private val pcmBuf = ByteArrayOutputStream()
    private var sendFile: File = file
    private var sendName = "v.m4a"
    private var sendMime = "audio/mp4"

    @Suppress("DEPRECATION")
    fun start() {
        if (SpeakerLock.active(ctx)) {
            startPcm()
            return
        }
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
        if (pcmThread != null) {
            pcmRun = false
            return
        }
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
        pcmRun = false
        release()
        file.delete()
    }

    @SuppressLint("MissingPermission")
    private fun startPcm() {
        val rate = 16000
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val ar = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, 8192)
            )
        } catch (e: Exception) {
            null
        }
        if (ar == null || ar.state != AudioRecord.STATE_INITIALIZED) {
            try {
                ar?.release()
            } catch (e: Exception) {
            }
            cb.onError("Mic shuru nahi hua \uD83D\uDE15")
            return
        }
        pcmRun = true
        cb.onPartial("Sun rahi hoon\u2026 aaram se boliye")
        val t = Thread { pcmLoop(ar) }
        pcmThread = t
        t.start()
    }

    private fun pcmLoop(ar: AudioRecord) {
        val buf = ShortArray(1600)
        var loud = false
        var quiet = 0
        var ticks = 0
        try {
            ar.startRecording()
            while (pcmRun && !dead) {
                val n = ar.read(buf, 0, buf.size)
                if (n < 0) break
                if (n == 0) continue
                val bb = ByteArray(n * 2)
                var peak = 0
                for (i in 0 until n) {
                    val s = buf[i].toInt()
                    bb[2 * i] = (s and 0xff).toByte()
                    bb[2 * i + 1] = ((s shr 8) and 0xff).toByte()
                    val a = if (s < 0) -s else s
                    if (a > peak) peak = a
                }
                synchronized(pcmBuf) { pcmBuf.write(bb) }
                ticks++
                if (peak > 1800) {
                    loud = true
                    quiet = 0
                } else {
                    quiet++
                }
                // pehle jaisa hi: 2.4 sec chup, ya 8 sec kuch nahi suna, ya 30 sec max
                if ((loud && quiet >= 24) || (!loud && ticks >= 80) || ticks >= 300) break
            }
        } catch (e: Exception) {
        } finally {
            try {
                ar.stop()
            } catch (e: Exception) {
            }
            ar.release()
        }
        pcmRun = false
        finishPcm()
    }

    private fun finishPcm() {
        val pcm = synchronized(pcmBuf) { pcmBuf.toByteArray() }
        pcmThread = null
        if (dead) return
        if (pcm.size < 12000) {
            main.post { if (!dead) cb.onError("Kuch sunai nahi diya \uD83E\uDD7A") }
            return
        }
        main.post { if (!dead) cb.onPartial("Awaaz check ho rahi hai\u2026") }
        val verdict = SpeakerLock.check(ctx, SpeakerLock.vectorOfPcm(ctx, pcm))
        if (!verdict.ok) {
            main.post { if (!dead) cb.onError(verdict.msg) }
            return
        }
        var text = ""
        var err = "Kuch sunai nahi diya \uD83E\uDD7A"
        val wav = File(ctx.cacheDir, "voice_groq.wav")
        try {
            wav.writeBytes(SpeakerLogic.wavBytes(pcm, 16000))
            sendFile = wav
            sendName = "v.wav"
            sendMime = "audio/wav"
            text = upload()
        } catch (e: Exception) {
            err = "Groq se awaaz samajh nahi aayi (internet ya key check karo) \uD83D\uDE15"
        }
        wav.delete()
        main.post {
            if (!dead) {
                if (text.isBlank()) cb.onError(err) else cb.onFinal(text)
            }
        }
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
            o.write(("--$b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"$sendName\"\r\n" +
                "Content-Type: $sendMime\r\n\r\n").toByteArray())
            sendFile.inputStream().use { it.copyTo(o) }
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
