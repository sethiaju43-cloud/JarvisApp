package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock

/** Safar ki baat par Maps ya Google search kholta hai (bina AI ke, turant). */
object TripPlanner {
    private val session = TripSession()

    @Synchronized
    fun handle(context: Context, raw: String): String? {
        val step = session.next(raw, SystemClock.elapsedRealtime()) ?: return null
        val url = step.url ?: return step.reply
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val maps = url.startsWith("google.navigation:") || url.contains("/maps/")
        if (maps) view.setPackage("com.google.android.apps.maps")
        return try {
            context.startActivity(view)
            step.reply
        } catch (e: Exception) {
            try {
                view.setPackage(null)
                context.startActivity(view)
                step.reply
            } catch (e2: Exception) {
                "Maps ya browser nahi khul paya 😕"
            }
        }
    }
}
