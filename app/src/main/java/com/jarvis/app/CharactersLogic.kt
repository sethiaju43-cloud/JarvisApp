package com.jarvis.app

/** Har 3D character ki apni chat/yaaddasht aur persona ka bina-Android hissa (JVM test mein chalta hai). */
object CharactersLogic {

    /** floating mein 3D ON ho aur Character 2 chuna ho to 2, warna hamesha 1 */
    fun active(floatOn: Boolean, floatSlot: Int): Int = if (floatOn && floatSlot == 2) 2 else 1

    /** Character 1 ke purane naam wahi rahe taaki purani chat/yaaddasht na khoye; Character 2 ke naye */
    fun chatPrefs(active: Int): String = if (active == 2) "jarvis_chat_c2" else "jarvis_chat"
    fun memPrefs(active: Int): String = if (active == 2) "jarvis_mem_c2" else "jarvis_mem"

    private fun oneLine(s: String, max: Int): String = s.replace(Regex("\\s+"), " ").trim().take(max)

    /** system prompt mein jodne wali line; naam aur persona dono khali ho to "" (jaisa pehle tha) */
    fun line(name: String, persona: String): String {
        val n = oneLine(name, 40)
        val p = oneLine(persona, 600)
        if (n.isEmpty() && p.isEmpty()) return ""
        val sb = StringBuilder()
        if (n.isNotEmpty()) sb.append("Tumhara naam ").append(n).append(" hai. ")
        if (p.isNotEmpty()) sb.append("Tumhara andaaz aur kirdaar: ").append(p.trimEnd('.', ' ')).append(". ")
        return sb.toString()
    }
}
