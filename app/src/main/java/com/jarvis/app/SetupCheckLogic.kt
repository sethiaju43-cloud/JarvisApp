package com.jarvis.app

/** "Pehli jaanch" ke hukm aur teen list ka likhna (pure code) */
object SetupCheckLogic {
    data class Door(val kaam: String, val open: Boolean, val chaabi: String)

    private val ASK = Regex(
        "^(?:(?:jarvi|जार्वी) )?(?:pehli jaanch(?: karo)?|पहली (?:जांच|जाँच)(?: करो)?|chaabi list|चाबी लिस्ट|" +
            "phone ka (?:naksha|register) (?:banao|dikhao)|फोन का (?:नक्शा|रजिस्टर) (?:बनाओ|दिखाओ)|" +
            "tum (?:is )?phone (?:mein|me) kya kar sakti ho|तुम (?:इस )?फोन में क्या कर सकती हो)$"
    )

    fun wants(text: String): Boolean =
        ASK.matches(text.lowercase().replace(Regex("[,.!?।]+"), " ").replace(Regex("\\s+"), " ").trim())

    fun format(doors: List<Door>, apps: Int, freeGb: String): String {
        val open = doors.filter { it.open }.joinToString("\n") { "• " + it.kaam }
        val shut = doors.filter { !it.open }.joinToString("\n") { "• " + it.kaam + " → " + it.chaabi }
        return "Malik, maine phone dekh liya 🧾\n\n✅ Ijazat mil chuki:\n" + open.ifEmpty { "• abhi koi nahi" } +
            "\n\n🔒 Ijazat do:\n" + shut.ifEmpty { "• kuch baaki nahi 🎉" } +
            "\n\n❌ Nahi hoga:\n• Phone ka lock kholna\n• Bank/password wali surakshit screen par kaam\n• App ko khole bina uske andar dekhna" +
            "\n\n📒 Register: " + apps + " apps, khali jagah " + freeGb + " GB.\nDobara dekhne ko bolo: \"pehli jaanch\""
    }
}
