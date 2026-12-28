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
        fun label() = "Raftaar: " + OdiaSpeaker.SPEEDS[OdiaSpeaker.speed(c)].first
        var speedButton: android.view.View? = null
        speedButton = UiKit.button(c, label()) {
            OdiaSpeaker.nextSpeed(c)
            (speedButton as? android.widget.TextView)?.text = label()
        }
        container.addView(speedButton)
        var sure = false
        container.addView(UiKit.button(c, "🗑 Odia awaaz ki files hatao") {
            if (busy) {
                status.text = "Abhi kaam chal raha hai, thoda ruko."
            } else if (!sure) {
                sure = true
                status.text = "Pakka? Dobara dabao. Phir se chahiye to 90 MB download hoga."
            } else {
                sure = false
                busy = true
                Thread {
                    OdiaSpeaker.remove(applicationContext)
                    busy = false
                    show(status, "✅ Files hat gayi.")
                }.start()
            }
        })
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
                val total = body.contentLength()
                part.outputStream().use { sink ->
                    val source = body.byteStream()
                    val buffer = ByteArray(64 * 1024)
                    var got = 0L
                    var shown = -1
                    while (true) {
                        val n = source.read(buffer)
                        if (n < 0) break
                        sink.write(buffer, 0, n)
                        got += n
                        val percent = if (total > 0) (got * 100 / total).toInt() else -1
                        if (percent > shown) {
                            shown = percent
                            progress("Download ${i + 1}/${files.size}: $percent%")
                        }
                    }
                }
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
