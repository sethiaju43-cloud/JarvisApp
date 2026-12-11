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

    /** Kai naam mile the aur user se poochha tha: unka jawab yahan se chunte hain */
    private var pending: List<String> = emptyList()
    private var pendingAt = 0L

    private fun openRow(svc: JarvisAccessibilityService, name: String): String {
        pending = emptyList()
        return if (svc.clickWhatsAppResult(name)) {
            "$name ki chat khol di 💬"
        } else {
            "\"$name\" mila par khul nahi paya, ek baar tap kar do 👆"
        }
    }

    fun handle(ctx: Context, raw: String): String? {
        val said = raw.trim().trimEnd('.', '?', '।')
        // Pichli baar kai naam mile the: ab user ke jawab se ek chuno
        val pend = pending
        if (pend.isNotEmpty() && System.currentTimeMillis() - pendingAt < 120000L) {
            val s0 = JarvisAccessibilityService.instance
            if (s0 != null && s0.currentPackage() == PKG) {
                val choice = WhatsAppLogic.chooseFrom(pend, english(said))
                if (choice != null) return openRow(s0, choice)
            }
        }
        val m = nameLast.find(said) ?: nameFirst.find(said) ?: return null
        val svc = JarvisAccessibilityService.instance ?: return null
        if (!whatsapp.containsMatchIn(said) && svc.currentPackage() != PKG) return null
        val spoken = english(m.groupValues[1].replace(whatsapp, "").trim())
        val words = spoken.split(" ").filter { it.isNotBlank() }
        // Search box mein pehla shabd hi likhte hain (zyada natije), phir poore naam se chhaantte hain
        val name = words.firstOrNull() ?: return null
        val launch = ctx.packageManager.getLaunchIntentForPackage(PKG) ?: return "WhatsApp nahi mili 😕"
        return try {
            if (svc.currentPackage() != PKG) {
                svc.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Thread.sleep(2500)
            }
            if (svc.currentPackage() != PKG) return "WhatsApp saamne nahi aayi 😕"
            svc.clickBest("search")
            Thread.sleep(1200)
            if (svc.currentPackage() != PKG || !svc.typeText(name)) return "WhatsApp ka search box nahi mila 😕"

            // Natije aane tak ruko (max ~4 sec), phir khud sahi chat kholo ya poochho
            var names: List<String> = emptyList()
            var tries = 0
            while (tries < 10) {
                Thread.sleep(400)
                names = svc.whatsAppResultNames(words, 60)
                if (names.isEmpty() && words.size > 1) names = svc.whatsAppResultNames(listOf(name), 60)
                if (names.isNotEmpty()) break
                tries++
            }
            if (names.isEmpty()) return "WhatsApp mein \"$spoken\" naam ka koi contact ya chat nahi mila 😕 Naam dubara bolo"
            val pick = WhatsAppLogic.pick(names, spoken)
            if (pick != null) return openRow(svc, pick)
            pending = names
            pendingAt = System.currentTimeMillis()
            WhatsAppLogic.chooseMessage(names)
        } catch (e: Exception) {
            "Search nahi ho paya 😕"
        }
    }
}
