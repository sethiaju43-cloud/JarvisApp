package com.jarvis.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * "Ghar pahunchte hi" (Yume se): phone chune hue Wi-Fi se judte hi Jarvi ek vakya waise chalati hai jaise tumne bola ho
 * ("Namaste, aaj ka mausam batao", "Gaana chalao"). Jawab notification mein aata hai aur (awaaz chalu ho to) bola jata hai.
 * Aadhe ghante mein sirf ek baar. Wi-Fi ka naam padhne ke liye location ki ijazat aur location ON chahiye (Android ka niyam).
 * Ye tab tak kaam karta hai jab tak Jarvis app ka process zinda hai (floating Jarvi ya koi service chalu ho to pakka).
 */
object WifiAutomation {
    private const val CHANNEL = "jarvi_wifi_auto"
    private var registered = false

    @Suppress("DEPRECATION")
    fun currentSsid(ctx: Context): String = try {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        WifiAutomationLogic.cleanSsid(wm.connectionInfo?.ssid)
    } catch (_: Exception) { "" }

    fun hasLocation(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Application.onCreate se ek baar; switch band ho to callback kuch nahi karta */
    fun start(ctx: Context) {
        if (registered) return
        registered = true
        val app = ctx.applicationContext
        try {
            val cm = app.getSystemService(ConnectivityManager::class.java)
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) { onWifi(app) }
                })
        } catch (_: Exception) { registered = false }
    }

    private fun onWifi(app: Context) {
        if (!Prefs.bool(app, "autowifi_on", false)) return
        Thread {
            try {
                Thread.sleep(4000)       // Wi-Fi ka naam jodne ke kuch second baad hi padha ja sakta hai
                val now = System.currentTimeMillis()
                val sentence = Prefs.str(app, "autowifi_sentence", "").trim()
                val ok = WifiAutomationLogic.shouldRun(
                    true, Prefs.str(app, "autowifi_ssid", ""), sentence, currentSsid(app), now, Prefs.str(app, "autowifi_last", "0").toLongOrNull() ?: 0L
                )
                if (!ok) return@Thread
                Prefs.setStr(app, "autowifi_last", now.toString())
                run(app, sentence)
            } catch (e: Throwable) { ErrorLog.record(app, "wifi_automation", e) }
        }.start()
    }

    /** vakya ko waise hi chalao jaise chat mein likha ho; jawab notification mein aur awaaz mein */
    fun run(ctx: Context, sentence: String) {
        val app = ctx.applicationContext
        Thread {
            try {
                ChatStore.append(app, sentence, true)
                val reply = Brain.askSmart(app, listOf(Pair("user", sentence)))
                val isError = Brain.lastReplyWasError
                if (!isError) ChatStore.append(app, reply, false)
                notify(app, sentence, reply)
                if (!isError && Prefs.speakReplies(app)) speak(app, reply)
            } catch (e: Throwable) { ErrorLog.record(app, "wifi_automation", e) }
        }.start()
    }

    @SuppressLint("MissingPermission")
    private fun notify(app: Context, sentence: String, reply: String) {
        try {
            val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Jarvi Wi-Fi kaam", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val n = NotificationCompat.Builder(app, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("🏠 " + sentence.take(60))
                .setContentText(reply.take(120))
                .setStyle(NotificationCompat.BigTextStyle().bigText(reply.take(600)))
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(app).notify(7600, n)
        } catch (e: Exception) { ErrorLog.record(app, "wifi_notify", e) }
    }

    private fun speak(app: Context, text: String) {
        val clean = text.replace(Regex("[\\p{So}\\p{Cs}\\u200d\\ufe0f]"), "").replace(Regex("\\s+"), " ").trim().take(500)
        if (clean.isEmpty()) return
        // Odia jawab aur files hain to nayi awaaz, warna phone wali
        if (OdiaVoiceLogic.isOdia(clean) && OdiaSpeaker.ready(app) && OdiaSpeaker.take(app, clean) {}) return
        var tts: TextToSpeech? = null
        tts = TextToSpeech(app) { st ->
            val t = tts
            if (st == TextToSpeech.SUCCESS && t != null) {
                try {
                    VoiceHelper.apply(app, t, clean)
                    t.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvi_wifi")
                } catch (e: Exception) { ErrorLog.record(app, "wifi_voice", e) }
            }
        }
        // bolne ke baad engine band karo (khud band hone ka intezaar nahi, 90 second kaafi)
        Handler(Looper.getMainLooper()).postDelayed({ try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {} }, 90_000)
    }

    /** switch ON karte waqt: location ki ijazat maango, aur naam/kaam khali ho to poochho */
    fun onEnabled(a: Activity) {
        if (!hasLocation(a)) ActivityCompat.requestPermissions(a, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 7301)
        if (Prefs.str(a, "autowifi_ssid", "").isBlank() || Prefs.str(a, "autowifi_sentence", "").isBlank()) showEditor(a)
    }

    fun showEditor(a: Activity) {
        val pad = (16 * a.resources.displayMetrics.density).toInt()
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(pad, pad / 2, pad, 0)
        val savedSsid = Prefs.str(a, "autowifi_ssid", "")
        val ssid = EditText(a)
        ssid.hint = "Wi-Fi ka naam (ghar wala)"
        ssid.setSingleLine(true)
        ssid.setText(if (savedSsid.isNotBlank()) savedSsid else currentSsid(a))
        val sentence = EditText(a)
        sentence.hint = "Kya kaam? jaise: Namaste, aaj ka mausam batao"
        sentence.minLines = 2
        sentence.gravity = Gravity.TOP
        sentence.setText(Prefs.str(a, "autowifi_sentence", ""))
        box.addView(ssid)
        box.addView(sentence)
        fun save() {
            Prefs.setStr(a, "autowifi_ssid", ssid.text.toString().trim().take(64))
            Prefs.setStr(a, "autowifi_sentence", sentence.text.toString().trim().take(300))
        }
        AlertDialog.Builder(a)
            .setTitle("🏠 Ghar pahunchte hi")
            .setView(box)
            .setPositiveButton("Save") { _, _ -> save(); UiKit.toast(a, "Save ho gaya") }
            .setNeutralButton("Abhi chalao") { _, _ ->
                save()
                val s = sentence.text.toString().trim()
                if (s.isNotEmpty()) { run(a, s); UiKit.toast(a, "Chal raha hai, jawab notification mein aayega") }
            }
            .setNegativeButton("Raho", null)
            .show()
    }
}
