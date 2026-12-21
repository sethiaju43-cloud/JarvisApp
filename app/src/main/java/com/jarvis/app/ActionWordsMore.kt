package com.jarvis.app

/**
 * ActionWords ki list mein jo phone-kaam ke shabd chhoot gaye the (silent, awaaz, batti, roshni, dark mode, jagana...).
 * Inke bina aise command "baat-cheet" ban jaate the aur AI sirf bol deta tha, kaam nahi karta tha.
 * Jaan-boojhkar jode-wale shabd rakhe hain (jaise "awaaz band", "silent kar"), taaki "uski awaaz achhi hai" jaisi baat-cheet phone-kaam na ban jaaye.
 */
object ActionWordsMore {
    private val words = listOf(
        "silent mode", "silent kar", "silent par", "silent pe", "silent me", "vibrate", "vibration mode", "mute",
        "awaaz band", "awaaz kam", "awaaz badh", "awaaz tez", "awaaz dheem", "awaaz dheere", "awaaz full", "awaaz zero",
        "batti jala", "batti bujha", "batti band", "batti on", "batti off", "bujha do", "bujhao",
        "roshni badh", "roshni kam", "roshni tez", "roshni dheem", "brightness",
        "dark mode", "dark theme", "black theme", "night theme", "light mode", "night mode", "rotate", "hotspot", "airplane", "flight mode", "do not disturb", "dnd",
        "jagana", "jaga do", "jagao", "jagaa do", "uthana subah",
        "साइलेंट", "वाइब्रेट", "म्यूट", "आवाज बंद", "आवाज कम", "आवाज बढ़", "आवाज़ बंद", "आवाज़ कम", "आवाज़ बढ़",
        "बत्ती जला", "बत्ती बुझा", "बत्ती बंद", "रोशनी बढ़", "रोशनी कम", "ब्राइटनेस", "डार्क मोड", "हॉटस्पॉट",
        "जगाना", "जगा दो", "जगाओ", "डार्क थीम", "ब्लैक थीम"
    )

    fun any(text: String): Boolean {
        val t = text.lowercase()
        return words.any { t.contains(it) }
    }
}
