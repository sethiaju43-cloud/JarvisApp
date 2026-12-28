package com.jarvis.app

/** Phone ka naksha: setting ka naam -> Android ki kaunsi screen (pure code) */
object SettingsMapLogic {
    data class Page(val title: String, val action: String, val names: List<String>)

    val PAGES = listOf(
        Page("Wi-Fi", "android.settings.WIFI_SETTINGS", listOf("wifi", "wi fi", "वाईफाई", "वाई फाई")),
        Page("Bluetooth", "android.settings.BLUETOOTH_SETTINGS", listOf("bluetooth", "ब्लूटूथ")),
        Page("Display", "android.settings.DISPLAY_SETTINGS", listOf("display", "brightness", "screen", "dark mode", "डिस्प्ले", "ब्राइटनेस", "स्क्रीन")),
        Page("Sound", "android.settings.SOUND_SETTINGS", listOf("sound", "ringtone", "volume", "साउंड", "रिंगटोन", "आवाज", "आवाज़")),
        Page("Battery", "android.intent.action.POWER_USAGE_SUMMARY", listOf("battery", "बैटरी")),
        Page("Battery saver", "android.settings.BATTERY_SAVER_SETTINGS", listOf("battery saver", "बैटरी सेवर")),
        Page("Storage", "android.settings.INTERNAL_STORAGE_SETTINGS", listOf("storage", "memory", "स्टोरेज", "मेमोरी")),
        Page("Apps", "android.settings.APPLICATION_SETTINGS", listOf("app", "apps", "ऐप", "एप")),
        Page("Location", "android.settings.LOCATION_SOURCE_SETTINGS", listOf("location", "gps", "लोकेशन")),
        Page("Security aur lock", "android.settings.SECURITY_SETTINGS", listOf("security", "lock", "password", "सिक्योरिटी", "लॉक", "पासवर्ड")),
        Page("Privacy", "android.settings.PRIVACY_SETTINGS", listOf("privacy", "प्राइवेसी")),
        Page("Language", "android.settings.LOCALE_SETTINGS", listOf("language", "bhasha", "भाषा", "लैंग्वेज")),
        Page("Keyboard", "android.settings.INPUT_METHOD_SETTINGS", listOf("keyboard", "कीबोर्ड")),
        Page("Date aur time", "android.settings.DATE_SETTINGS", listOf("date", "time", "date time", "समय", "तारीख", "टाइम")),
        Page("Accessibility", "android.settings.ACCESSIBILITY_SETTINGS", listOf("accessibility", "एक्सेसिबिलिटी")),
        Page("Airplane mode", "android.settings.AIRPLANE_MODE_SETTINGS", listOf("airplane", "airplane mode", "flight mode", "फ्लाइट मोड", "एरोप्लेन")),
        Page("Mobile network", "android.settings.DATA_ROAMING_SETTINGS", listOf("sim", "network", "mobile network", "mobile data", "सिम", "नेटवर्क", "डेटा")),
        Page("Notification access", "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS", listOf("notification access", "नोटिफिकेशन एक्सेस")),
        Page("Phone ke baare mein", "android.settings.DEVICE_INFO_SETTINGS", listOf("about", "about phone", "अबाउट")),
        Page("Developer options", "android.settings.APPLICATION_DEVELOPMENT_SETTINGS", listOf("developer", "developer options", "डेवलपर"))
    )

    private val SETTING = setOf("setting", "settings", "सेटिंग", "सेटिंग्स")
    private val VERB = setOf(
        "kahan", "kaha", "kidhar", "kholo", "khol", "open", "dikhao", "batao", "कहां", "कहाँ", "कहा", "किधर",
        "खोलो", "खोल", "ओपन", "दिखाओ", "बताओ"
    )
    private val FILLER = setOf(
        "jarvi", "जार्वी", "meri", "mera", "mere", "मेरी", "मेरा", "मेरे", "phone", "फोन", "ki", "ka", "की", "का", "ke", "के",
        "wali", "wala", "वाली", "वाला", "hai", "है", "karo", "करो", "do", "दो", "de", "दे", "mein", "में"
    )

    private fun words(text: String) = text.lowercase().split(' ', ',', '.', '?', '!', '।', '-').filter { it.isNotBlank() }

    fun wantsList(text: String): Boolean {
        val w = words(text)
        return w.size <= 4 && w.any { it in SETTING } && w.any { it == "naksha" || it == "नक्शा" }
    }

    /** Sirf tab jab vaakya mein setting ka naam ho aur baaki koi faltu shabd na ho ("whatsapp ki setting" AI ke paas) */
    fun find(text: String): Page? {
        val w = words(text)
        if (w.size > 9 || w.none { it in SETTING } || w.none { it in VERB }) return null
        val name = w.filter { it !in SETTING && it !in VERB && it !in FILLER }.joinToString(" ")
        return PAGES.firstOrNull { name in it.names }
    }
}
