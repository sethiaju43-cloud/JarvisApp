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
    // "<naam> \u0915\u093e \u091a\u0948\u091f \u0916\u094b\u0932\u094b" (STT kabhi "\u091a\u0948\u091f" ko "\u091a\u093e\u0930\u094d\u091f" sunta hai)
    private val nameChat = Regex("^(?:.*?(?:ओपन करो|खोलो|kholo|open karo) )?(?:(?:और|aur|फिर|phir) )?(.+?) (?:(?:का|की|ke|ka|ki) )?(?:चैट|चाट|चार्ट|चैटिंग|chat|chatting|प्रोफाइल|प्रोफ़ाइल|profile|डीपी)(?: बॉक्स| box| रूम| room)?", RegexOption.IGNORE_CASE)
    // "...search karo aur uska chat kholo": naam sirf "aur" se pehle tak
    private val connector = Regex("(?:^|\\s+)(?:और|aur|फिर|phir|then|and|उसका|उसकी|उसके|uska|uski|uske|(?:का|की|के|ka|ki|ke) (?:चैट|चाट|चार्ट|चैटिंग|chat|chatting|प्रोफाइल|प्रोफ़ाइल|profile|डीपी)|ओपन करो|खोलो|kholo|open karo)(?:\\s.*)?$", RegexOption.IGNORE_CASE)
    private fun cutAtConnector(s: String): String = s.replace(connector, "").trim()
    private val whatsapp = Regex("(?:whatsapp|व्हाट्सएप|व्हाट्सऐप|वाट्सएप)", RegexOption.IGNORE_CASE)

    fun english(name: String): String = name.trim().split(" ").joinToString(" ") { w ->
        val loan = LatinLogic.loan(w)
        if (loan != null) {
            loan
        } else if (Build.VERSION.SDK_INT < 29 || w.none { it in '\u0900'..'\u097F' }) {
            w
        } else {
            var t = Transliterator.getInstance("Devanagari-Latin; Latin-ASCII").transliterate(w)
            // "\u0938\u093f\u0902\u0939" = "singh" (simh nahi)
            if (w.contains("\u0902\u0939")) t = t.replace("mha", "ngha").replace("mh", "ngh")
            // Transliteration beech mein ' daalta hai ("n'yu"), use hata do
            t = LatinLogic.stripMarks(t)
            // "\u0930\u093e\u092e" = "rama" nahi, "ram"
            if (w.last() in '\u0915'..'\u0939') t.removeSuffix("a") else t
        }
    }

    /** Kai naam mile the aur user se poochha tha: unka jawab yahan se chunte hain */
    private var pending: List<String> = emptyList()
    private var pendingAt = 0L

    /** User ne "profile" bola: chat khulti hai, profile ke liye upar naam par tap karna padta hai (ye sach batate hain) */
    private var wantProfile = false

    /** Aakhri khuli chat, "likh kar send karo" ke liye */
    var lastChat = ""
    var lastChatAt = 0L

    private fun openRow(svc: JarvisAccessibilityService, name: String): String {
        pending = emptyList()
        val profileNote = wantProfile
        wantProfile = false
        if (!svc.clickWhatsAppResult(name)) {
            return "\"$name\" mila par khul nahi paya, ek baar tap kar do 👆"
        }
        // Dabane ke baad dekho ki sach mein chat khuli (message box dikha) ya nahi
        var open = false
        var i = 0
        while (i < 9) {
            Thread.sleep(400)
            if (svc.whatsAppChatOpen()) {
                open = true
                break
            }
            i++
        }
        return if (open) {
            lastChat = name
            lastChatAt = System.currentTimeMillis()
            "$name ki chat khul gayi 💬" + (if (profileNote) "\nProfile dekhne ke liye chat mein upar naam par tap karo 👆" else "")
        } else {
            "$name par tap kiya, par chat khuli pakka nahi dikhi, ek baar dekh lo 👀"
        }
    }

    /** WhatsApp wapas saamne lao, naam na dikhe to dobara search karke kholo */
    private fun reopen(ctx: Context, svc: JarvisAccessibilityService, name: String): String {
        val launch = ctx.packageManager.getLaunchIntentForPackage(PKG) ?: return "WhatsApp nahi mili 😕"
        return try {
            svc.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ScreenWait.until(8000L) { svc.currentPackage() == PKG }
            Thread.sleep(800)
            if (svc.currentPackage() != PKG) return "WhatsApp saamne nahi aayi 😕"
            val words = name.split(" ").filter { w -> w.any { it.isLetterOrDigit() } }
            if (name !in svc.whatsAppResultNames(words, 60)) {
                svc.clickBest("search")
                Thread.sleep(1200)
                if (!ScreenWait.until(4000L, 400L) { svc.typeText(words.firstOrNull() ?: name) }) return "WhatsApp ka search box nahi mila 😕"
                Thread.sleep(800)
                ScreenWait.until(5000L, 300L) { name in svc.whatsAppResultNames(words, 60) }
            }
            openRow(svc, name)
        } catch (e: Exception) {
            "Chat nahi khul payi 😕"
        }
    }

    fun handle(ctx: Context, raw: String): String? {
        val said = raw.trim().trimEnd('.', '?', '।')
        // Pichli baar poochha tha (kai naam mile ya naam pakka nahi tha): ab user ke jawab se kaam karo
        val pend = pending
        if (pend.isNotEmpty() && System.currentTimeMillis() - pendingAt < 120000L) {
            val s0 = JarvisAccessibilityService.instance
            if (s0 != null && s0.currentPackage() == PKG) {
                val sayEn = english(said)
                if (WhatsAppLogic.isCancel(said) || WhatsAppLogic.isCancel(sayEn)) {
                    pending = emptyList()
                    wantProfile = false
                    return "Theek hai, kuch nahi kholi. Naam dubara bolo 🙂"
                }
                val yes = WhatsAppLogic.isYes(said) || WhatsAppLogic.isYes(sayEn) ||
                    (pend.size == 1 && (WhatsAppLogic.isOpenWord(said) || WhatsAppLogic.isOpenWord(sayEn)))
                val choice = if (pend.size == 1 && yes) pend[0]
                    else WhatsAppLogic.chooseByNumber(pend, said) ?: WhatsAppLogic.chooseFrom(pend, sayEn)
                // Kai naam the aur user ne naam nahi bataya (sirf "chat kholo"): LLM ko mat jaane do, phir poochho
                if (choice == null && pend.size > 1 && (WhatsAppLogic.isOpenWord(said) || WhatsAppLogic.isOpenWord(sayEn))) {
                    return WhatsAppLogic.chooseMessage(pend, "")
                }
                if (choice != null) return openRow(s0, choice)
            }
        }
        // Jawab Jarvi ki chat se aaya (WhatsApp saamne nahi): "pehla wala" / "haan" par WhatsApp wapas kholo
        if (pend.isNotEmpty() && System.currentTimeMillis() - pendingAt < 120000L) {
            val s1 = JarvisAccessibilityService.instance
            if (s1 != null && s1.currentPackage() != PKG) {
                val choice = WhatsAppLogic.chooseByNumber(pend, said)
                    ?: if (pend.size == 1 && WhatsAppLogic.isYes(said)) pend[0] else null
                if (choice != null) return reopen(ctx, s1, choice)
            }
        }
        var rawName = ""
        val ml = nameLast.find(said)
        if (ml != null) rawName = cutAtConnector(ml.groupValues[1])
        if (rawName.isBlank()) {
            val mf = nameFirst.find(said) ?: nameChat.find(said) ?: return null
            rawName = mf.groupValues[1]
        }
        val svc = JarvisAccessibilityService.instance ?: return null
        if (!whatsapp.containsMatchIn(said) && svc.currentPackage() != PKG) return null
        val cleaned = WhatsAppLogic.cleanName(rawName.replace(whatsapp, ""))
        if (cleaned.isBlank()) return null
        val spoken = english(cleaned)
        wantProfile = WhatsAppLogic.isProfileWord(said)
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
            WhatsAppLogic.chooseMessage(names, spoken)
        } catch (e: Exception) {
            "Search nahi ho paya 😕"
        }
    }
}
