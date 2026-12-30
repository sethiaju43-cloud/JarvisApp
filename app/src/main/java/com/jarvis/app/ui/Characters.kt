package com.jarvis.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout

/**
 * Har 3D character ki apni chat history, apni chhoti yaaddasht aur apna naam/persona.
 * Jiska floating switch ON hai wahi "abhi baat" wala character hai; floating ya 3D band ho to Character 1.
 * Character 1 ka purana data waisa hi rehta hai (purane naam), Character 2 ka alag banta hai.
 * Lambi yaaddasht (Memory screen ke facts) tumhare baare mein hai, isliye dono ke liye ek hi rehti hai.
 */
object Characters {
    fun active(ctx: Context): Int =
        CharactersLogic.active(Prefs.bool(ctx, "float_3d", false), Avatar3DSlots.floatSlot(ctx))

    fun chatPrefs(ctx: Context): String = CharactersLogic.chatPrefs(active(ctx))
    fun memPrefs(ctx: Context): String = CharactersLogic.memPrefs(active(ctx))

    fun name(ctx: Context, slot: Int): String = Prefs.str(ctx, "char${slot}_name", "").trim()
    fun persona(ctx: Context, slot: Int): String = Prefs.str(ctx, "char${slot}_persona", "").trim()

    /** abhi baat wale character ka naam/persona, prompt ke liye */
    fun line(ctx: Context): String {
        val a = active(ctx)
        return CharactersLogic.line(name(ctx, a), persona(ctx, a))
    }

    /** "Saara local data mitao" mein dusre character ki chat/yaaddasht bhi jaye */
    fun wipeAll(ctx: Context) {
        val app = ctx.applicationContext
        try { app.deleteSharedPreferences("jarvis_chat_c2") } catch (_: Throwable) {}
        try { app.deleteSharedPreferences("jarvis_mem_c2") } catch (_: Throwable) {}
    }

    fun showEditor(a: Activity) {
        AlertDialog.Builder(a)
            .setTitle("Kiska naam/persona badlein? (abhi baat: Character ${active(a)})")
            .setItems(arrayOf("Character 1", "Character 2")) { _, i -> edit(a, i + 1) }
            .show()
    }

    private fun edit(a: Activity, slot: Int) {
        val pad = (16 * a.resources.displayMetrics.density).toInt()
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(pad, pad / 2, pad, 0)
        val n = EditText(a)
        n.hint = "Naam (khali = jaisa hai waisa)"
        n.setSingleLine(true)
        n.setText(name(a, slot))
        val p = EditText(a)
        p.hint = "Persona, jaise: dost jaisi, thodi mazaakiya, chhote jawab"
        p.minLines = 3
        p.gravity = Gravity.TOP
        p.setText(persona(a, slot))
        box.addView(n)
        box.addView(p)
        AlertDialog.Builder(a)
            .setTitle("Character $slot")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                Prefs.setStr(a, "char${slot}_name", n.text.toString().trim().take(40))
                Prefs.setStr(a, "char${slot}_persona", p.text.toString().trim().take(600))
                UiKit.toast(a, "Character $slot save ho gaya")
            }
            .setNegativeButton("Raho", null)
            .show()
    }
}
