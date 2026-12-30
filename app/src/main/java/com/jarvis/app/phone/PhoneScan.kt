package com.jarvis.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Phone Scan (bina AI/API ke, sab phone ke andar):
 *  "phone scan"       -> phone ki halat, kaunse settings pages/tiles mile, Jarvis ka setup
 *  "virus check"      -> shak ki nishaniyan (ASLI ANTIVIRUS NAHI, sirf suspicious signs)
 *  "tum aur behtar kaise ho sakti ho" -> sudhaar ki list
 *  "meri galti"       -> setup mein user se kya chhoot gaya
 *  "error batao"      -> Jarvis ke pichle errors
 * Ye sirf padhta hai. Koi setting badalta nahi.
 */
object PhoneScan {

    fun handle(ctx: Context, text: String): String? {
        val app = ctx.applicationContext
        ErrorLog.install(app)
        val cmd = PhoneScanLogic.parse(text) ?: return null
        return try {
            when (cmd) {
                ScanCmd.SCAN -> deviceScan(app)
                ScanCmd.SECURITY -> securityScan(app)
                ScanCmd.IMPROVE -> improveReport(app)
                ScanCmd.SETUP -> setupReport(app)
                ScanCmd.ERRORS -> errorsReport(app)
                ScanCmd.SELFTEST -> SelfTest.run(app)
                ScanCmd.CLEAR_ERRORS -> {
                    ErrorLog.clear(app)
                    "Error log saaf kar diya 🧹"
                }
            }
        } catch (e: Exception) {
            ErrorLog.record(app, "phonescan", e)
            "Scan chalate waqt dikkat aayi 😕 'error batao' bolo, wahan likha milega."
        }
    }

    private fun has(ctx: Context, perm: String): Boolean =
        ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    private fun a11yOn(): Boolean = JarvisAccessibilityService.instance != null

    private fun listenerOn(ctx: Context): Boolean = try {
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    } catch (e: Exception) {
        false
    }

    private fun batteryOptIgnored(ctx: Context): Boolean = try {
        (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)
    } catch (e: Exception) {
        false
    }

    private fun sysProp(key: String): String = try {
        val c = Class.forName("android.os.SystemProperties")
        (c.getMethod("get", String::class.java).invoke(null, key) as? String) ?: ""
    } catch (e: Throwable) {
        ""
    }

    private fun gb(bytes: Long): String = String.format(Locale.ENGLISH, "%.1f GB", bytes / 1073741824.0)

    // ---------------- phone scan ----------------

