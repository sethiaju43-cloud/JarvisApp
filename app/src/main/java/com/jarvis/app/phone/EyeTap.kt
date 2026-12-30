package com.jarvis.app

import android.content.Context

/** "देखकर <cheez> दबाओ": screen ki photo vision AI ko dikha kar tap (Brain.visionTap). */
object EyeTap {
    private val pattern = Regex(
        "^(?:(?:jarvis|jarvi|जार्विस|जार्वी) )?(?:स्क्रीन )?(?:देखकर|देख कर|देख के|dekh ?kar|dekh ke) " +
            "(.+?) (?:को |ko )?(?:पर |par )?(?:दबाओ|दबा दो|दबा|टैप करो|dabao|daba do|tap karo)$",
        RegexOption.IGNORE_CASE
    )

    fun handle(ctx: Context, raw: String): String? {
        val m = pattern.find(raw.trim().trimEnd('.', '?', '।')) ?: return null
        val svc = JarvisAccessibilityService.instance
            ?: return "Pehle Accessibility mein Jarvis Phone Control ON karo 😕"
        // Chat se bola ho to user ko doosri app par jaane ka time do
        if (svc.currentPackage() == ctx.packageName) {
            Thread.sleep(6000)
            if (svc.currentPackage() == ctx.packageName) {
                return "Command bolkar 6 second ke andar wo app khol lo, ya floating Jarvi se bolo 👆"
            }
        }
        return Brain.visionTap(ctx, m.groupValues[1].trim())
    }
}
