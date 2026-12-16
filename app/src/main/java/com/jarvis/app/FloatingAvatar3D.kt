package com.jarvis.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.io.InputStream

/**
 * Floating Jarvi ke dabbe (petBox) ke andar 3D character. Kaun sa (1 ya 2) Settings ke switch se tay hota hai.
 * Tasveer wale pose chhup jaate hain; 3D na chale to wapas aa jaate hain.
 * Chhua nahi jata (kheenchna/dabana petBox hi sambhalta hai), isliye drag, tap aur long-press pehle jaise chalte hain.
 */
class FloatingAvatar3D(
    context: Context,
    private val box: FrameLayout,
    private val front: View,
    private val back: View,
) : AvatarSpeech.Listener {

    private val app = context.applicationContext
    private val ui = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var ready = false
    private val slot = Avatar3DSlots.floatSlot(context)
    private var hideGuard: ViewTreeObserver.OnPreDrawListener? = null
    private val calmDown = Runnable { js("window.avatar&&window.avatar.setSpeaking(false)"); js("window.avatar&&window.avatar.setFps(12)") }

    /** WebView jo chhuaa hi nahi jata: chhoone wali ghatnayein piche petBox ko mil jaati hain */
    private class TouchlessWebView(c: Context) : WebView(c) {
        override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false
        override fun onTouchEvent(event: MotionEvent?): Boolean = false
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun start() {
        try {
            if (!Avatar3DSlots.hasModel(app, slot)) { fallBack(); return }
            val w = TouchlessWebView(app)
            w.setBackgroundColor(Color.TRANSPARENT)
            w.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            w.settings.javaScriptEnabled = true
            w.settings.allowFileAccess = false
            w.settings.allowContentAccess = false
            w.addJavascriptInterface(Bridge(), "JarviAvatar")
            w.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? = serve(request)
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            }
            box.addView(w, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            web = w
            hidePng()
            AvatarSpeech.add(this)
            w.loadUrl(Avatar3DSlots.url(slot))
        } catch (e: Throwable) {
            fallBack()
        }
    }

    fun stop() {
        AvatarSpeech.remove(this)
        dropGuard()
        ui.removeCallbacksAndMessages(null)
        val w = web ?: return
        web = null
        try {
            (w.parent as? ViewGroup)?.removeView(w)
            w.destroy()
        } catch (_: Throwable) {}
    }

    /** 3D nahi chala to purane tasveer wale Jarvi par laut aao */
    private fun fallBack() {
        val w = web
        web = null
        dropGuard()
        AvatarSpeech.remove(this)
        try {
            if (w != null) { (w.parent as? ViewGroup)?.removeView(w); w.destroy() }
        } catch (_: Throwable) {}
        front.visibility = View.VISIBLE
        back.visibility = View.VISIBLE
    }

    /**
     * Purani tasveer wale Jarvi ko chhupao. App ka design wala code (Skin) floating screen par aate hi use wapas dikha deta hai,
     * isliye sirf ek baar INVISIBLE karna kaafi nahi: har frame se pehle dekhte rehte hain ki wo phir se dikh to nahi raha.
     */
    private fun hidePng() {
        front.visibility = View.INVISIBLE
        back.visibility = View.INVISIBLE
        if (hideGuard != null) return
        val g = ViewTreeObserver.OnPreDrawListener {
            if (web != null) {
                if (front.visibility != View.INVISIBLE) front.visibility = View.INVISIBLE
                if (back.visibility != View.INVISIBLE) back.visibility = View.INVISIBLE
            }
            true
        }
        hideGuard = g
        box.viewTreeObserver.addOnPreDrawListener(g)
    }

    private fun dropGuard() {
        val g = hideGuard ?: return
        hideGuard = null
        try { box.viewTreeObserver.removeOnPreDrawListener(g) } catch (_: Throwable) {}
    }

    private fun js(code: String) {
        ui.post { try { web?.evaluateJavascript(code, null) } catch (_: Throwable) {} }
    }

    override fun onSpeaking(on: Boolean, text: String) {
        ui.post {
            ui.removeCallbacks(calmDown)
            if (!ready) return@post
            if (on) {
                js("window.avatar.setFps(30)")
                js("window.avatar.setEmotion('${Avatar3DLogic.emotionFor(text)}',7000)")
                if (Avatar3DLogic.isGreeting(text)) js("window.avatar.gesture('wave')")
                js("window.avatar.setSpeaking(true)")
                ui.postDelayed(calmDown, 60_000)
            } else {
                js("window.avatar.setSpeaking(false)")
                ui.postDelayed(calmDown, 2000)
            }
        }
    }

    inner class Bridge {
        @JavascriptInterface
        fun onStatus(msg: String) {
            ui.post {
                when {
                    msg == "ready" -> {
                        ready = true
                        js("window.avatar.setFraming('full')")
                        js("window.avatar.setFps(12)")
                    }
                    msg.startsWith("ERR:") -> fallBack()
                }
            }
        }
    }

    // ---------- page ko saaman dena (internet nahi) ----------
    private fun serve(req: WebResourceRequest): WebResourceResponse? {
        val uri = req.url
        if (uri.host != Avatar3DSlots.HOST) return notFound()
        val path = uri.path ?: return notFound()
        return try {
            val modelSlot = Avatar3DSlots.slotForModelPath(path)
            when {
                path.startsWith("/avatar3d/") && !path.contains("..") -> reply(mime(path), app.assets.open(path.removePrefix("/")))
                modelSlot != null -> {
                    val f = Avatar3DSlots.file(app, modelSlot)
                    val s: InputStream? = if (Avatar3DSlots.fileOk(f)) FileInputStream(f)
                    else Avatar3DSlots.defaultAsset(modelSlot)?.let { a -> try { app.assets.open(a) } catch (_: Exception) { null } }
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
}
