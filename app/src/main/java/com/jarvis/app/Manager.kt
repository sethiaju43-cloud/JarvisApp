package com.jarvis.app

import android.content.Context

/** Manager: sabse pehle darwaze par. Jo kaam jis ustad ka hai, sirf usi ko deta hai. */
object Manager {
    fun handle(context: Context, raw: String): String? {
        val job = JobDesk.pick(raw) ?: return null
        val text = JobDesk.clean(raw)
        val reply = when (job) {
            Job.MANA -> NegationGuard.REPLY
            Job.TODO, Job.YAAD -> FeatureCommands.handle(context, text)
            Job.SAFAR -> TripPlanner.handle(context, text)
            Job.JAANKARI -> PhoneInfo.handle(context, text)
        }
        if (reply != null) Brain.noteLocal(context, raw, reply.take(200))
        return reply
    }
}
