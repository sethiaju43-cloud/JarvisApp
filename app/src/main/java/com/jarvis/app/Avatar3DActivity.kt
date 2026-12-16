package com.jarvis.app

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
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
import java.io.FileInputStream
import java.io.InputStream

/**
 * 3D character (VRM), do alag character (1 aur 2): upar ke "1" / "2" se badlo, har ek ki apni VRM file.
 * Phone ke andar WebView mein three.js + three-vrm se chalta hai, internet nahi chahiye.
 * Jarvi bolta hai to munh hilta hai, jawab ke hisaab se chehre ka bhaav badalta hai, palak jhapakti hai, saans leti hai.
 */
class Avatar3DActivity : AppCompatActivity(), AvatarSpeech.Listener {

    private lateinit var web: WebView
    private lateinit var info: TextView
    private lateinit var tab1: TextView
    private lateinit var tab2: TextView
    private var dimColor = Color.GRAY
    private var accent = Color.GRAY
    private var slot = 1
    private val ui = Handler(Looper.getMainLooper())
    private val stopSoon = Runnable { js("window.avatar&&window.avatar.setSpeaking(false)") }

    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importModel(uri)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val th = AppTheme.current(this)
        dimColor = th.dim
        accent = th.accent
        slot = Avatar3DSlots.viewSlot(this)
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

        // upar ki patti: wapas, character 1 / 2, file chuno, default (ya khali) wapas
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(8), dp(28), dp(8), dp(4))
        top.addView(chip("←", th.accent) { finish() })
        tab1 = chip("1", th.accent) { selectSlot(1) }
        tab2 = chip("2", th.accent) { selectSlot(2) }
        top.addView(tab1)
        top.addView(tab2)
        val gap = TextView(this)
        top.addView(gap, LinearLayout.LayoutParams(0, 1, 1f))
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
        info.setTextColor(dimColor)
        info.textSize = 12f
        info.gravity = Gravity.CENTER
        info.setPadding(dp(16), 0, dp(16), dp(4))
        bottom.addView(info, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        bottom.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(bottom, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

        showSlot()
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

    private fun paintTab(t: TextView, selected: Boolean) {
        val bg = GradientDrawable()
        bg.cornerRadius = dp(18).toFloat()
        bg.setColor(AppTheme.alpha(accent, if (selected) 255 else 90))
        if (selected) bg.setStroke(dp(2), Color.WHITE)
        t.background = bg
    }

    private fun selectSlot(n: Int) {
        val s = Avatar3DSlots.clamp(n)
        if (s == slot) return
        slot = s
        Prefs.setInt(this, "avatar3d_view_slot", slot)
        showSlot()
    }

    /** chuna hua character dikhao; slot 2 mein file na ho to batao ki 📂 se chuno */
    private fun showSlot() {
        paintTab(tab1, slot == 1)
        paintTab(tab2, slot == 2)
        info.setTextColor(dimColor)
        if (Avatar3DSlots.hasModel(this, slot)) {
            info.text = "Character $slot load ho raha hai..."
            web.loadUrl(Avatar3DSlots.url(slot))
        } else {
            web.loadUrl("about:blank")
            info.text = "Character $slot ke liye abhi koi VRM nahi hai. Upar 📂 VRM chuno dabao."
        }
    }

    private fun emo(name: String) {
        if (name !in Avatar3DLogic.emotions) return
        js("window.avatar&&window.avatar.setEmotion('$name',6000)")
    }

    private fun js(code: String) {
        ui.post { try { web.evaluateJavascript(code, null) } catch (_: Exception) {} }
    }

    // ---------- model file (jo character khula hai uski) ----------
    private fun importModel(uri: Uri) {
        val target = slot
        info.setTextColor(dimColor)
        info.text = "File copy ho rahi hai..."
        Thread {
            var msg: String
            try {
                val dest = Avatar3DSlots.file(this, target)
                val tmp = java.io.File(dest.parentFile, "import.tmp")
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
                    dest.delete()
                    if (!tmp.renameTo(dest)) { tmp.copyTo(dest, overwrite = true); tmp.delete() }
                    msg = "Character $target ke liye naya VRM lag gaya."
                    ui.post { if (slot == target) showSlot() }
                }
            } catch (e: Exception) {
                msg = "File nahi khul payi: " + (e.message ?: "")
            }
            ui.post { UiKit.toast(this, msg) }
        }.start()
    }

    private fun resetModel() {
        Avatar3DSlots.file(this, slot).delete()
        showSlot()
        UiKit.toast(this, if (slot == 1) "Default character wapas aa gaya." else "Character 2 ka VRM hata diya.")
    }

    // ---------- page ko saaman dena (internet nahi) ----------
    private fun serve(req: WebResourceRequest): WebResourceResponse? {
        val uri = req.url
        if (uri.host != Avatar3DSlots.HOST) return notFound()
        val path = uri.path ?: return notFound()
        return try {
            val modelSlot = Avatar3DSlots.slotForModelPath(path)
            when {
                path.startsWith("/avatar3d/") && !path.contains("..") ->
                    reply(mime(path), assets.open(path.removePrefix("/")))
                modelSlot != null -> {
                    val f = Avatar3DSlots.file(this, modelSlot)
                    val s: InputStream? = if (Avatar3DSlots.fileOk(f)) FileInputStream(f)
                    else if (modelSlot == 1) try { assets.open("avatar3d/default.vrm") } catch (_: Exception) { null }
                    else null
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
                    msg == "ready" -> {
                        info.setTextColor(dimColor)
                        info.text = "Character $slot · kheench kar ghumao · do ungli se zoom · do baar dabao = seedha"
                        if (AvatarSpeech.speaking) js("window.avatar.setSpeaking(true)")
                    }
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
}
