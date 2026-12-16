package com.jarvis.app

import android.content.Context
import java.io.File

/**
 * Do alag 3D character (slot 1 aur 2). Har ek ki apni VRM file hai.
 * Slot 1 ki file purane naam (current.vrm) par hi hai, isliye pehle se chuni hui file waisi hi chalti rahegi;
 * file na ho to app ke saath aayi default chalti hai (slot 1: default.vrm, slot 2: default2.vrm).
 */
object Avatar3DSlots {
    const val HOST = "appassets.jarvis.local"

    fun clamp(slot: Int): Int = if (slot == 2) 2 else 1

    fun file(ctx: Context, slot: Int): File =
        File(File(ctx.applicationContext.filesDir, "vrm").also { it.mkdirs() }, if (clamp(slot) == 2) "slot2.vrm" else "current.vrm")

    fun fileOk(f: File): Boolean = f.isFile && f.length() > Avatar3DLogic.MIN_MODEL_BYTES

    /** dono slot mein app ke saath default VRM aati hai, isliye model hamesha milta hai */
    @Suppress("UNUSED_PARAMETER")
    fun hasModel(ctx: Context, slot: Int): Boolean = true

    /** app ke andar rakhi default VRM (assets mein) */
    fun defaultAsset(slot: Int): String = if (clamp(slot) == 2) "avatar3d/default2.vrm" else "avatar3d/default.vrm"

    fun url(slot: Int): String = "https://$HOST/avatar3d/avatar.html?slot=${clamp(slot)}"

    /** page jis path se model maangta hai (avatar.js mein bhi yahi) -> kaun sa slot */
    fun slotForModelPath(path: String): Int? = when (path) {
        "/model/current.vrm" -> 1
        "/model/slot2.vrm" -> 2
        else -> null
    }

    /** floating mein kaun sa character: switch se chuna hua */
    fun floatSlot(ctx: Context): Int = clamp(Prefs.int(ctx, "float_3d_slot", 1))
    fun viewSlot(ctx: Context): Int = clamp(Prefs.int(ctx, "avatar3d_view_slot", 1))
}
