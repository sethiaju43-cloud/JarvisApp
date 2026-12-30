package com.jarvis.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

/** "call uthao" / "call kaato": bina AI ke, turant. Sirf poora vakya match hota hai. */
object CallControl {
    private val answer = setOf(
        "call uthao", "call utha lo", "phone uthao", "phone utha lo", "call receive karo", "answer call"
    )
    private val end = setOf(
        "call kaato", "call kato", "call kaat do", "call kat do", "phone kaato", "phone kaat do",
        "call band karo", "end call", "reject call"
    )

    @Suppress("DEPRECATION")
    fun handle(ctx: Context, raw: String): String? {
        val t = raw.lowercase().replace(Regex("[^a-z ]"), " ").trim()
            .replace(Regex(" +"), " ").removePrefix("jarvis ").removePrefix("jarvi ")
        val pick = t in answer
        if (!pick && t !in end) return null
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ANSWER_PHONE_CALLS)
            != PackageManager.PERMISSION_GRANTED
        ) return "Phone permission chahiye: Settings > Apps > Jarvis > Permissions > Phone > Allow 😕"
        return try {
            val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            if (pick) {
                tm.acceptRingingCall()
                "Call uthane ka signal bheja 📞"
            } else if (Build.VERSION.SDK_INT >= 28) {
                if (tm.endCall()) "Call kaat di 📵" else "Koi call kaat nahi payi 😕"
            } else {
                "Is Android version par call kaatna nahi ho sakta 😕"
            }
        } catch (e: Exception) {
            "Call control nahi ho paya 😕"
        }
    }
}
