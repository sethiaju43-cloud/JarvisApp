package com.jarvis.app

import android.content.Context
import android.content.Intent

/** Ready-made macros (bina API ke). Sahi app saamne ho tabhi tap ya type hota hai. */
object Macros {
    private val head = Regex(
        "^(?:(?:jarvis|jarvi|जार्विस|जार्वी) )?(gemini|जेमिनी|जैमिनी|chat ?gpt|चैट ?जीपीटी|चैट जी पी टी|चार्ज गुप्त|चैट गुप्त|चार्ट)" +
            " (?:se|me|mein|par|से|में|पर) (.+)$",
        RegexOption.IGNORE_CASE
    )
    private val opener = Regex(
        "^(?:(?:jarvis|jarvi|जार्विस|जार्वी) )?(gemini|जेमिनी|जैमिनी|chat ?gpt|चैट ?जीपीटी|चैट जी पी टी|चार्ज गुप्त|चैट गुप्त|चार्ट)" +
            " (?:open karo|kholo|ओपन करो|खोलो) (?:(?:aur|और) )?(?:(?:usme|usmein|isme|ismein|उसमें|इसमें) )?",
        RegexOption.IGNORE_CASE
    )
    private val ask = Regex("^(?:poochho|poocho|pucho|puchho|पूछो) (?:(?:ki|कि) )?(.+)$", RegexOption.IGNORE_CASE)
    private val make = Regex("(?:banao|banwao|banvao|banaye|generate karo|generate|बनाओ|बनवाओ|बनाएं|बनाएँ|बनाए|बना दो|जनरेट करो|जनरेट)", RegexOption.IGNORE_CASE)
    private val picture = Regex("(?:image|photo|wallpaper|इमेज|फोटो|फ़ोटो|वॉलपेपर|तस्वीर)", RegexOption.IGNORE_CASE)

    fun handle(ctx: Context, raw: String): String? {
        val said = raw.trim().trimEnd('.', '?', '।')
        // "चैट गुप्त ओपन करो और उसमें ... बनाएं" ko seedhe wale roop mein badlo
        val clean = said.replaceFirst(opener, "$1 में ")
        val m = head.find(clean) ?: return null
        val name = m.groupValues[1].lowercase()
        val gemini = name == "gemini" || name == "जेमिनी" || name == "जैमिनी"
        val rest = m.groupValues[2].trim()
        val question = ask.find(rest)
        val image = question == null && make.containsMatchIn(rest) && picture.containsMatchIn(rest)
        if (question == null && !image) return null
        val text = question?.groupValues?.get(1)?.trim() ?: rest.replace(make, "").trim()
        val app = if (gemini) "Gemini" else "ChatGPT"
        val svc = JarvisAccessibilityService.instance
            ?: return "Pehle Accessibility mein Jarvis Phone Control ON karo 😕"
        val pkg = if (gemini) "com.google.android.apps.bard" else "com.openai.chatgpt"
        val front = if (gemini) listOf(pkg, "com.google.android.googlequicksearchbox") else listOf(pkg)
        val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)
            ?: return "$app app phone mein nahi mili 😕"
        return try {
            svc.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Thread.sleep(4000)
            fun here() = svc.currentPackage() in front
            val stuck = "$app mein kaam beech mein ruk gaya 😕 Screen dekh lo."
            if (!here()) return stuck
            if (svc.clickBest("new chat")) Thread.sleep(2500)
            val prompt = if (image) "Create an image: $text" else text
            if (!here() || !svc.typeText(prompt)) return stuck
            Thread.sleep(1200)
            if (!here() || !svc.clickBest("send")) return stuck
            if (image) {
                "$app ko image banane bhej diya 🎨 Ban jaye to wahin se save kar lena."
            } else {
                Thread.sleep(15000)
                if (!here()) return "Sawaal bhej diya, jawab $app mein dekh lo."
                "$app ki screen par ye hai:\n" +
                    svc.readScreenText().replace("ACTION:", "").take(1500)
            }
        } catch (e: Exception) {
            "Macro nahi chal paya 😕"
        }
    }
}
