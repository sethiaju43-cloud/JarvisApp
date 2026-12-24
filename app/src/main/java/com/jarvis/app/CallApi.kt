package com.jarvis.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

/** Call ko Android se seedha uthana / kaatna (screen par button dhoondhne ki zaroorat nahi). */
object CallApi {
    fun allowed(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED

    /** null = is raaste se nahi ho paya, purana (button wala) raasta aazmao */
    @Suppress("DEPRECATION")
    fun act(ctx: Context, kind: CallKind): String? {
        if (!allowed(ctx)) return null
        return try {
            val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            when (kind) {
                CallKind.ANSWER -> {
                    tm.acceptRingingCall()
                    "Call uthane ka signal bheja 📞"
                }
                CallKind.DECLINE -> if (Build.VERSION.SDK_INT >= 28 && tm.endCall()) "Call kaat di 📵" else null
            }
        } catch (e: Exception) {
            null
        }
    }
}
