package com.jarvis.app

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/*
 * Jarvi Doctor ka Android hissa: asli phone ki halat padhna aur DoctorLogic se report banana. Bina API ke.
 * Har jaanch alag try/catch mein hai, isliye ek jaanch fail ho to baaki report phir bhi aati hai.
 */
object Doctor {

    fun report(ctx: Context): String = DoctorLogic.format(collect(ctx.applicationContext))

    private fun has(ctx: Context, perm: String): Boolean = ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    private fun collect(ctx: Context): List<DoctorItem> {
        val out = ArrayList<DoctorItem>()
        fun ok(area: String, name: String, detail: String = "") {
            out.add(DoctorItem(area, name, DoctorStatus.OK, detail))
        }
        fun warn(area: String, name: String, detail: String, fix: String) {
            out.add(DoctorItem(area, name, DoctorStatus.WARN, detail, fix))
        }
        fun info(area: String, name: String, detail: String) {
            out.add(DoctorItem(area, name, DoctorStatus.INFO, detail))
        }
        fun safe(label: String, block: () -> Unit) {
            try {
                block()
            } catch (e: Exception) {
                info("Doctor", label, "jaanch nahi ho paayi")
            }
        }

        val brain = "Brain"
        safe("Tool brain") {
            if (ToolBrain.enabled(ctx)) ok(brain, "Tool-calling brain (beta)", "chalu")
            else warn(brain, "Tool-calling brain (beta)", "band hai", "Settings mein 'Naya tool-calling brain (beta)' ON karo, tab tools, seekhna, watch aur background kaam chalenge.")
        }
        safe("API keys") {
            val withKey = ProviderRegistry.presets.filter { ProviderRegistry.enabled(ctx, it.id) && ProviderRegistry.key(ctx, it.id).isNotBlank() }
            if (withKey.isEmpty()) {
                warn(brain, "Online model", "koi API key nahi lagi", "Settings -> Providers mein koi free provider ki key daalo (jaise Gemini ya Groq).")
            } else {
                ok(brain, "API keys", withKey.joinToString(", ") { it.name })
                val cooling = withKey.filter { ModelRouter.health.inCooldown(it.id) }
                if (cooling.isNotEmpty()) {
                    warn(brain, "Provider cooldown", cooling.joinToString(", ") { it.name }, "Kuch der baad dobara try karo, ya doosra provider bhi chalu rakho.")
                }
            }
        }
        safe("Model speed") {
            val parts = ArrayList<String>()
            for (p in ProviderRegistry.presets) {
                if (!ProviderRegistry.enabled(ctx, p.id) || ProviderRegistry.key(ctx, p.id).isBlank()) continue
                val m = ProviderRegistry.chain(ctx, p.id).firstOrNull() ?: continue
                val ms = ProviderRegistry.speedMs(ctx, p.id, m)
                if (ms > 0L) parts.add(p.name + " " + SpeedLogic.secText(ms))
            }
            if (parts.isNotEmpty()) info(brain, "Model speed (pichla naapa hua)", parts.joinToString(", ") + " — poora naapne ke liye 'speed test' likho")
            else info(brain, "Model speed", "abhi naapa nahi gaya — 'speed test' likho")
        }
        safe("Tool model") {
            if (AndroidToolLlm(ctx, "", Task.PHONE).hasCandidates()) ok(brain, "Tool ke liye online model", "taiyaar")
            else warn(brain, "Tool ke liye online model", "koi model taiyaar nahi", "API key, internet aur provider ka cooldown dekho.")
        }
        safe("Budget") {
            val b = Budget.state(ctx)
            if (b.exceeded) warn(brain, "Budget", "limit poori ho gayi", "Settings -> Budget mein limit badhao, ya agle din/mahine ka intezaar karo.")
            else ok(brain, "Budget", "aaj " + b.callsToday + " calls")
        }

        val perms = "Permissions"
        safe("Accessibility") {
            if (JarvisAccessibilityService.instance != null) {
                ok(perms, "Accessibility Service", "chal rahi hai")
            } else {
                val on = (Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains(ctx.packageName)
                if (on) warn(perms, "Accessibility Service", "chalu dikhti hai par atak gayi", "Accessibility mein Jarvis ko OFF phir ON karo.")
                else warn(perms, "Accessibility Service", "band hai", "Settings -> Permissions -> Accessibility Service allow karo (tap, scroll, type ke liye).")
            }
        }
        safe("Notification access") {
            if (JarviNotificationListener.isEnabled(ctx)) ok(perms, "Notification access", "chalu")
            else warn(perms, "Notification access", "band hai", "Settings -> Permissions -> 'Notification access' allow karo (watch, driving mode, events ke liye).")
        }
        safe("Notifications") {
            val allowed = Build.VERSION.SDK_INT < 33 || has(ctx, Manifest.permission.POST_NOTIFICATIONS)
            if (allowed) ok(perms, "Notifications dikhana", "allowed")
            else warn(perms, "Notifications dikhana", "band hai", "Settings -> Permissions -> Notifications allow karo (reminder, routine, research ka notification ke liye).")
        }
        safe("Battery") {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isIgnoringBatteryOptimizations(ctx.packageName)) ok(perms, "Battery optimization", "Jarvi unrestricted hai")
            else warn(perms, "Battery optimization", "Android background mein Jarvi ko rok sakta hai", "Phone Settings -> Apps -> Jarvi -> Battery -> Unrestricted karo (research, watch, events ke liye).")
        }
        safe("DND") {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.isNotificationPolicyAccessGranted) ok(perms, "Do Not Disturb access", "mila hua hai")
            else info(perms, "Do Not Disturb access", "nahi hai: phone ko silent karna (routine/ringer) kaam na kare to ye allow karo")
        }
        safe("Overlay") {
            if (Settings.canDrawOverlays(ctx)) ok(perms, "Floating Jarvi (overlay)", "allowed")
            else info(perms, "Floating Jarvi (overlay)", "band hai (sirf floating bubble ke liye)")
        }
        safe("Phone aur SMS") {
            val call = has(ctx, Manifest.permission.CALL_PHONE)
            val sms = has(ctx, Manifest.permission.SEND_SMS)
            if (call && sms) ok(perms, "Call aur SMS", "allowed")
            else info(perms, "Call aur SMS", (if (call) "" else "call band ") + (if (sms) "" else "SMS band") + " (call/message ke liye allow karo)")
        }
        safe("Contacts") {
            if (has(ctx, Manifest.permission.READ_CONTACTS)) ok(perms, "Contacts", "allowed")
            else info(perms, "Contacts", "band hai (naam se call/message ke liye allow karo)")
        }
        safe("Mic aur camera") {
            val mic = has(ctx, Manifest.permission.RECORD_AUDIO)
            val cam = has(ctx, Manifest.permission.CAMERA)
            if (mic && cam) ok(perms, "Mic aur camera", "allowed")
            else info(perms, "Mic aur camera", (if (mic) "" else "mic band ") + (if (cam) "" else "camera band"))
        }

