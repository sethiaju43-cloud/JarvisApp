package com.jarvis.app

/** Jawab mein "kaam nahi hua" wali nishani ho to "error batao" ki list mein likhna hai (pure code) */
object FailNote {
    fun isFail(reply: String): Boolean = reply.contains("😕") || reply.startsWith("⚠️")

    fun line(user: String, reply: String): String =
        "user: " + user.take(80).replace("\n", " ") + " | jawab: " + reply.take(160).replace("\n", " ")
}
