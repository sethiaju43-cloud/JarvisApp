package com.jarvis.app

/** Contact naam milane ke liye: Hindi se bani spelling ("setti") aur asli ("Shetty") ko ek jaisa banata hai. */
object NameKey {
    fun of(s: String): String {
        var k = s.lowercase().filter { it.isLetterOrDigit() }
        k = k.replace("sh", "s").replace("ee", "i").replace("oo", "u").replace("y", "i").replace("w", "v")
        return k.replace(Regex("(.)\\1+"), "$1")
    }
}