        val feat = "Features"
        safe("Events") {
            val s = DeviceEvents.settings(ctx)
            info(feat, "Phone events ghoshna", if (s.master) "chalu (" + s.groups.size + " group)" else "band")
        }
        safe("Routines") { info(feat, "Routines", Routines.list(ctx).size.toString() + " lagi hain") }
        safe("Watches") { info(feat, "Notification watches", NotificationWatch.count(ctx).toString() + " lagi hain") }
        safe("Favorites") { info(feat, "Favorites (nicknames)", Favorites.count(ctx).toString() + " saved") }
        safe("Tasks") { info(feat, "Seekhe hue kaam", TaskMemory.all(ctx).size.toString() + (if (TaskMemory.learningOn(ctx)) " (seekhna chalu)" else " (seekhna band)")) }
        safe("Cache") { info(feat, "Yaad kiye jawab", AnswerCache.all(ctx).size.toString() + (if (AnswerCache.enabled(ctx)) " (cache chalu)" else " (cache band)")) }
        safe("Jobs") { info(feat, "Background kaam", SubAgentRunner.board.runningJobs().size.toString() + " chal rahe hain") }
        safe("Trace") {
            val t = ToolBrain.lastTrace.lines().filter { it.isNotBlank() }.takeLast(3)
            if (t.isNotEmpty()) info(feat, "Pichla tool-mode kaam", t.joinToString(" | "))
        }

        safe("App") {
            val v = try {
                ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
            } catch (e: Exception) {
                "?"
            }
            info("Phone", "App aur Android", "Jarvi " + v + ", Android " + Build.VERSION.SDK_INT + ", " + (Build.MODEL ?: "?"))
        }
        return out
    }
}
