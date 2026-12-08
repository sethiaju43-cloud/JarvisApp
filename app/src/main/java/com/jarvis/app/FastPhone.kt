package com.jarvis.app

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import java.util.Locale

/*
 * Fast Phone: "hotspot on karo", "wifi band", "bluetooth chalu hai kya", "brightness 50" jaise kaam
 * AI ke bina, seedha. Pehle phone ki asli halat padhta hai (pehle se ON ho to kuch nahi dabata),
 * phir seedha setting badalta hai (jahan allowed), warna Quick Settings ka tile dabata hai,
 * aur kaam ke baad dobara check karta hai ki sach mein hua ya nahi. Tile na mile to ErrorLog mein likhta hai.
 */
object FastPhone {

    fun handle(ctx: Context, text: String): String? {
        val cmd = FastPhoneLogic.parse(text) ?: return null
        val app = ctx.applicationContext
        if (Looper.myLooper() == Looper.getMainLooper()) {
            var out: String? = null
            val th = Thread { out = doRun(app, cmd) }
            th.start()
            th.join(12000)
            return out ?: "Kar rahi hun, thoda ruko."
        }
        return doRun(app, cmd)
    }

    /** AI tool brain se: setting ka naam (hotspot, wifi...) aur on/off */
    fun applySetting(ctx: Context, setting: String, on: Boolean): String {
        val t = FastPhoneLogic.targetByKey(setting) ?: return "Ye setting mujhe nahi aati."
        return doRun(ctx.applicationContext, FastCmd(t, if (on) FastAction.ON else FastAction.OFF))
    }

    fun applyBrightness(ctx: Context, percent: Int): String =
        doRun(ctx.applicationContext, FastCmd(FastTarget.BRIGHTNESS, FastAction.SET, percent.coerceIn(1, 100)))

    private fun doRun(ctx: Context, cmd: FastCmd): String {
        val t0 = System.currentTimeMillis()
        return try {
            val msg = execute(ctx, cmd)
            msg + " (" + String.format(Locale.ENGLISH, "%.1f", (System.currentTimeMillis() - t0) / 1000.0) + " sec)"
        } catch (e: Exception) {
            ErrorLog.record(ctx, "fast-" + cmd.target.name, e)
            "Ye kaam karte waqt dikkat aayi 😕 'error batao' bolo."
        }
    }

    private fun word(on: Boolean): String = if (on) "ON" else "OFF"

    private fun execute(ctx: Context, cmd: FastCmd): String {
        val t = cmd.target
        if (cmd.action == FastAction.STATUS) return status(ctx, t)
        if (t == FastTarget.BRIGHTNESS) return brightness(ctx, cmd)
        val want = cmd.action == FastAction.ON
        val cur = readState(ctx, t)
        if (cur == want) return t.label + " pehle se " + word(want) + " hai 👍"
        val d = direct(ctx, t, want)
        if (d != null) return d
        return viaTile(ctx, t, want)
    }

    // ---------------- halat padhna ----------------

    @Suppress("DEPRECATION")
    fun readState(ctx: Context, t: FastTarget): Boolean? = try {
        val cr = ctx.contentResolver
        when (t) {
            FastTarget.WIFI -> (ctx.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
            FastTarget.BLUETOOTH -> BluetoothAdapter.getDefaultAdapter()?.isEnabled
            FastTarget.AIRPLANE -> Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
            FastTarget.MOBILE_DATA -> {
                val v = Settings.Global.getInt(cr, "mobile_data", -1)
                if (v < 0) null else v == 1
            }
            FastTarget.DND -> {
                val f = (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).currentInterruptionFilter
                if (f == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) null else f != NotificationManager.INTERRUPTION_FILTER_ALL
            }
            FastTarget.ROTATION -> {
                val v = Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, -1)
                if (v < 0) null else v == 1
            }
            FastTarget.LOCATION ->
                if (Build.VERSION.SDK_INT >= 28) (ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isLocationEnabled else null
            FastTarget.NFC -> NfcAdapter.getDefaultAdapter(ctx)?.isEnabled
            FastTarget.BATTERY_SAVER -> (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
            FastTarget.HOTSPOT -> {
                val wm = ctx.getSystemService(Context.WIFI_SERVICE) as WifiManager
                wm.javaClass.getDeclaredMethod("isWifiApEnabled").invoke(wm) as? Boolean
            }
            FastTarget.BRIGHTNESS -> null
        }
    } catch (e: Throwable) {
        null
    }

    private fun status(ctx: Context, t: FastTarget): String {
        if (t == FastTarget.BRIGHTNESS) {
            return try {
                val p = FastPhoneLogic.percentFrom255(Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128))
                "Brightness abhi lagbhag $p% hai"
            } catch (e: Exception) {
                "Brightness pata nahi chal paayi"
            }
        }
        val s = readState(ctx, t) ?: return t.label + " ki halat main seedha nahi padh paati. 'ON karo' bolo, main tile se check kar lungi."
        return t.label + " abhi " + word(s) + " hai"
    }

    // ---------------- seedha badalna (jahan Android allow karta hai) ----------------

    private fun direct(ctx: Context, t: FastTarget, want: Boolean): String? {
        if (t == FastTarget.DND) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (!nm.isNotificationPolicyAccessGranted) return null
            nm.setInterruptionFilter(if (want) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
            return "✅ " + t.label + " " + word(want)
        }
        if (t == FastTarget.ROTATION) {
            if (!Settings.System.canWrite(ctx)) return null
            Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (want) 1 else 0)
            return "✅ " + t.label + " " + word(want)
        }
        return null
    }

