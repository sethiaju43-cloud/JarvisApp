package com.jarvis.app

import android.content.Context
import android.content.Intent

/** Ready-made macros (bina API ke). Sahi app saamne ho tabhi tap ya type hota hai. */
object Macros {
    // Mic app ka naam kai tarah se likhta hai, isliye sab roop yahan hain
    private val appName = Regex(
        "(?:chat ?gpt|(?:चैट|चार्ट|चार्ज|चेंज) ?(?:जीपीटी|जी पी टी|गुप्त|जीडीपी)|चार्ट|gemini|जेमिनी|जैमिनी)",
        RegexOption.IGNORE_CASE
    )
    private val filler = Regex(
        "^(?: |open karo|kholo|ओपन करो|ओपन|खोलो|खोल कर|खोलकर|aur|और|usmein|usme|ismein|isme|उसमें|इसमें|mein|me|se|par|में|से|पर)+(?= |$)",
        RegexOption.IGNORE_CASE
    )
    private val ask = Regex("^(?:poochho|poocho|pucho|puchho|पूछो|पूछें|पूछ) (?:(?:ki|कि) )?(.+)$", RegexOption.IGNORE_CASE)
    private val make = Regex("(?:बनवा|बना|जनरेट|banwa|banva|bana|generate)[^ ]*(?: (?:करो|करें|दो|karo|do))?", RegexOption.IGNORE_CASE)
    private val picture = Regex("(?:image|photo|wallpaper|इमेज|फोटो|फ़ोटो|वॉलपेपर|वालपेपर|तस्वीर)", RegexOption.IGNORE_CASE)

    fun handle(ctx: Context, raw: String): String? {
        EyeTap.handle(ctx, raw)?.let { return it }
        ChatSend.handle(ctx, raw)?.let { return it }
        ContactSearch.handle(ctx, raw)?.let { return it }
        val said = raw.trim().trimEnd('.', '?', '।')
        val found = appName.find(said) ?: return null
        if (found.range.first > 15) return null
        val name = found.value.lowercase()
        val gemini = name == "gemini" || name == "जेमिनी" || name == "जैमिनी"
        val rest = said.substring(found.range.last + 1).trim().replace(filler, "").trim()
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
            if (!here()) return "$app saamne nahi aayi 😕 (step 1: app kholna)"
            if (svc.clickBest("new chat")) Thread.sleep(2500)
            val prompt = if (image) "Create an image: $text" else text
            if (!here() || !svc.typeText(prompt)) return "$app mein likh nahi paayi 😕 (step 2: typing)"
            // Send button ka naam har app mein alag hota hai, aur kabhi der se aata hai
            val names = listOf("send message", "send prompt", "send", "submit", "भेजें")
            var sent = false
            for (i in 1..4) {
                Thread.sleep(1500)
                if (!here()) break
                sent = names.any { svc.clickBest(it) }
                if (sent) break
            }
            if (!sent) return "$app mein likh diya hai, par Send button nahi mila 😕 Aap daba do. (step 3)"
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
