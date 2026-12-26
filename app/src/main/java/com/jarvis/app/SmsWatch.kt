package com.jarvis.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.ContextCompat

/** SMS bhejne ke baad phone ka jawab suno. Ye intezaar nahi karvata: jawab aane par Toast dikhata hai */
object SmsWatch {

    fun create(ctx: Context, label: String, parts: Int): PendingIntent {
        val app = ctx.applicationContext
        val action = app.packageName + ".SMS_SENT." + System.nanoTime()
        val receiver = object : BroadcastReceiver() {
            private var left = parts
            private var done = false

            override fun onReceive(c: Context, i: Intent) {
                if (done) return
                val code = resultCode
                left--
                // lamba SMS: ek tukda fail hua to fail, warna aakhri tukde par "chala gaya"
                if (code == SmsResultLogic.OK && left > 0) return
                done = true
                val line = SmsResultLogic.line(label, code)
                if (code != SmsResultLogic.OK) ErrorLog.recordText(app, "sms-fail", line)
                Toast.makeText(app, line, Toast.LENGTH_LONG).show()
            }
        }
        ContextCompat.registerReceiver(app, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                app.unregisterReceiver(receiver)
            } catch (e: Exception) {
            }
        }, 60000L)
        return PendingIntent.getBroadcast(app, 0, Intent(action).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
    }
}
