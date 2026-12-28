package com.jarvis.app

import android.content.Context

/** Manager: sabse pehle darwaze par. Jo kaam jis ustad ka hai, sirf usi ko deta hai. */
object Manager {
    fun handle(context: Context, raw: String): String? {
        val job = JobDesk.pick(raw) ?: return null
        val text = JobDesk.clean(raw)
        val reply = when (job) {
            Ustad.MANA -> NegationGuard.REPLY
            Ustad.TODO, Ustad.YAAD, Ustad.SHANT, Ustad.SANDESH, Ustad.DRIVING, Ustad.COPY -> FeatureCommands.handle(context, text)
            Ustad.JAANCH -> SetupCheck.report(context)
            Ustad.FILE -> FileFind.find(context, text)
            Ustad.SAFAR -> TripPlanner.handle(context, text)
            Ustad.JAANKARI -> PhoneInfo.handle(context, text)
        }
        // Notification/message ka text kabhi AI ki yaaddasht mein nahi jata
        if (reply != null) Brain.noteLocal(context, raw, if (job == Ustad.SANDESH || job == Ustad.COPY || job == Ustad.FILE) "(local jawab diya gaya)" else reply.take(200))
        return reply
    }
}
