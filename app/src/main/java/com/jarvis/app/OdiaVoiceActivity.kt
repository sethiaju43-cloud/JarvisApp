package com.jarvis.app

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/** Test screen: Odia awaaz download karke ek vaakya bolo. Jawabon mein abhi judi nahi. */
class OdiaVoiceActivity : ScreenActivity() {

    private val base = "https://huggingface.co/sulabhkatiyar/indic-tiny-tts-odia/resolve/e1791a9da17c5f9c53128823b1b3d2b4046525bf/"
    private val files = listOf("config.json", "onnx/onnx_manifest.json", "onnx/text_encoder.onnx",
        "onnx/flow_decoder.onnx", "onnx/vocoder.onnx")
    @Volatile private var busy = false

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
                        val wav = OdiaSpeaker.synth(applicationContext, text)
                        val secs = (System.currentTimeMillis() - t0) / 1000.0
                        show(status, "✅ %.1f sec ki awaaz, %.1f sec mein bani".format(wav.size / 24000.0, secs))
                        OdiaSpeaker.playNow(applicationContext, wav)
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

    private fun local(name: String) = OdiaSpeaker.local(this, name)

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

    override fun onDestroy() {
        OdiaSpeaker.stop()
        super.onDestroy()
    }
}
