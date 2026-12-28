package com.jarvis.app

import android.content.Context
import android.content.Intent

/** Naksha dekhkar setting ki screen khol do. Menu ka raasta andaaze se nahi batate */
object SettingsMap {
    fun list(): String = "Main ye settings khol sakti hun 🗺️\n" +
        SettingsMapLogic.PAGES.joinToString(", ") { it.title } +
        "\nBolo jaise: \"battery setting kahan hai\"."

    fun open(ctx: Context, page: SettingsMapLogic.Page): String {
        val app = ctx.applicationContext
        return try {
            app.startActivity(Intent(page.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            page.title + " ki setting khol di ⚙️"
        } catch (e: Exception) {
            ErrorLog.record(app, "settings-map", e)
            try {
                app.startActivity(Intent("android.settings.SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Seedhi screen nahi khuli, main Settings khol di. Upar search mein \"" + page.title + "\" likho 🙂"
            } catch (e2: Exception) {
                "Settings nahi khul payi 😕"
            }
        }
    }
}
