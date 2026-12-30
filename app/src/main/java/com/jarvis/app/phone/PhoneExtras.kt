package com.jarvis.app

import android.content.Context
import android.os.Looper

/*
 * Seedhe controllers ka ek hi darwaza: YouTube, "likho: ...", Enter, call uthao/kaato.
 * Sab ka pehchanne ka tareeka ExtrasLogic.kt mein hai (poore shabd dekhkar, ghalat trigger nahi).
 */
object PhoneExtras {

    fun handle(ctx: Context, text: String): String? {
        val app = ctx.applicationContext
        val tk = PhoneScanLogic.tokens(text.substringBefore("\n\n[").trim())
        if (!OthersWork.claims(tk) && YtSongLogic.isHere(tk)) return onWorker { VideoHonesty.afterPlay(text.substringBefore("\n\n["), YouTubeControl.playHere(app)) }
        val yt = YouTubeLogic.parse(text)
        if (yt != null) return onWorker { YouTubeControl.run(app, yt) }
        val ty = TypingLogic.parse(text)
        if (ty != null) return onWorker { typing(app, ty) }
        val call = CallLogic.parse(text)
        if (call != null) return onWorker { callControl(app, call) }
        return null
    }

    private fun onWorker(block: () -> String): String {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            var out: String? = null
            val th = Thread { out = block() }
            th.start()
            th.join(20000)
            return out ?: "Kar rahi hun, thoda ruko."
        }
        return block()
    }

    private fun typing(ctx: Context, cmd: TypeCmd): String {
        val svc = JarvisAccessibilityService.instance
            ?: return "Accessibility band hai, isliye likh nahi sakti. Settings → Accessibility → Jarvis ON karo."
        try {
            if (cmd.text.isNotEmpty() && !svc.typeText(cmd.text)) {
                return "Likhne ki jagah nahi mili. Pehle jahan likhna hai wahan tap karo 😕"
            }
            var enterMsg = ""
            if (cmd.enter) {
                Thread.sleep(250)
                enterMsg = if (svc.pressEnter()) " ⏎ Enter dabaya" else " (Enter nahi dab paya)"
            }
            return if (cmd.text.isEmpty()) "⏎" + enterMsg else "✍️ Likh diya: " + cmd.text.take(80) + enterMsg
        } catch (e: Exception) {
            ErrorLog.record(ctx, "typing", e)
            return "Likhte waqt dikkat aayi 😕"
        }
    }

    private fun callControl(ctx: Context, kind: CallKind): String {
        CallApi.act(ctx, kind)?.let { return it }
        val svc = JarvisAccessibilityService.instance
            ?: return "Accessibility band hai, isliye call ka button nahi daba sakti. Settings → Accessibility → Jarvis ON karo."
        return try {
            when (kind) {
                CallKind.ANSWER ->
                    if (svc.clickTile(listOf("answer", "accept call", "accept"))) "📞 Call uthane ka button dabaya"
                    else "Call uthane ka button nahi dikha 😕 (call screen par hona chahiye)"
                CallKind.DECLINE ->
                    if (svc.clickTile(listOf("decline", "reject call", "reject"))) "📵 Call reject ka button dabaya"
                    else if (svc.clickTile(listOf("end call", "hang up"))) "📵 Call kaatne ka button dabaya"
                    else "Call kaatne ka button nahi dikha 😕 (call screen par hona chahiye)"
            }
        } catch (e: Exception) {
            ErrorLog.record(ctx, "callctl", e)
            "Call ka button dabate waqt dikkat aayi 😕"
        }
    }
}
