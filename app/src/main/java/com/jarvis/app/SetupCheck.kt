package com.jarvis.app

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import java.util.Locale

/** Phone se poochho ki kaunsi ijazat mili hai (andaaza nahi). Kuch bhi bahar nahi bhejta */
object SetupCheck {
    fun report(ctx: Context): String {
        val app = ctx.applicationContext
        fun has(p: String) = app.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
        fun safe(block: () -> Boolean): Boolean = try {
            block()
        } catch (e: Exception) {
            false
        }
        val allow = "Settings → Apps → Jarvi → Permissions"
        val doors = listOf(
            SetupCheckLogic.Door("Screen padhna, button dabana", safe { JarvisAccessibilityService.instance != null }, "Settings → Accessibility → Jarvis ON"),
            SetupCheckLogic.Door("Bolkar baat (mic)", safe { has(Manifest.permission.RECORD_AUDIO) }, "$allow → Microphone"),
            SetupCheckLogic.Door("Aankh (camera)", safe { has(Manifest.permission.CAMERA) }, "$allow → Camera"),
            SetupCheckLogic.Door("Call lagana aur kaatna", safe { has(Manifest.permission.CALL_PHONE) && has(Manifest.permission.ANSWER_PHONE_CALLS) }, "$allow → Phone"),
            SetupCheckLogic.Door("Naam se contact dhoondhna", safe { has(Manifest.permission.READ_CONTACTS) }, "$allow → Contacts"),
            SetupCheckLogic.Door("SMS bhejna", safe { has(Manifest.permission.SEND_SMS) }, "$allow → SMS"),
            SetupCheckLogic.Door("Naye message padhna", safe {
                (Settings.Secure.getString(app.contentResolver, "enabled_notification_listeners") ?: "").contains(app.packageName)
            }, "Settings mein Notification access → Jarvi ON"),
            SetupCheckLogic.Door("Reminder dikhana", safe { app.getSystemService(NotificationManager::class.java).areNotificationsEnabled() }, "Settings → Apps → Jarvi → Notifications"),
            SetupCheckLogic.Door("Files dhoondhna", safe {
                if (android.os.Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else has(Manifest.permission.READ_EXTERNAL_STORAGE)
            }, "bolo \"meri resume file kahan hai\", screen khulegi"),
            SetupCheckLogic.Door("Screen par tairna", safe { Settings.canDrawOverlays(app) }, "Settings → Apps → Jarvi → Display over other apps"),
            SetupCheckLogic.Door("Brightness badalna", safe { Settings.System.canWrite(app) }, "Settings → Apps → Jarvi → Modify system settings")
        )
        val apps = try {
            app.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).size
        } catch (e: Exception) {
            0
        }
        val free = try {
            String.format(Locale.ENGLISH, "%.1f", StatFs(Environment.getDataDirectory().path).availableBytes / 1073741824.0)
        } catch (e: Exception) {
            "?"
        }
        return SetupCheckLogic.format(doors, apps, free)
    }
}
