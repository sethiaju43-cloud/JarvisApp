package com.jarvis.app

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * 3D character (VRM): phone ke andar WebView mein three.js + three-vrm se chalta hai, internet nahi chahiye.
 * Jarvi bolta hai to munh hilta hai, jawab ke hisaab se chehre ka bhaav badalta hai, palak jhapakti hai, saans leti hai.
 * Apni .vrm file 📂 se chun sakte ho; na chuno to app ke saath aayi default chalti hai.
 */
class Avatar3DActivity : AppCompatActivity(), AvatarSpeech.Listener {

    private lateinit var web: WebView
    private lateinit var info: TextView
    private var dimColor = Color.GRAY
    private val ui = Handler(Looper.getMainLooper())
    private val stopSoon = Runnable { js("window.avatar&&window.avatar.setSpeaking(false)") }

    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importModel(uri)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun modelFile() = File(File(filesDir, "vrm").also { it.mkdirs() }, "current.vrm")

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val th = AppTheme.current(this)
        val root = FrameLayout(this)
        root.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(th.bg1, th.bg3))
        setContentView(root)

        web = WebView(this)
        web.setBackgroundColor(Color.TRANSPARENT)
        web.settings.javaScriptEnabled = true
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false
        web.settings.mediaPlaybackRequiresUserGesture = true
        web.addJavascriptInterface(Bridge(), "JarviAvatar")
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? = serve(request)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
        }
        root.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // upar ki patti: wapas, naam, file chuno, default wapas
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(8), dp(28), dp(8), dp(4))
        top.addView(chip("←", th.accent) { finish() })
        val title = TextView(this)
        title.text = "3D Character"
        title.setTextColor(th.text)
        title.textSize = 17f
        title.setPadding(dp(10), 0, dp(10), 0)
        top.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(chip("📂 VRM chuno", th.accent) { pick.launch(arrayOf("*/*")) })
        top.addView(chip("↩️", th.accent) { resetModel() })
        root.addView(top, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))

        // neeche ki patti: bhaav, haath hilana, zoom
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setPadding(dp(8), dp(4), dp(8), dp(4))
        bar.addView(chip("🙂", th.accent2) { emo("neutral") })
        bar.addView(chip("😊", th.accent2) { emo("happy") })
        bar.addView(chip("😢", th.accent2) { emo("sad") })
        bar.addView(chip("😮", th.accent2) { emo("surprised") })
        bar.addView(chip("😌", th.accent2) { emo("relaxed") })
        bar.addView(chip("👋", th.accent2) { js("window.avatar&&window.avatar.gesture('wave')") })
        bar.addView(chip("🔍 Zoom", th.accent2) { js("window.avatar&&window.avatar.toggleFraming()") })
        val scroll = HorizontalScrollView(this)
        scroll.isHorizontalScrollBarEnabled = false
        scroll.addView(bar)
        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.VERTICAL
        bottom.setPadding(0, 0, 0, dp(16))
        info = TextView(this)
        dimColor = th.dim
        info.setTextColor(dimColor)
        info.textSize = 12f
        info.gravity = Gravity.CENTER
        info.setPadding(dp(16), 0, dp(16), dp(4))
        bottom.addView(info, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        bottom.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(bottom, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

        info.text = "Model load ho raha hai..."
        web.loadUrl("https://$HOST/avatar3d/avatar.html")
    }

    private fun chip(label: String, color: Int, onClick: () -> Unit): TextView {
        val t = TextView(this)
        t.text = label
        t.setTextColor(Color.WHITE)
        t.textSize = 15f
        t.gravity = Gravity.CENTER
        t.setPadding(dp(14), dp(8), dp(14), dp(8))
        val bg = GradientDrawable()
        bg.cornerRadius = dp(18).toFloat()
        bg.setColor(AppTheme.alpha(color, 200))
        t.background = bg
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(dp(4), 0, dp(4), 0)
        t.layoutParams = lp
        t.setOnClickListener { onClick() }
        return t
    }

    private fun emo(name: String) {
        if (name !in Avatar3DLogic.emotions) return
        js("window.avatar&&window.avatar.setEmotion('$name',6000)")
    }

    private fun js(code: String) {
        ui.post { try { web.evaluateJavascript(code, null) } catch (_: Exception) {} }
    }

    // ---------- model file ----------
    private fun importModel(uri: Uri) {
        info.text = "File copy ho rahi hai..."
        Thread {
            var msg: String
            try {
                val tmp = File(modelFile().parentFile, "import.tmp")
                var total = 0L
                var head = ByteArray(0)
                contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            if (total == 0L) head = buf.copyOf(minOf(n, 4))
                            total += n
                            if (total > Avatar3DLogic.MAX_MODEL_BYTES) break
                            out.write(buf, 0, n)
                        }
                    }
                }
                if (!Avatar3DLogic.sizeOk(total) || !Avatar3DLogic.looksLikeGlb(head)) {
                    tmp.delete()
                    msg = "Ye sahi VRM file nahi lagti (ya bahut badi hai, 150 MB tak chalti hai)."
                } else {
                    modelFile().delete()
                    if (!tmp.renameTo(modelFile())) { tmp.copyTo(modelFile(), overwrite = true); tmp.delete() }
                    msg = "Naya character lag gaya."
                    ui.post { web.reload() }
                }
            } catch (e: Exception) {
                msg = "File nahi khul payi: " + (e.message ?: "")
            }
            ui.post { info.text = msg; UiKit.toast(this, msg) }
        }.start()
    }

    private fun resetModel() {
        modelFile().delete()
        info.text = "Default character wapas aa raha hai..."
        web.reload()
    }

    // ---------- page ko saaman dena (internet nahi) ----------
    private fun serve(req: WebResourceRequest): WebResourceResponse? {
        val uri = req.url
        if (uri.host != HOST) return notFound()
        val path = uri.path ?: return notFound()
        return try {
            when {
                path.startsWith("/avatar3d/") && !path.contains("..") ->
                    reply(mime(path), assets.open(path.removePrefix("/")))
                path == "/model/current.vrm" -> {
                    val f = modelFile()
                    val s: InputStream? = if (f.isFile && f.length() > Avatar3DLogic.MIN_MODEL_BYTES) FileInputStream(f)
                    else try { assets.open("avatar3d/default.vrm") } catch (_: Exception) { null }
                    if (s == null) notFound() else reply("application/octet-stream", s)
                }
                else -> notFound()
            }
        } catch (e: Exception) { notFound() }
    }

    private fun mime(p: String) = when {
        p.endsWith(".html") -> "text/html"
        p.endsWith(".js") -> "application/javascript"
        else -> "application/octet-stream"
    }

    private fun reply(type: String, s: InputStream): WebResourceResponse {
        val r = WebResourceResponse(type, "utf-8", s)
        r.responseHeaders = mapOf("Access-Control-Allow-Origin" to "*", "Cache-Control" to "no-store")
        return r
    }

    private fun notFound() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))

    inner class Bridge {
        @JavascriptInterface
        fun onStatus(msg: String) {
            ui.post {
                when {
                    msg == "ready" -> { info.setTextColor(dimColor); info.text = "Kheench kar ghumao · do ungli se zoom · do baar dabao = seedha"; if (AvatarSpeech.speaking) js("window.avatar.setSpeaking(true)") }
                    msg.startsWith("ERR:") -> { info.text = msg.removePrefix("ERR:").trim(); info.setTextColor(Color.parseColor("#FF6B6B")) }
                    else -> { info.setTextColor(dimColor); info.text = msg }
                }
            }
        }
    }

    // ---------- Jarvi ke bolne ki khabar ----------
    override fun onSpeaking(on: Boolean, text: String) {
        ui.post {
            ui.removeCallbacks(stopSoon)
            if (on) {
                js("window.avatar&&window.avatar.setEmotion('${Avatar3DLogic.emotionFor(text)}',7000)")
                if (Avatar3DLogic.isGreeting(text)) js("window.avatar&&window.avatar.gesture('wave')")
                js("window.avatar&&window.avatar.setSpeaking(true)")
                ui.postDelayed(stopSoon, 60_000)      // agar "band" ki khabar kho jaye to munh khula na rahe
            } else {
                js("window.avatar&&window.avatar.setSpeaking(false)")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        AvatarSpeech.add(this)
    }

    override fun onPause() {
        AvatarSpeech.remove(this)
        ui.removeCallbacks(stopSoon)
        web.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        (web.parent as? ViewGroup)?.removeView(web)
        web.destroy()
        super.onDestroy()
    }

    companion object { private const val HOST = "appassets.jarvis.local" }
}
