package com.jarvis.app

import android.content.Context

/**
 * Phone ke ustadon ki EK hi line. CommandHandler aur Brain dono yahin se poochhte hain,
 * taaki kram ya naya ustad do jagah na likhna pade.
 */
object PhoneDesk {
    fun handle(context: Context, raw: String): String? {
        // switch: hotspot/wifi/bluetooth/data/brightness
        val fast = FastPhone.handle(context, raw)
        if (fast != null) {
            Brain.noteLocal(context, raw, fast.take(200))
            return fast
        }
        // YouTube, "likho: ...", call uthao
        val extra = PhoneExtras.handle(context, raw)
        if (extra != null) {
            Brain.noteLocal(context, raw, extra.take(200))
            return extra
        }
        // phone scan / error batao
        val scan = PhoneScan.handle(context, raw)
        if (scan != null) {
            Brain.noteLocal(context, raw, scan.lineSequence().first().take(200))
            return scan
        }
        return null
    }
}
