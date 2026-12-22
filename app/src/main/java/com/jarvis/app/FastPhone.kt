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

    private class Undo(val target: FastTarget, val percent: Int, val on: Boolean?, val at: Long)

    @Volatile
    private var lastUndo: Undo? = null

    @Volatile
    private var lastTarget: FastTarget? = null

    @Volatile
    private var lastTargetAt = 0L

    private fun currentPercent(ctx: Context, t: FastTarget): Int? = try {
        if (t == FastTarget.BRIGHTNESS) {
            FastPhoneLogic.percentFrom255(Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128))
        } else if (t == FastTarget.VOLUME) {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
            if (max > 0) am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100 / max else null
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }

    /** Badalne se pehle halat yaad rakho ("pehle jaisa karo" aur "4% kar do" ke liye) */
    private fun rememberBefore(ctx: Context, cmd: FastCmd) {
        val t = cmd.target
        if (t == FastTarget.TORCH) return
        try {
            val pct = currentPercent(ctx, t)
            val on = if (pct == null) (readState(ctx, t) ?: (cmd.action == FastAction.OFF)) else null
            lastUndo = Undo(t, pct ?: -1, on, System.currentTimeMillis())
            if (t == FastTarget.BRIGHTNESS || t == FastTarget.VOLUME) {
                lastTarget = t
                lastTargetAt = System.currentTimeMillis()
            }
        } catch (e: Exception) {
        }
    }

    private fun undoCmd(): FastCmd? {
        val u = lastUndo ?: return null
        if (System.currentTimeMillis() - u.at > 15 * 60 * 1000L) return null
        lastUndo = null
        if (u.percent >= 0) return FastCmd(u.target, FastAction.SET, u.percent)
        val on = u.on ?: return null
        return FastCmd(u.target, if (on) FastAction.ON else FastAction.OFF)
    }

    fun handle(ctx: Context, text: String): String? {
        var parsed = FastPhoneLogic.parse(text)
        if (parsed == null && FastPhoneLogic.isUndo(text)) {
            parsed = undoCmd() ?: return "Pehle jaisa karne ke liye koi pichli setting yaad nahi 😕 (ya 15 minute se zyada ho gaye)"
        }
        if (parsed == null) {
            val n = FastPhoneLogic.numberOnly(text)
            val lt = lastTarget
            if (n != null && lt != null && System.currentTimeMillis() - lastTargetAt < 10 * 60 * 1000L) {
                parsed = FastCmd(lt, FastAction.SET, n)
            }
        }
        val cmd: FastCmd = parsed ?: return null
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

    // Settings page ka raasta kisi setting ke liye abhi fail hua ho to kuch der seedha tile (har baar dobara page try nahi)
    private fun pageFailKey(t: FastTarget): String = "pagefail_" + t.name

    private fun pageRecentlyFailed(ctx: Context, t: FastTarget): Boolean {
        val at = try { Prefs.str(ctx, pageFailKey(t), "0").toLongOrNull() ?: 0L } catch (e: Exception) { 0L }
        return at > 0L && System.currentTimeMillis() - at < 30 * 60 * 1000L
    }

    private fun markPage(ctx: Context, t: FastTarget, ok: Boolean) {
        try {
            Prefs.setStr(ctx, pageFailKey(t), if (ok) "0" else System.currentTimeMillis().toString())
        } catch (e: Exception) {
        }
    }

    private fun word(on: Boolean): String = if (on) "ON" else "OFF"

    private fun execute(ctx: Context, cmd: FastCmd): String {
        val t = cmd.target
        if (cmd.action == FastAction.STATUS) return status(ctx, t)
        rememberBefore(ctx, cmd)
        if (t == FastTarget.BRIGHTNESS) return brightness(ctx, cmd)
        if (t == FastTarget.TORCH) return PhoneActions.interpret(ctx, if (cmd.action == FastAction.OFF) "ACTION: FLASH OFF" else "ACTION: FLASH ON")
        if (t == FastTarget.VOLUME) return volume(ctx, cmd)
        val want = cmd.action == FastAction.ON
        val cur = readState(ctx, t)
        if (cur == want) return t.label + " pehle se " + word(want) + " hai 👍"
        val d = direct(ctx, t, want)
        if (d != null) return d
        // 1) Settings ka sahi page kholkar switch dabana (Maya jaisa), 2) na ho paye to Quick Settings tile
        val spec = FastPhoneLogic.specFor(t)
        if (spec != null && !pageRecentlyFailed(ctx, t)) {
            val r = viaSettingsPage(ctx, t, want, spec)
            if (r != null) { markPage(ctx, t, true); return r }
            markPage(ctx, t, false)
        }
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
            FastTarget.DARK_MODE ->
                (ctx.applicationContext.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
            FastTarget.BRIGHTNESS, FastTarget.TORCH, FastTarget.VOLUME -> null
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
        if (t == FastTarget.VOLUME) {
            return try {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                val max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                val cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                "Volume abhi lagbhag " + (if (max > 0) cur * 100 / max else 0) + "% hai"
            } catch (e: Exception) {
                "Volume pata nahi chal paayi"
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
            if (!Settings.System.canWrite(ctx)) return askWriteSettings(ctx, "Auto-rotate")
            Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (want) 1 else 0)
            return "✅ " + t.label + " " + word(want)
        }
        return null
    }

    private fun brightness(ctx: Context, cmd: FastCmd): String {
        if (!Settings.System.canWrite(ctx)) return askWriteSettings(ctx, "Brightness")
        val cr = ctx.contentResolver
        val cur = FastPhoneLogic.percentFrom255(Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128))
        val next = FastPhoneLogic.nextBrightness(cur, cmd.action, cmd.level)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, FastPhoneLogic.percentTo255(next))
        return "✅ Brightness $cur% se $next% kar di"
    }

    private fun askWriteSettings(ctx: Context, what: String): String {
        try {
            val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        } catch (e: Exception) {
            ErrorLog.record(ctx, "fast-write-perm", e)
        }
        return what + " badalne ke liye ek baar 'Modify system settings' allow karna padega. Page khol diya 👆 Jarvis ko ON karo, phir dobara bolo."
    }

    private fun volume(ctx: Context, cmd: FastCmd): String {
        val arg = when (cmd.action) {
            FastAction.SET -> cmd.level.coerceIn(0, 100).toString()
            FastAction.UP -> "UP"
            FastAction.DOWN -> "DOWN"
            FastAction.OFF -> "MUTE"
            else -> "MAX"
        }
        return PhoneActions.interpret(ctx, "ACTION: VOLUME " + arg)
    }

    // ---------------- Settings page ka switch (Maya ka tareeka) ----------------

    private fun launchSettings(svc: JarvisAccessibilityService, action: String): Boolean {
        return try {
            val i = if (action.startsWith("component:")) {
                val c = action.removePrefix("component:").split("/")
                Intent().setClassName(c[0], c[1])
            } else {
                Intent(action)
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            svc.startActivity(i)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun backN(svc: JarvisAccessibilityService, n: Int) {
        try {
            for (i in 0 until n) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                Thread.sleep(350)
            }
        } catch (e: Exception) {
        }
    }

    private fun waitScreenHas(svc: JarvisAccessibilityService, labels: List<String>, maxMs: Long): Boolean {
        val end = System.currentTimeMillis() + maxMs
        while (System.currentTimeMillis() < end) {
            val t = svc.readScreenText().lowercase().replace('\u2011', '-').replace('\u2010', '-')
            if (labels.any { t.contains(it) }) return true
            Thread.sleep(150)
        }
        return false
    }

    private fun pollSwitch(svc: JarvisAccessibilityService, labels: List<String>, maxMs: Long): JarvisAccessibilityService.SwitchHit? {
        val end = System.currentTimeMillis() + maxMs
        var last: JarvisAccessibilityService.SwitchHit? = null
        while (System.currentTimeMillis() < end) {
            val h = svc.findSwitch(labels)
            if (h != null) {
                last = h
                if (h.hasSwitch) return h
            }
            Thread.sleep(150)
        }
        return last
    }

    private fun waitSwitch(ctx: Context, svc: JarvisAccessibilityService, t: FastTarget, labels: List<String>, want: Boolean, maxMs: Long): Boolean? {
        val end = System.currentTimeMillis() + maxMs
        var sawAny = false
        while (System.currentTimeMillis() < end) {
            val s = readState(ctx, t) ?: svc.findSwitch(labels)?.checked
            if (s != null) {
                sawAny = true
                if (s == want) return true
            }
            Thread.sleep(200)
        }
        return if (sawAny) false else null
    }

    /**
     * Settings ka sahi page/panel kholo, wahan us setting ka switch dhundo, dabao, dobara check karo, wapas aao.
     * null = ye raasta nahi chala (page/switch nahi mila): tab Quick Settings tile ka raasta try hoga.
     */
    @Volatile
    private var settingsRetryable = false

    private fun viaSettingsPage(ctx: Context, t: FastTarget, want: Boolean, spec: SettingSpec): String? {
        val t0 = System.currentTimeMillis()
        var r = settingsOnce(ctx, t, want, spec)
        if (r == null && settingsRetryable) {
            Thread.sleep(500)
            r = settingsOnce(ctx, t, want, spec)
        }
        val ms = System.currentTimeMillis() - t0
        if (ms > 6000L) ErrorLog.recordText(ctx, "fast-slow-" + t.name, "settings route " + ms + " ms")
        return r
    }

    private fun settingsOnce(ctx: Context, t: FastTarget, want: Boolean, spec: SettingSpec): String? {
        val svc = JarvisAccessibilityService.instance ?: return null
        settingsRetryable = false
        CommandHandler.petHidden(true)
        var depth = 0
        try {
            var opened = false
            for (a in spec.intents) {
                if (!launchSettings(svc, a)) continue
                if (waitScreenHas(svc, spec.labels, 2500L)) {
                    opened = true
                    break
                }
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                Thread.sleep(350)
            }
            if (!opened) {
                settingsRetryable = true
                ErrorLog.recordText(ctx, "fast-page-" + t.name, "settings page nahi khula ya label nahi dikha. screen: " + svc.readScreenText().lineSequence().joinToString(" | ").take(200))
                return null
            }
            var hit = pollSwitch(svc, spec.labels, 1300L)
            while ((hit == null || !hit.hasSwitch) && depth < 2) {
                if (!svc.clickRow(spec.labels)) break
                depth++
                Thread.sleep(600)
                hit = pollSwitch(svc, spec.labels, 1300L)
            }
            if (hit == null || !hit.hasSwitch) {
                settingsRetryable = (hit == null)
                ErrorLog.recordText(ctx, "fast-switch-" + t.name, "switch nahi mila. screen: " + svc.readScreenText().replace("\n", " | ").take(200))
                backN(svc, depth + 1)
                return null
            }
            if (hit.checked == want) {
                backN(svc, depth + 1)
                return t.label + " pehle se " + word(want) + " hai 👍"
            }
            if (!svc.clickSwitch(spec.labels)) {
                ErrorLog.recordText(ctx, "fast-click-page-" + t.name, "switch mila (checked=" + hit.checked + ") par dab nahi paaya. screen: " + svc.readScreenText().replace("\n", " | ").take(200))
                backN(svc, depth + 1)
                return null
            }
            val ok = waitSwitch(ctx, svc, t, spec.labels, want, 2200L)
            backN(svc, depth + 1)
            return when (ok) {
                true -> "✅ " + t.label + " " + word(want)
                false -> {
                    ErrorLog.recordText(ctx, "fast-nochange-" + t.name, "switch dabaya par " + word(want) + " nahi hua")
                    "⚠️ Switch dabaya par " + t.label + " " + word(want) + " nahi hua. 'error batao' dekho."
                }
                null -> "Switch daba diya par pakka pata nahi chal raha ki " + t.label + " " + word(want) + " hua ya nahi 🤔"
            }
        } catch (e: Exception) {
            ErrorLog.record(ctx, "fast-page-" + t.name, e)
            backN(svc, depth + 1)
            return null
        } finally {
            CommandHandler.petHidden(false)
        }
    }

    // ---------------- Quick Settings tile (pages swipe karke) ----------------

    private fun pageKey(t: FastTarget): String = "tile_off_" + t.name

    // Quick Settings abhi kis page par hai (page 0 se kitne swipe door), band karne se pehle wapas laane ke liye
    @Volatile
    private var lastPos = 0

    private fun rememberPage(ctx: Context, t: FastTarget, page: Int) {
        try {
            Prefs.setStr(ctx, pageKey(t), page.toString())
        } catch (e: Exception) {
        }
    }

    private fun waitTile(svc: JarvisAccessibilityService, t: FastTarget, maxMs: Long): JarvisAccessibilityService.TileHit? {
        val end = System.currentTimeMillis() + maxMs
        while (System.currentTimeMillis() < end) {
            val h = svc.findTile(t.tiles)
            if (h != null) return h
            Thread.sleep(150)
        }
        return null
    }

    private fun waitAnyTile(svc: JarvisAccessibilityService) {
        val end = System.currentTimeMillis() + 2500L
        while (System.currentTimeMillis() < end) {
            if (PhoneScanLogic.matchTiles(svc.readScreenText()).isNotEmpty()) return
            Thread.sleep(150)
        }
    }

    /**
     * Quick Settings khuli ho tab tile dhundo. Pehle yaad rakha hua page, phir 1, 2 page aage, phir pichhe.
     * Mile to us page ka number yaad rakho. Aakhir mein page 0 par wapas aa jao.
     */
    private fun findTileAcrossPages(ctx: Context, svc: JarvisAccessibilityService, t: FastTarget): JarvisAccessibilityService.TileHit? {
        val remembered = (Prefs.str(ctx, pageKey(t), "0").toIntOrNull() ?: 0).coerceIn(-3, 3)
        val order = ArrayList<Int>()
        order.add(remembered)
        for (o in listOf(0, 1, 2, -1, -2)) if (o !in order) order.add(o)
        var pos = 0
        var first = true
        for (off in order) {
            while (pos < off) {
                svc.swipeTilesPage(true)
                pos++
                Thread.sleep(400)
            }
            while (pos > off) {
                svc.swipeTilesPage(false)
                pos--
                Thread.sleep(400)
            }
            lastPos = pos
            val h = waitTile(svc, t, if (first) 1800L else 700L)
            first = false
            if (h != null) {
                rememberPage(ctx, t, off)
                return h
            }
        }
        return null
    }

    /** Saare Quick Settings pages (max 3) dekhkar batao kaunsa tile kis page par hai. Kuch dabata nahi. */
    fun mapTiles(ctx: Context, svc: JarvisAccessibilityService): Map<FastTarget, Pair<Int, JarvisAccessibilityService.TileHit>> {
        val found = LinkedHashMap<FastTarget, Pair<Int, JarvisAccessibilityService.TileHit>>()
        waitAnyTile(svc)
        var page = 0
        while (true) {
            for (t in FastTarget.values()) {
                if (t.tiles.isEmpty() || found.containsKey(t)) continue
                val h = svc.findTile(t.tiles)
                if (h != null) {
                    found[t] = Pair(page, h)
                    rememberPage(ctx, t, page)
                }
            }
            if (page >= 2) break
            svc.swipeTilesPage(true)
            Thread.sleep(500)
            page++
        }
        for (i in 0 until page) {
            svc.swipeTilesPage(false)
            Thread.sleep(350)
        }
        return found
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
            // Pehle page 0 par laao (agle baar Quick Settings wahin se khule), phir band karo
            var p = lastPos
            lastPos = 0
            while (p > 0) {
                svc.swipeTilesPage(false)
                p--
                Thread.sleep(300)
            }
            while (p < 0) {
                svc.swipeTilesPage(true)
                p++
                Thread.sleep(300)
            }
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
            waitAnyTile(svc)
            val hit = findTileAcrossPages(ctx, svc, t)
            if (hit == null) {
                ErrorLog.recordText(ctx, "fast-miss-" + t.name, "tile kisi page par nahi mila. screen: " + svc.readScreenText().replace("\n", " | ").take(200))
                closeShade(svc, t)
                return t.label + " ka tile saare pages dekhne par bhi nahi mila 😕 'self test' bolo aur uska text mujhe (Claude ko) bhej do."
            }
            if (hit.on != null && hit.on == want) {
                closeShade(svc, t)
                return t.label + " pehle se " + word(want) + " hai 👍"
            }
            val clicked = svc.clickTile(t.tiles)
            var ok: Boolean? = null
            if (clicked) ok = waitState(ctx, svc, t, want, 1800)
            val canVerify = readState(ctx, t) != null || hit.on != null
            if (!clicked || (ok != true && canVerify)) {
                // ACTION_CLICK kaam na kare to seedha ungli se tile par tap
                val c = svc.tileCenter(t.tiles)
                if (c != null) {
                    svc.tapAt(c.first, c.second)
                    ok = waitState(ctx, svc, t, want, 2000)
                } else if (!clicked) {
                    ErrorLog.recordText(ctx, "fast-click-" + t.name, "tile mila par dab nahi paaya: " + hit.label)
                    closeShade(svc, t)
                    return t.label + " ka tile mila par dab nahi paaya 😕"
                }
            }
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
