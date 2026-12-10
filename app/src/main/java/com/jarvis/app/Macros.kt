package com.jarvis.app

import android.content.Context
import android.content.Intent

/** Ready-made macros (bina API ke). Sahi app saamne ho tabhi tap ya type hota hai. */
object Macros {
    private val pattern = Regex(
        "^(?:(?:jarvis|jarvi) )?(gemini|chatgpt|chat gpt) se (poochho|poocho|pucho|puchho|image banao|photo banao) (.+)$",
        RegexOption.IGNORE_CASE
    )

    fun handle(ctx: Context, raw: String): String? {
        val m = pattern.find(raw.trim()) ?: return null
        val gemini = m.groupValues[1].lowercase() == "gemini"
        val image = m.groupValues[2].lowercase().endsWith("banao")
        val text = m.groupValues[3].trim()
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
