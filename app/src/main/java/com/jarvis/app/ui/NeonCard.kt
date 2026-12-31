package com.jarvis.app

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.widget.TextView
import androidx.core.content.ContextCompat

/** Settings ke button ko demo jaisa card banata hai: 3D icon + tap par uchhaal */
object NeonCard {

    private val icons = listOf(
        "local" to R.drawable.jv3d_ram,
        "provider" to R.drawable.jv3d_globe,
        "dashboard" to R.drawable.jv3d_chip,
        "model" to R.drawable.jv3d_chip,
        "feature" to R.drawable.jv3d_tools,
        "avatar" to R.drawable.jv3d_cat,
        "character" to R.drawable.jv3d_cat,
        "awaaz" to R.drawable.jv3d_mic,
        "voice" to R.drawable.jv3d_mic,
        "mic" to R.drawable.jv3d_mic,
        "wi-fi" to R.drawable.jv3d_globe,
        "download" to R.drawable.jv3d_files,
        "backup" to R.drawable.jv3d_files,
        "quiet" to R.drawable.jv3d_battery
    )

    @SuppressLint("ClickableViewAccessibility")
    fun apply(ctx: Context, v: TextView, title: String) {
        val low = title.lowercase()
        val id = icons.firstOrNull { low.contains(it.first) }?.second ?: R.drawable.jv3d_settings
        val d = ContextCompat.getDrawable(ctx, id) ?: return
        val px = (52 * ctx.resources.displayMetrics.density).toInt()
        d.setBounds(0, 0, px, px)
        // Shuru ka emoji hatao, uski jagah 3D icon hai
        v.text = title.dropWhile { !it.isLetterOrDigit() }
        v.setCompoundDrawables(d, null, null, null)
        v.compoundDrawablePadding = px / 4
        v.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
            }
            false
        }
    }
}
