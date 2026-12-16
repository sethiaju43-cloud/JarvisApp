package com.jarvis.app

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Calendar

/**
 * Raat ka Quiet mode (Yume se): Jarvi ki awaaz dheemi aur jawab chhote. Settings mein switch, samay (22:00-07:00) aur awaaz badal sakte ho.
 * Chat, floating Jarvi aur Assist ki awaaz par lagta hai; prompt mein ek line judti hai jisse jawab chhote aate hain.
 */
object QuietMode {
    private fun nowMinutes(): Int = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

    private fun from(ctx: Context) = QuietLogic.minutes(Prefs.str(ctx, "quiet_from", "22:00"), QuietLogic.DEFAULT_FROM)
    private fun to(ctx: Context) = QuietLogic.minutes(Prefs.str(ctx, "quiet_to", "07:00"), QuietLogic.DEFAULT_TO)

    fun factor(ctx: Context): Float =
        QuietLogic.factor(Prefs.bool(ctx, "quiet_on", false), QuietLogic.inWindow(nowMinutes(), from(ctx), to(ctx)), Prefs.int(ctx, "quiet_vol", 50))

    fun active(ctx: Context): Boolean = factor(ctx) < 1f

    /** t.speak(...) ke 4th argument ki jagah: raat ko dheemi awaaz, warna null (jaisa pehle tha) */
    fun params(ctx: Context): Bundle? {
        val f = factor(ctx)
        if (f >= 1f) return null
        return Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, f) }
    }

    /** system prompt mein jodne wali line; din mein khali */
    fun line(ctx: Context): String = if (active(ctx)) QuietLogic.PROMPT_LINE else ""

    /** samay (se, tak) aur awaaz ek ke baad ek poochho */
    fun showSettings(a: Activity) {
        val f = from(a)
        TimePickerDialog(a, { _, h, m ->
            Prefs.setStr(a, "quiet_from", QuietLogic.fmt(h * 60 + m))
            val t = to(a)
            TimePickerDialog(a, { _, h2, m2 ->
                Prefs.setStr(a, "quiet_to", QuietLogic.fmt(h2 * 60 + m2))
                val labels = arrayOf("30% (bahut dheemi)", "50%", "70%")
                val vals = intArrayOf(30, 50, 70)
                AlertDialog.Builder(a).setTitle("Raat mein awaaz kitni?").setItems(labels) { _, i ->
                    Prefs.setInt(a, "quiet_vol", vals[i])
                    UiKit.toast(a, "Quiet: ${Prefs.str(a, "quiet_from", "22:00")} se ${Prefs.str(a, "quiet_to", "07:00")}, awaaz ${vals[i]}%")
                }.show()
            }, t / 60, t % 60, true).apply { setTitle("Subah kab tak?") }.show()
        }, f / 60, f % 60, true).apply { setTitle("Raat ko kab se?") }.show()
    }
}