    private fun pageIntents(): List<Pair<String, List<Intent>>> {
        val list = ArrayList<Pair<String, List<Intent>>>()
        list.add("Wi-Fi" to listOf(Intent(Settings.ACTION_WIFI_SETTINGS)))
        list.add("Bluetooth" to listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
        list.add(
            "Hotspot" to listOf(
                Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings"),
                Intent().setClassName("com.android.settings", "com.android.settings.Settings\$TetherSettingsActivity")
            )
        )
        list.add("Airplane mode" to listOf(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)))
        list.add("Mobile data" to listOf(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)))
        list.add("NFC" to listOf(Intent(Settings.ACTION_NFC_SETTINGS)))
        list.add("Display" to listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS)))
        list.add("Sound" to listOf(Intent(Settings.ACTION_SOUND_SETTINGS)))
        list.add("Location" to listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
        list.add("Battery saver" to listOf(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)))
        list.add("DND access" to listOf(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)))
        if (Build.VERSION.SDK_INT >= 29) {
            list.add("Internet panel" to listOf(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)))
        }
        return list
    }

    private fun resolvePages(ctx: Context): Map<String, Boolean> {
        val pm = ctx.packageManager
        val out = LinkedHashMap<String, Boolean>()
        for ((label, intents) in pageIntents()) {
            out[label] = intents.any {
                try {
                    pm.resolveActivity(it, 0) != null
                } catch (e: Exception) {
                    false
                }
            }
        }
        return out
    }

    /** Quick settings kholo, dikhe hue tiles ginke band karo. Null = nahi ho paya (note ke saath) */
    private fun tileScan(ctx: Context): Pair<List<String>?, String> {
        val svc = JarvisAccessibilityService.instance
            ?: return Pair(null, "Accessibility band hai, isliye tiles nahi dekhe")
        if (Looper.myLooper() == Looper.getMainLooper()) return Pair(null, "tiles abhi nahi dekhe (main thread)")
        CommandHandler.petHidden(true)
        try {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            Thread.sleep(1300)
            val found = PhoneScanLogic.matchTiles(svc.readScreenText())
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            Thread.sleep(400)
            if (PhoneScanLogic.matchTiles(svc.readScreenText()).size >= 2) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            }
            return Pair(found, "")
        } catch (e: Exception) {
            ErrorLog.record(ctx, "tilescan", e)
            return Pair(null, "tiles dekhte waqt dikkat aayi")
        } finally {
            CommandHandler.petHidden(false)
        }
    }

    private fun batteryLine(ctx: Context): String {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return "Battery: pata nahi"
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
        return "Battery: " + (if (pct >= 0) "$pct%" else "?") + (if (plugged) " (charging)" else "")
    }

    private fun deviceScan(ctx: Context): String {
        val sb = StringBuilder("📱 Phone Scan\n")
        val rom = when {
            sysProp("ro.mi.os.version.name").isNotBlank() -> "HyperOS " + sysProp("ro.mi.os.version.name")
            sysProp("ro.miui.ui.version.name").isNotBlank() -> "MIUI " + sysProp("ro.miui.ui.version.name")
            else -> "ROM pata nahi"
        }
        sb.append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append(" · Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")")
            .append("\n").append(rom).append("\n")

        try {
            val mi = ActivityManager.MemoryInfo()
            (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
            val st = StatFs(Environment.getDataDirectory().path)
            sb.append("RAM ").append(gb(mi.totalMem)).append(" (khaali ").append(gb(mi.availMem)).append(") · Storage khaali ")
                .append(gb(st.availableBlocksLong * st.blockSizeLong)).append("\n")
        } catch (e: Exception) {
            ErrorLog.record(ctx, "scan-mem", e)
        }
        sb.append(batteryLine(ctx)).append("\n")

        val pages = resolvePages(ctx)
        val okPages = pages.filter { it.value }.keys
        val badPages = pages.filter { !it.value }.keys
        sb.append("\n⚙️ Seedhe khulne wale settings pages:\n")
        sb.append(if (okPages.isEmpty()) "koi nahi mila" else okPages.joinToString(", ")).append("\n")
        if (badPages.isNotEmpty()) sb.append("❌ Nahi mile: ").append(badPages.joinToString(", ")).append("\n")

        val tiles = tileScan(ctx)
        sb.append("\n🔲 Quick settings tiles:\n")
        val tl = tiles.first
        if (tl == null) {
            sb.append(tiles.second).append("\n")
        } else {
            sb.append("Mile: ").append(if (tl.isEmpty()) "koi nahi" else tl.joinToString(", ")).append("\n")
            val missing = PhoneScanLogic.TILE_NAMES.filter { it !in tl }
            if (missing.isNotEmpty()) sb.append("Dikhe nahi (doosre page par ya naam alag ho sakta): ").append(missing.joinToString(", ")).append("\n")
        }

        val issues = setupIssues(ctx)
        sb.append("\n🤖 Jarvis setup: ")
        sb.append(if (issues.isEmpty()) "sab theek ✅" else issues.size.toString() + " cheez theek karni hain ⚠️ ('meri galti' bolo)").append("\n")

        try {
            val prof = JSONObject()
            prof.put("model", Build.MANUFACTURER + " " + Build.MODEL)
            prof.put("sdk", Build.VERSION.SDK_INT)
            prof.put("rom", rom)
            val po = JSONObject()
            for ((k, v) in pages) po.put(k, v)
            prof.put("pages", po)
            if (tl != null) prof.put("tiles", JSONArray(tl))
            prof.put("at", System.currentTimeMillis())
            Prefs.setStr(ctx, "phone_profile", prof.toString())
            sb.append("\n💾 Ye report phone mein save ho gayi (agle stage mein kaam aayegi).")
        } catch (e: Exception) {
            ErrorLog.record(ctx, "scan-save", e)
        }
        return sb.toString()
    }

    // ---------------- security (shak ki nishaniyan) ----------------

    @Suppress("DEPRECATION")
    private fun installerOf(pm: PackageManager, pkg: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
        else pm.getInstallerPackageName(pkg)
    } catch (e: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    private fun securityScan(ctx: Context): String {
        val sb = StringBuilder("🛡️ Security check (shak ki nishaniyan)\n")
        val cr = ctx.contentResolver

        // Phone ki aam halat
        fun line(ok: Boolean, good: String, bad: String) {
            sb.append(if (ok) "✅ " else "⚠️ ").append(if (ok) good else bad).append("\n")
        }
        try {
            line((ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure, "Screen lock laga hai", "Screen lock nahi hai, PIN/pattern lagao")
        } catch (e: Exception) {
        }
        try {
            val age = PhoneScanLogic.patchAgeMonths(Build.VERSION.SECURITY_PATCH, System.currentTimeMillis())
            if (age != null) line(age <= 12, "Security patch " + Build.VERSION.SECURITY_PATCH, "Security patch purana (" + Build.VERSION.SECURITY_PATCH + "), system update dekho")
        } catch (e: Exception) {
        }
        try {
            val usb = Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1
            line(!usb, "USB debugging band", "USB debugging ON hai, kaam ke baad band kar do")
            if (Build.VERSION.SDK_INT >= 30) {
                val wifiAdb = Settings.Global.getInt(cr, "adb_wifi_enabled", 0) == 1
                line(!wifiAdb, "Wireless debugging band", "Wireless debugging ON hai, kaam ke baad band kar do")
            }
        } catch (e: Exception) {
        }
        try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) sb.append("ℹ️ VPN chalu hai (khud lagaya ho to theek)\n")
        } catch (e: Exception) {
        }

        // Apps
        val pm = ctx.packageManager
        val enabledA11y: Set<String> = try {
            (Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "")
                .split(":").map { it.substringBefore("/").trim() }.filter { it.isNotEmpty() }.toSet()
        } catch (e: Exception) {
            emptySet()
        }
        val listeners: Set<String> = try {
            NotificationManagerCompat.getEnabledListenerPackages(ctx)
        } catch (e: Exception) {
            emptySet()
        }
        val admins: Set<String> = try {
            val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            (dpm.activeAdmins ?: emptyList()).map { it.packageName }.toSet()
        } catch (e: Exception) {
            emptySet()
        }

        val flagged = ArrayList<Pair<Int, String>>()
        var userApps = 0
        var sideloaded = 0
        val pkgs = try {
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        } catch (e: Exception) {
            ErrorLog.record(ctx, "sec-apps", e)
            emptyList()
        }
        for (pi in pkgs) {
            val ai = pi.applicationInfo ?: continue
            if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
            if (pi.packageName == ctx.packageName) continue
            userApps++
            val installer = installerOf(pm, pi.packageName)
            if (!PhoneScanLogic.isTrustedInstaller(installer)) sideloaded++
            val facts = AppFacts(
                pi.packageName, pm.getApplicationLabel(ai).toString(), (pi.requestedPermissions ?: emptyArray()).toSet(),
                installer, pi.packageName in enabledA11y, pi.packageName in admins, pi.packageName in listeners
            )
            val score = PhoneScanLogic.riskScore(facts)
            if (score >= 5) {
                val why = PhoneScanLogic.riskReasons(facts).take(3).joinToString("; ")
                val src = if (PhoneScanLogic.isTrustedInstaller(installer)) "store se" else "store ke bahar se"
                flagged.add(Pair(score, PhoneScanLogic.riskLabel(score) + " " + facts.label + " (" + src + "): " + why))
            }
        }
        sb.append("\n📦 Tumhari apps: ").append(userApps).append(" (store ke bahar se: ").append(sideloaded).append(")\n")
        if (flagged.isEmpty()) {
            sb.append("✅ Koi app khaas shak wali nahi mili\n")
        } else {
            sb.append("Dhyan se dekho:\n")
            for (f in flagged.sortedByDescending { it.first }.take(8)) sb.append("• ").append(f.second).append("\n")
            sb.append("Ye sirf shak ki nishani hai, pakka malware nahi. Jo app pehchaan ki na ho, use hatane se pehle check kar lo.\n")
        }
        sb.append("\n⚠️ Ye asli antivirus nahi hai. Pakki jaanch ke liye Play Store → profile → Play Protect → Scan.")
        return sb.toString()
    }

    // ---------------- setup, sudhaar, errors ----------------

    /** (kya dikkat, kaise theek karna hai) */
    fun setupIssues(ctx: Context): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        if (!a11yOn()) out.add(Pair("Accessibility (Jarvis Phone Control) band hai", "Settings → Accessibility → Jarvis Phone Control → ON. Iske bina tap, swipe aur screen padhna nahi chalega."))
        if (!has(ctx, Manifest.permission.RECORD_AUDIO)) out.add(Pair("Mic permission nahi", "Jarvis ke Permissions screen mein Mic allow karo."))
        if (!has(ctx, Manifest.permission.READ_CONTACTS)) out.add(Pair("Contacts permission nahi", "Naam se call/SMS ke liye Contacts allow karo."))
        if (!has(ctx, Manifest.permission.CALL_PHONE)) out.add(Pair("Call permission nahi", "Seedha call lagane ke liye Phone allow karo."))
        if (Build.VERSION.SDK_INT >= 33 && !has(ctx, Manifest.permission.POST_NOTIFICATIONS)) {
            out.add(Pair("Notification permission nahi", "Reminders dikhane ke liye Notifications allow karo."))
        }
        try {
            if (!Settings.canDrawOverlays(ctx)) out.add(Pair("'Display over other apps' band hai", "Floating Jarvi ke liye ye ON karo."))
        } catch (e: Exception) {
        }
        if (!listenerOn(ctx)) out.add(Pair("Notification access band hai", "Notifications padhne wala feature tabhi chalega jab Settings → Notification access mein Jarvis ON ho."))
        if (!batteryOptIgnored(ctx)) {
            out.add(Pair("Battery optimization lagi hai", "Redmi: Settings → Apps → Jarvis → Autostart ON aur Battery saver → No restrictions. Warna Jarvi peeche band ho sakti hai."))
        }
        return out
    }

    private fun setupReport(ctx: Context): String {
        val issues = setupIssues(ctx)
        if (issues.isEmpty()) return "Setup mein koi galti nahi mili ✅ Saari zaroori permissions aur settings theek hain."
        val sb = StringBuilder("🔧 Setup mein ye cheezein theek karni hain (").append(issues.size).append("):\n")
        for ((i, p) in issues.withIndex()) sb.append("\n").append(i + 1).append(". ").append(p.first).append("\n   → ").append(p.second).append("\n")
        return sb.toString()
    }

    private fun improveReport(ctx: Context): String {
        val sb = StringBuilder("🚀 Mujhe aur behtar banane ke liye:\n")
        var n = 0
        for (p in setupIssues(ctx)) {
            n++
            sb.append("\n").append(n).append(". ").append(p.first).append(" → ").append(p.second).append("\n")
        }
        if (!ToolBrain.enabled(ctx)) {
            n++
            sb.append("\n").append(n).append(". Settings mein 'Naya tool-calling brain (beta)' ON karke dekho. Galat lage to wapas OFF.\n")
        }
        if (Prefs.str(ctx, "phone_profile", "").isBlank()) {
            n++
            sb.append("\n").append(n).append(". Pehle 'phone scan' bolo, taaki main aapke phone ke hisaab se seekh sakun.\n")
        }
        val errs = ErrorLog.count(ctx)
        if (errs > 0) {
            n++
            sb.append("\n").append(n).append(". ").append(errs).append(" error record hue hain. 'error batao' bolo.\n")
        }
        if (n == 0) sb.append("\nAbhi koi dikkat nahi dikhi ✅\n")
        sb.append("\nBadi sudhaar ke liye 'phone scan' aur 'error batao' ka text Claude ko bhej do, wo code mein theek kar dega.")
        return sb.toString()
    }

    private fun errorsReport(ctx: Context): String {
        val list = ErrorLog.recent(ctx, 8)
        if (list.isEmpty()) {
            return "Abhi koi error record nahi hai 🎉\n(Ye log abhi shuru hua hai. Pehle ke chhupe errors isme nahi aate.)"
        }
        val f = SimpleDateFormat("dd MMM HH:mm", Locale.ENGLISH)
        val sb = StringBuilder("🐞 Pichle errors (naye pehle):\n")
        for (e in list) sb.append("\n• ").append(f.format(Date(e.t))).append(" ").append(e.tag).append(": ").append(e.msg).append("\n")
        sb.append("\nSaaf karne ke liye 'error log saaf karo' bolo.")
        return sb.toString()
    }
}
