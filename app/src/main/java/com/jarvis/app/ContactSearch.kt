package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.icu.text.Transliterator
import android.os.Build

/** "WhatsApp mein search karo <naam>": bina AI. Hindi naam ko English akshar mein likhta hai. */
object ContactSearch {
    private const val PKG = "com.whatsapp"
    // Dono tareeke: "<naam> सर्च करके…" aur "सर्च करो <naam>"
    private val nameFirst = Regex("^(?:.*(?:ओपन करो|खोलो|kholo|open karo|में|mein) )?(?:(?:और|aur) )?(?:(?:इसमें|उसमें) )?(.+?) (?:को )?(?:सर्च|search) ?(?:करके|कर के|करो|करें|karke|karo)", RegexOption.IGNORE_CASE)
    private val nameLast = Regex("(?:सर्च करो|सर्च करें|search karo) (.+)", RegexOption.IGNORE_CASE)
    private val whatsapp = Regex("(?:whatsapp|व्हाट्सएप|व्हाट्सऐप|वाट्सएप)", RegexOption.IGNORE_CASE)

    fun english(name: String): String = name.trim().split(" ").joinToString(" ") { w ->
        if (Build.VERSION.SDK_INT < 29 || w.none { it in '\u0900'..'\u097F' }) w else {
            val t = Transliterator.getInstance("Devanagari-Latin; Latin-ASCII").transliterate(w)
            // "राम" = "rama" nahi, "ram"
            if (w.last() in '\u0915'..'\u0939') t.removeSuffix("a") else t
        }
    }

    fun handle(ctx: Context, raw: String): String? {
        val said = raw.trim().trimEnd('.', '?', '।')
        val m = nameLast.find(said) ?: nameFirst.find(said) ?: return null
        val svc = JarvisAccessibilityService.instance ?: return null
        if (!whatsapp.containsMatchIn(said) && svc.currentPackage() != PKG) return null
        val name = english(m.groupValues[1].replace(whatsapp, "").trim().substringBefore(" "))
        if (name.isBlank()) return null
        val launch = ctx.packageManager.getLaunchIntentForPackage(PKG) ?: return "WhatsApp nahi mili 😕"
        return try {
            if (svc.currentPackage() != PKG) {
                svc.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Thread.sleep(2500)
            }
            if (svc.currentPackage() != PKG) return "WhatsApp saamne nahi aayi 😕"
            svc.clickBest("search")
            Thread.sleep(1200)
            if (svc.currentPackage() != PKG || !svc.typeText(name)) "WhatsApp ka search box nahi mila 😕"
            else "WhatsApp mein \"$name\" search kar diya. Sahi naam par tap kar lo 👆"
        } catch (e: Exception) {
            "Search nahi ho paya 😕"
        }
    }
}
