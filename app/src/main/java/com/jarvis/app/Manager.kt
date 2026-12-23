package com.jarvis.app

import android.content.Context

/** Manager: sabse pehle darwaze par. Jo kaam jis ustad ka hai, sirf usi ko deta hai. */
object Manager {
    fun handle(context: Context, raw: String): String? {
        val job = JobDesk.pick(raw) ?: return null
        val text = JobDesk.clean(raw)
        val reply = when (job) {
            Ustad.MANA -> NegationGuard.REPLY
            Ustad.TODO, Ustad.YAAD -> FeatureCommands.handle(context, text)
            Ustad.SAFAR -> TripPlanner.handle(context, text)
            Ustad.JAANKARI -> PhoneInfo.handle(context, text)
        }
        if (reply != null) Brain.noteLocal(context, raw, reply.take(200))
        return reply
    }
}
