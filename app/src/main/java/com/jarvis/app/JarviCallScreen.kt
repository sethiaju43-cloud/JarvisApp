package com.jarvis.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

/**
 * Call protection: Android har aane wali call ke baare mein Jarvi se poochta hai (jab Jarvi "caller ID & spam app" ho).
 * Contacts: hamesha aane do. Anjaan: block-prefix (jaise 140 wale telemarketer) ya block-list mein ho to rok do, raat ko chup karo, warna aane do.
 * Kuch block ya chup ho to notification mein bata deti hai, taaki kuch chhupe nahi.
 */
class JarviCallScreen : CallScreeningService() {

    override fun onScreenCall(details: Call.Details) {
        val incoming = if (Build.VERSION.SDK_INT >= 29) details.callDirection == Call.Details.DIRECTION_INCOMING else true
        val number = details.handle?.schemeSpecificPart.orEmpty()
        if (!incoming || !Prefs.bool(this, "call_screen_on", false)) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }
        val canRead = ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val known = canRead && isKnown(number)
        val decision = try {
            CallRules.decide(
                number, known,
                CallRules.list(Prefs.str(this, "call_block_prefixes", "140")),
                CallRules.list(Prefs.str(this, "call_block_numbers", "")),
                Prefs.bool(this, "call_silence_night", false),
                canRead,
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            )
        } catch (e: Exception) {
            CallDecision.ALLOW
        }
        val resp = CallResponse.Builder()
        when (decision) {
            CallDecision.REJECT -> {
                resp.setDisallowCall(true).setRejectCall(true).setSkipNotification(true)
                note("Call block ho gayi", number)
            }
            CallDecision.SILENCE -> {
                if (Build.VERSION.SDK_INT >= 29) resp.setSilenceCall(true)
                note("Anjaan call chup karwayi (raat)", number)
            }
            CallDecision.ALLOW -> {}
        }
        respondToCall(details, resp.build())
    }

    private fun isKnown(number: String): Boolean {
        if (number.isEmpty()) return false
        return try {
            contentResolver.query(
                Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null
            )?.use { it.moveToFirst() } ?: false
        } catch (e: Exception) {
            false
        }
    }

    private fun note(title: String, number: String) {
        if (!Prefs.bool(this, "call_notify", true)) return
        try {
            val nm = getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel("jarvi_calls", "Jarvi call protection", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val open = PendingIntent.getActivity(
                this, 21, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(this, "jarvi_calls")
                .setSmallIcon(android.R.drawable.ic_menu_call)
                .setContentTitle(title)
                .setContentText(if (number.isEmpty()) "Number chhupa hua tha" else number)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            nm.notify((System.currentTimeMillis() % 100000).toInt() + 400, n)
        } catch (e: Exception) {
        }
    }
}
