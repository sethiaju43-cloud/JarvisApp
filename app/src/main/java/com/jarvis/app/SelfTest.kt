package com.jarvis.app

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * "self test": Jarvis apne aap ko jaanchti hai. Sirf padhti hai, koi setting badalti nahi.
 * (Quick Settings ek second ke liye khulengi taaki dikhe ki tiles mil rahe hain ya nahi.)
 * Report phone mein save hoti hai, aur chat mein dikhti hai, taaki Claude ko bheji ja sake.
 */
object SelfTest {

    private val SAMPLES: List<Triple<String, FastTarget, FastAction>> = listOf(
        Triple("hotspot on karo", FastTarget.HOTSPOT, FastAction.ON),
        Triple("wifi band karo", FastTarget.WIFI, FastAction.OFF),
        Triple("bluetooth chalu karo", FastTarget.BLUETOOTH, FastAction.ON),
        Triple("mobile data off karo", FastTarget.MOBILE_DATA, FastAction.OFF),
        Triple("airplane mode on karo", FastTarget.AIRPLANE, FastAction.ON),
        Triple("hotspot on hai kya", FastTarget.HOTSPOT, FastAction.STATUS),
        Triple("हॉटस्पॉट चालू करो", FastTarget.HOTSPOT, FastAction.ON),
        Triple("वाईफाई बंद करो", FastTarget.WIFI, FastAction.OFF)
    )

    private fun mark(ok: Boolean): String = if (ok) "✅ " else "❌ "

    private fun word(s: Boolean?): String = when (s) {
        true -> "ON"
        false -> "OFF"
        null -> "pata nahi"
    }

    fun run(ctx: Context): String {
        val sb = StringBuilder("🧪 Self Test (sirf padhta hai, kuch badalta nahi)\n")

        // 1) Commands samajhna
        var pass = 0
        val failed = ArrayList<String>()
        for ((q, t, a) in SAMPLES) {
            val c = FastPhoneLogic.parse(q)
            if (c != null && c.target == t && c.action == a) pass++ else failed.add(q)
        }
        sb.append("\n1) Commands samajhna: ").append(pass).append("/").append(SAMPLES.size).append(" ").append(mark(failed.isEmpty())).append("\n")
        if (failed.isNotEmpty()) sb.append("   Fail: ").append(failed.joinToString(", ")).append("\n")

        // 2) Phone ki halat padhna
        sb.append("\n2) Phone ki halat (seedha padh paati hun?)\n")
        for (t in FastTarget.values()) {
            if (t == FastTarget.BRIGHTNESS) continue
            val s = FastPhone.readState(ctx, t)
            sb.append("   ").append(mark(s != null)).append(t.label).append(": ").append(word(s)).append("\n")
        }

        // 3) Setup aur ijazatein
        val issues = PhoneScan.setupIssues(ctx)
        sb.append("\n3) Setup: ").append(if (issues.isEmpty()) "sab theek ✅" else issues.size.toString() + " cheez baaki ⚠️").append("\n")
        for (p in issues) sb.append("   - ").append(p.first).append("\n")
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            sb.append("   ").append(mark(Settings.System.canWrite(ctx))).append("Brightness/rotate ki ijazat\n")
            sb.append("   ").append(mark(nm.isNotificationPolicyAccessGranted)).append("DND seedha badalne ki ijazat\n")
        } catch (e: Exception) {
            ErrorLog.record(ctx, "selftest-perm", e)
        }

        // 4) Quick Settings tiles (sirf dekhta hai)
        sb.append("\n4) Quick Settings tiles\n")
        tileCheck(ctx, sb)

        // 5) Errors
        val errs = ErrorLog.count(ctx)
        sb.append("\n5) Record hue errors: ").append(errs).append(if (errs == 0) " ✅" else " (dekhne ko 'error batao')").append("\n")

        sb.append("\nIs poore report ko Claude ko bhej do, usse agla sudhaar hoga.")
        val out = sb.toString()
        try {
            val stamp = SimpleDateFormat("dd MMM HH:mm", Locale.ENGLISH).format(Date())
            Prefs.setStr(ctx, "selftest_report", "[" + stamp + "]\n" + out)
        } catch (e: Exception) {
        }
        return out
    }

    private fun tileCheck(ctx: Context, sb: StringBuilder) {
        val svc = JarvisAccessibilityService.instance
        if (svc == null) {
            sb.append("   ⚠️ Accessibility band hai, tiles nahi dekh paayi\n")
            return
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            sb.append("   (tiles abhi nahi dekhe, 'self test' dobara bolo)\n")
            return
        }
        CommandHandler.petHidden(true)
        try {
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            var waited = 0
            while (waited < 2500 && PhoneScanLogic.matchTiles(svc.readScreenText()).isEmpty()) {
                Thread.sleep(200)
                waited += 200
            }
            for (t in FastTarget.values()) {
                if (t.tiles.isEmpty()) continue
                val h = svc.findTile(t.tiles)
                sb.append("   ").append(mark(h != null)).append(t.label)
                if (h != null) sb.append(" (tile: ").append(h.label).append(", ").append(word(h.on)).append(")")
                sb.append("\n")
            }
            val sample = svc.readScreenText().replace("\n", " | ").take(160)
            sb.append("   Screen par dikha: ").append(if (sample.isBlank()) "kuch nahi" else sample).append("\n")
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            Thread.sleep(300)
            if (PhoneScanLogic.matchTiles(svc.readScreenText()).size >= 2) {
                svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            }
        } catch (e: Exception) {
            ErrorLog.record(ctx, "selftest-tiles", e)
            sb.append("   ⚠️ Tiles dekhte waqt dikkat aayi\n")
        } finally {
            CommandHandler.petHidden(false)
        }
    }
}
