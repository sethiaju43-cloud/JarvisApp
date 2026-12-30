package com.jarvis.app

import android.content.Context

/** Sikhaye hue shabdon ki dictionary, phone mein */
object Heard {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("heard_words", Context.MODE_PRIVATE)

    fun words(ctx: Context): Map<String, String> = prefs(ctx).all.mapValues { it.value.toString() }

    fun learn(ctx: Context, heard: String, right: String) {
        if (heard.isNotBlank() && !heard.equals(right, true)) prefs(ctx).edit().putString(heard.lowercase(), right).apply()
    }

    /** Sikhane / dekhne / mitane wale hukm; kuch aur ho to null */
    fun command(ctx: Context, raw: String): String? {
        HeardLogic.teach(raw)?.let {
            learn(ctx, it.first, it.second)
            return "Yaad rakh liya 📒 \"${it.first}\" ka matlab \"${it.second}\""
        }
        val said = raw.trim().trimEnd('.', '?', '।').lowercase()
        if (said == "shabd dikhao" || said == "शब्द दिखाओ") {
            val all = words(ctx)
            return if (all.isEmpty()) "Abhi koi shabd nahi sikhaya."
            else all.entries.joinToString("\n") { "• ${it.key} → ${it.value}" }
        }
        if (said == "shabd bhool jao" || said == "शब्द भूल जाओ") {
            prefs(ctx).edit().clear().apply()
            return "Sikhaye hue saare shabd mita diye."
        }
        return null
    }

    /** AI ko batane ke liye */
    fun line(ctx: Context): String {
        val known = words(ctx).entries.take(30).joinToString("; ") { "'${it.key}' = '${it.value}'" }
        return "\nUser bolkar likhta hai, shabd galat ho sakte hain: sandarbh se matlab samjho, shak ho to ek chhota sawaal pucho." +
            (if (known.isEmpty()) "" else " User ke sikhaye shabd: $known.") + "\n"
    }
}