    private fun brightness(ctx: Context, cmd: FastCmd): String {
        if (!Settings.System.canWrite(ctx)) {
            try {
                val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            } catch (e: Exception) {
                ErrorLog.record(ctx, "fast-brightness-perm", e)
            }
            return "Brightness badalne ke liye ek baar 'Modify system settings' allow karna padega. Page khol diya 👆 Jarvis ko ON karo, phir dobara bolo."
        }
        val cr = ctx.contentResolver
        val cur = FastPhoneLogic.percentFrom255(Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128))
        val next = FastPhoneLogic.nextBrightness(cur, cmd.action, cmd.level)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, FastPhoneLogic.percentTo255(next))
        return "✅ Brightness $cur% se $next% kar di"
    }

    // ---------------- Quick Settings tile ----------------

    private fun waitTile(svc: JarvisAccessibilityService, t: FastTarget, maxMs: Long): JarvisAccessibilityService.TileHit? {
        val end = System.currentTimeMillis() + maxMs
        while (System.currentTimeMillis() < end) {
            val h = svc.findTile(t.tiles)
            if (h != null) return h
            Thread.sleep(150)
        }
        return null
    }

    /** true = ho gaya, false = nahi hua, null = pakka pata nahi */
    private fun waitState(ctx: Context, svc: JarvisAccessibilityService, t: FastTarget, want: Boolean, maxMs: Long): Boolean? {
        val end = System.currentTimeMillis() + maxMs
        var sawAny = false
        while (System.currentTimeMillis() < end) {
            val s = readState(ctx, t) ?: svc.findTile(t.tiles)?.on
            if (s != null) {
                sawAny = true
                if (s == want) return true
            }
            Thread.sleep(200)
        }
        return if (sawAny) false else null
    }

    private fun closeShade(svc: JarvisAccessibilityService, t: FastTarget) {
        try {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            Thread.sleep(300)
            if (svc.findTile(t.tiles) != null) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                Thread.sleep(200)
            }
        } catch (e: Exception) {
        }
    }

    private fun viaTile(ctx: Context, t: FastTarget, want: Boolean): String {
        val svc = JarvisAccessibilityService.instance
            ?: return "Accessibility band hai, isliye " + t.label + " ka tile nahi daba sakti. Settings → Accessibility → Jarvis ON karo."
        CommandHandler.petHidden(true)
        try {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            val hit = waitTile(svc, t, 2500)
            if (hit == null) {
                ErrorLog.recordText(ctx, "fast-miss-" + t.name, "tile nahi mila. screen: " + svc.readScreenText().replace("\n", " | ").take(200))
                closeShade(svc, t)
                return t.label + " ka tile nahi mila 😕 'error batao' bolo, wahan likha hoga screen par kya tha. Wo mujhe (Claude ko) bhej do."
            }
            if (hit.on != null && hit.on == want) {
                closeShade(svc, t)
                return t.label + " pehle se " + word(want) + " hai 👍"
            }
            if (!svc.clickTile(t.tiles)) {
                ErrorLog.recordText(ctx, "fast-click-" + t.name, "tile mila par click nahi hua: " + hit.label)
                closeShade(svc, t)
                return t.label + " ka tile mila par dab nahi paaya 😕"
            }
            val ok = waitState(ctx, svc, t, want, 2000)
            closeShade(svc, t)
            return when (ok) {
                true -> "✅ " + t.label + " " + word(want)
                false -> {
                    ErrorLog.recordText(ctx, "fast-nochange-" + t.name, "tile dabaya par " + word(want) + " nahi hua")
                    "⚠️ Tile dabaya par " + t.label + " " + word(want) + " nahi hua. 'error batao' dekho."
                }
                null -> "Tile daba diya par pakka pata nahi chal raha ki " + t.label + " " + word(want) + " hua ya nahi 🤔"
            }
        } catch (e: Exception) {
            ErrorLog.record(ctx, "fast-tile-" + t.name, e)
            return "Tile dabate waqt dikkat aayi 😕"
        } finally {
            CommandHandler.petHidden(false)
        }
    }
}
