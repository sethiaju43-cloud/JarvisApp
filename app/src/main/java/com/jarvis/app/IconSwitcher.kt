package com.jarvis.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Home screen ke icon ke options. Har option AndroidManifest mein ek activity-alias hai
 * (IconPurple, IconBlue, ...). Chunne par wo alias ON hota hai aur baaki OFF.
 */
object IconSwitcher {
    class Option(val id: String, val name: String, val alias: String, val previewRes: Int)

    val options = listOf(
        Option("purple", "Neon Purple", "com.jarvis.app.IconPurple", R.drawable.ic_jv_fg_purple),
        Option("blue", "Neon Blue", "com.jarvis.app.IconBlue", R.drawable.ic_jv_fg_blue),
        Option("red", "Red Power", "com.jarvis.app.IconRed", R.drawable.ic_jv_fg_red),
        Option("pink", "Pink Hacker", "com.jarvis.app.IconPink", R.drawable.ic_jv_fg_pink),
        Option("hack87", "Hacker 87%", "com.jarvis.app.IconHack87", R.drawable.ic_jv_fg_hack87),
        Option("hack93", "Hacker 93%", "com.jarvis.app.IconHack93", R.drawable.ic_jv_fg_hack93),
        Option("hello", "Hello Pink", "com.jarvis.app.IconHello", R.drawable.ic_jv_fg_hello),
        Option("love", "Red Love", "com.jarvis.app.IconLove", R.drawable.ic_jv_fg_love),
        Option("rose", "Red Rose", "com.jarvis.app.IconRose", R.drawable.ic_jv_fg_rose),
        Option("dp", "Purana DP", "com.jarvis.app.IconDp", R.drawable.jarvis_dp)
    )

    private fun cn(ctx: Context, o: Option) = ComponentName(ctx, o.alias)

    /** Abhi lagey icon ki id */
    fun current(ctx: Context): String {
        val pm = ctx.packageManager
        val on = ArrayList<String>()
        for (o in options) {
            try {
                val st = pm.getComponentEnabledSetting(cn(ctx, o))
                if (st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) on.add(o.id)
            } catch (e: Exception) {
            }
        }
        return IconLogic.currentId(on)
    }

    /** Icon badlo. Pehle naya ON karte hain, phir baaki OFF, taaki launcher par icon kabhi gayab na ho. */
    fun set(ctx: Context, id: String): Boolean {
        val pm = ctx.packageManager
        val chosen = options.firstOrNull { it.id == id } ?: return false
        return try {
            pm.setComponentEnabledSetting(
                cn(ctx, chosen), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
            )
            for (o in options) {
                if (o.id == id) continue
                pm.setComponentEnabledSetting(
                    cn(ctx, o), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
                )
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
