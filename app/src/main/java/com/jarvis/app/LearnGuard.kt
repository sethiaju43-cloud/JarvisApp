package com.jarvis.app

/** Kaunsa kaam yaad NA karein: bhejne wale (galat aadmi ko dobara na jaye) aur jinka jawab galti wala ho */
object LearnGuard {
    private val SEND = listOf("bhej", "send", "भेज", "सेंड")
    private val BAD = listOf("(error)", "rest par", "api key", "pakka nahi", "nahi ho paya", "nahi mila")

    fun skip(command: String, reply: String): Boolean =
        SEND.any { command.lowercase().contains(it) } || BAD.any { reply.lowercase().contains(it) }
}
