package com.jarvis.app

/*
 * Fast Phone ka pure logic (Android ke bina, unit tested):
 * "hotspot on karo", "wifi band", "bluetooth chalu hai kya", "brightness 50" jaise chhote commands ko
 * poora vaakya dekhkar (shabd ke tukde nahi) pehchano. Kuch bhi shak ho to null: tab baat purane tareeke (AI) ke paas jaati hai.
 */

enum class FastAction { ON, OFF, STATUS, SET, UP, DOWN }

enum class FastTarget(val label: String, val tiles: List<String>) {
    HOTSPOT("Hotspot", listOf("hotspot", "mobile hotspot", "portable hotspot", "tethering", "हॉटस्पॉट")),
    WIFI("Wi-Fi", listOf("wi-fi", "wifi", "wlan", "internet", "वाई-फ़ाई", "वाई-फाई")),
    BLUETOOTH("Bluetooth", listOf("bluetooth", "ब्लूटूथ")),
    MOBILE_DATA("Mobile data", listOf("mobile data", "cellular data", "mobile network", "मोबाइल डेटा")),
    AIRPLANE("Airplane mode", listOf("airplane", "aeroplane", "flight mode", "flight", "विमान", "फ्लाइट")),
    DND("Do not disturb", listOf("do not disturb", "dnd", "डू नॉट डिस्टर्ब")),
    ROTATION("Auto-rotate", listOf("auto-rotate", "auto rotate", "rotation", "rotate", "ऑटो रोटेट")),
    LOCATION("Location", listOf("location", "gps", "लोकेशन")),
    NFC("NFC", listOf("nfc")),
    BATTERY_SAVER("Battery saver", listOf("battery saver", "power saving", "power saver", "बैटरी सेवर")),
    BRIGHTNESS("Brightness", emptyList()),
    TORCH("Torch", listOf("torch", "flashlight", "टॉर्च")),
    DARK_MODE("Dark mode", listOf("dark mode", "dark theme", "डार्क मोड", "डार्क थीम")),
    VOLUME("Volume", emptyList())
}

class FastCmd(val target: FastTarget, val action: FastAction, val level: Int = -1)

/**
 * Ek setting ka "pata": Settings ke kaunse page/panel kholne hain (pehle wala pehle) aur wahan switch ke
 * naam kya ho sakte hain. Intent ke naam "component:package/class" ho to seedha wo screen.
 */
class SettingSpec(val labels: List<String>, val intents: List<String>)

object FastPhoneLogic {

    private val PET_NAMES = setOf("darling", "डार्लिंग", "jaan", "जान", "jarvi", "jarvis", "जार्विस", "yaar", "यार")

    private val ON_WORDS = setOf(
        "on", "ऑन", "ओन", "chalu", "चालू", "start", "enable", "enabled", "shuru", "शुरू", "chalao", "चलाओ",
        "kholo", "खोलो", "khol", "खोल", "laga", "lagao", "लगाओ", "activate", "jala", "jalao", "जला", "जलाओ"
    )
    private val OFF_WORDS = setOf(
        "off", "ऑफ", "ओफ", "band", "bandh", "बंद", "बन्द", "stop", "disable", "disabled", "bujha", "bujhao",
        "बुझाओ", "hata", "hatao", "हटाओ"
    )
    private val DO_VERBS = setOf("karo", "kar", "kardo", "kijiye", "kijie", "करो", "कर", "कीजिए", "कीजिये", "do", "दो", "dena")
    private val ASK_WORDS = setOf("kya", "क्या", "status", "hai", "है", "kitni", "kitna", "कितनी", "कितना", "level", "percent")
    private val BLOCK = setOf(
        "settings", "setting", "सेटिंग", "सेटिंग्स", "password", "pass", "speed", "name", "naam", "connect", "connected",
        "kaise", "kyun", "kyon", "why", "how", "kab", "when", "list", "history", "number",
        "hota", "hoti", "hote", "matlab", "meaning", "what", "batao", "bata",
        "aur", "phir", "fir", "then", "and", "और", "फिर"
    )
    private val MAX_SET = setOf("max", "maximum", "full", "puri", "poori", "pura", "पूरी", "फुल", "मैक्स")
    private val MIN_SET = setOf("min", "minimum", "lowest", "मिन")
    private val HIGH_SET = setOf("high", "हाई", "हाइ", "ऊंची", "unchi")
    private val LOW_SET = setOf("low", "लो", "dim")
    private val UNDO_A = setOf("wapas", "वापस", "pehle", "पहले", "pichla", "पिछला", "pichli", "पिछली", "purana", "पुराना")
    private val UNDO_B = setOf("jaisa", "jaise", "jaisi", "जैसा", "जैसे", "जैसी", "wala", "wali", "वाला", "वाली", "undo")
    private val NUM_FILL = setOf("karo", "kar", "do", "kardo", "करो", "कर", "दो", "percent", "percentage", "प्रतिशत", "par", "पर", "set", "kijiye", "dena", "tak", "तक")
    private val MUTE_SET = setOf("mute", "म्यूट", "chup", "चुप", "silent", "साइलेंट")
    private val NOT_TORCH = setOf("night", "mode", "backlight", "बैकलाइट", "traffic", "led", "नाइट")
    private val DOWN_SET = setOf("kam", "ghata", "ghatao", "low", "dim", "down", "dheema", "dhima", "कम", "घटाओ")
    private val UP_SET = setOf("zyada", "jyada", "badha", "badhao", "badhana", "high", "up", "increase", "tez", "ज्यादा", "ज़्यादा", "बढ़ाओ", "तेज")

    private fun isHotspot(t: String): Boolean =
        t == "hotspot" || t == "tethering" || t == "हॉटस्पॉट" || (t.startsWith("हॉट") && t.contains("स्प")) || (t.startsWith("हाट") && t.contains("स्प"))

    private fun isWifi(t: String): Boolean =
        t == "wifi" || t == "wlan" || t.startsWith("वाई") || t.startsWith("वाय") || t.startsWith("वाइ") || t == "वीफी"

    private fun numberOf(tk: List<String>): Int? {
        for (t in tk) {
            if (t.isNotEmpty() && t.all { Character.isDigit(it) }) {
                val v = t.map { Character.digit(it, 10) }.joinToString("").toIntOrNull()
                if (v != null && v in 0..100) return v
            }
        }
        return null
    }

    fun parse(text: String): FastCmd? {
        val raw = text.substringBefore("\n\n[").trim()
        // "और डार्लिंग टॉर्च ऑन करो": shuru ka "और" aur pyaar wale naam command ka hissa nahi
        val tk = PhoneScanLogic.tokens(raw)
            .filterNot { it in PET_NAMES }
            .dropWhile { it == "aur" || it == "और" }
        if (OthersWork.claims(tk)) return null
        if (tk.isNotEmpty()) DarkModeLogic.parse(tk)?.let { return it }
        if (tk.isEmpty() || tk.size > 8) return null
        if (tk.any { it in BLOCK }) return null
        val s = tk.toSet()
        fun any(vararg w: String): Boolean = w.any { it in s }

        val found = ArrayList<FastTarget>()
        if (tk.any { isHotspot(it) } || (any("hot") && any("spot"))) found.add(FastTarget.HOTSPOT)
        else if (tk.any { isWifi(it) } ||
            (any("wi", "wy", "वी", "वि", "वाई", "वाय", "वाइ") && any("fi", "फी", "फि", "फाई", "फाय", "फाइ"))
        ) found.add(FastTarget.WIFI)
        if (any("bluetooth", "bluetoth", "ब्लूटूथ") || (any("blue") && any("tooth")) || tk.any { it.startsWith("ब्लू") }) found.add(FastTarget.BLUETOOTH)
        val internetWord = any("internet", "इंटरनेट") && found.none { it == FastTarget.WIFI || it == FastTarget.HOTSPOT }
        if (any("data", "डेटा", "डाटा", "mobiledata") || (any("net", "नेट") && any("mobile", "मोबाइल")) || internetWord) {
            found.add(FastTarget.MOBILE_DATA)
        }
        if (any("airplane", "aeroplane", "flight", "flightmode", "फ्लाइट", "एयरप्लेन")) found.add(FastTarget.AIRPLANE)
        if (any("dnd", "disturb") || tk.any { it.startsWith("डिस्टर्ब") }) found.add(FastTarget.DND)
        if (any("rotate", "rotation", "autorotate", "रोटेट", "रोटेशन")) found.add(FastTarget.ROTATION)
        if (any("location", "gps", "लोकेशन", "जीपीएस")) found.add(FastTarget.LOCATION)
        if (any("nfc", "एनएफसी")) found.add(FastTarget.NFC)
        if (any("saver", "saving", "सेवर")) found.add(FastTarget.BATTERY_SAVER)
        if (any("brightness", "ब्राइटनेस", "brightnes")) found.add(FastTarget.BRIGHTNESS)
        val lightWord = any("light", "लाइट") && tk.size <= 5 && tk.none { it in NOT_TORCH } &&
            (tk.any { it in ON_WORDS } || tk.any { it in OFF_WORDS })
        if (any("torch", "टॉर्च", "flashlight", "फ्लैशलाइट", "tourch", "फ्लैश") || lightWord) found.add(FastTarget.TORCH)
        if (any("volume", "वॉल्यूम", "वॉलयूम", "वोल्यूम", "साउंड", "sound")) found.add(FastTarget.VOLUME)
        if (found.size != 1) return null
        val t = found[0]

        val on = tk.any { it in ON_WORDS }
        val off = tk.any { it in OFF_WORDS }
        val doVerb = tk.any { it in DO_VERBS }
        val ask = tk.any { it in ASK_WORDS }
        if (ask && !doVerb) return FastCmd(t, FastAction.STATUS)

        if (t == FastTarget.BRIGHTNESS) {
            val n = numberOf(tk)
            return when {
                n != null -> FastCmd(t, FastAction.SET, n)
                tk.any { it in MAX_SET } -> FastCmd(t, FastAction.SET, 100)
                tk.any { it in MIN_SET } -> FastCmd(t, FastAction.SET, 5)
                tk.any { it in HIGH_SET } -> FastCmd(t, FastAction.SET, 85)
                tk.any { it in LOW_SET } -> FastCmd(t, FastAction.SET, 20)
                tk.any { it in DOWN_SET } -> FastCmd(t, FastAction.DOWN)
                tk.any { it in UP_SET } -> FastCmd(t, FastAction.UP)
                else -> null
            }
        }
        if (t == FastTarget.VOLUME) {
            val n = numberOf(tk)
            return when {
                n != null -> FastCmd(t, FastAction.SET, n)
                tk.any { it in MUTE_SET } -> FastCmd(t, FastAction.OFF)
                tk.any { it in MAX_SET } -> FastCmd(t, FastAction.SET, 100)
                tk.any { it in MIN_SET } -> FastCmd(t, FastAction.SET, 10)
                tk.any { it in DOWN_SET } -> FastCmd(t, FastAction.DOWN)
                tk.any { it in UP_SET } -> FastCmd(t, FastAction.UP)
                else -> null
            }
        }
        if (on == off) return null
        return FastCmd(t, if (on) FastAction.ON else FastAction.OFF)
    }

    /** Jin settings ko Settings page ke switch se badla ja sakta hai. Baaki (rotate, brightness...) null */
    fun specFor(t: FastTarget): SettingSpec? = when (t) {
        FastTarget.WIFI -> SettingSpec(
            listOf("wi-fi", "wifi", "use wi-fi", "wlan"),
            listOf("android.settings.panel.action.WIFI", "android.settings.WIFI_SETTINGS")
        )
        FastTarget.BLUETOOTH -> SettingSpec(
            listOf("bluetooth", "use bluetooth"),
            listOf("android.settings.BLUETOOTH_SETTINGS")
        )
        FastTarget.MOBILE_DATA -> SettingSpec(
            listOf("mobile data", "cellular data"),
            listOf("android.settings.panel.action.INTERNET_CONNECTIVITY", "android.settings.DATA_ROAMING_SETTINGS")
        )
        FastTarget.AIRPLANE -> SettingSpec(
            listOf("airplane mode", "aeroplane mode", "flight mode"),
            listOf("android.settings.AIRPLANE_MODE_SETTINGS", "android.settings.WIRELESS_SETTINGS")
        )
        FastTarget.LOCATION -> SettingSpec(
            listOf("use location", "location services", "location"),
            listOf("android.settings.LOCATION_SOURCE_SETTINGS")
        )
        FastTarget.NFC -> SettingSpec(
            listOf("nfc", "use nfc"),
            listOf("android.settings.panel.action.NFC", "android.settings.NFC_SETTINGS")
        )
        FastTarget.HOTSPOT -> SettingSpec(
            // "tethering" jaan-bujhkar nahi: usse USB/Bluetooth tethering ka switch dab sakta hai
            listOf("portable wi-fi hotspot", "portable hotspot", "mobile hotspot", "personal hotspot", "wi-fi hotspot", "hotspot"),
            listOf(
                "android.settings.TETHER_SETTINGS",
                "component:com.android.settings/com.android.settings.TetherSettings",
                "android.settings.WIRELESS_SETTINGS"
            )
        )
        FastTarget.BATTERY_SAVER -> SettingSpec(
            listOf("battery saver", "power saving mode", "power saving", "use battery saver"),
            listOf("android.settings.BATTERY_SAVER_SETTINGS")
        )
        FastTarget.DND -> SettingSpec(
            listOf("do not disturb", "use do not disturb"),
            listOf("android.settings.ZEN_MODE_SETTINGS")
        )
        else -> null
    }

    /** "pehle jaisa karo", "wapas pehle wali", "undo" */
    fun isUndo(text: String): Boolean {
        val tk = PhoneScanLogic.tokens(text.substringBefore("\n\n["))
        if (tk.isEmpty() || tk.size > 6) return false
        if (tk.any { it == "call" || it == "कॉल" }) return false
        if (tk.contains("undo")) return true
        return tk.any { it in UNDO_A } && tk.any { it in UNDO_B }
    }

    /** Sirf ek number ("4% कर दो", "60 karo"): pichli brightness/volume ke liye. Nahi to null */
    fun numberOnly(text: String): Int? {
        val tk = PhoneScanLogic.tokens(text.substringBefore("\n\n["))
        if (tk.isEmpty() || tk.size > 4) return null
        var n: Int? = null
        for (t in tk) {
            if (t.all { Character.isDigit(it) }) {
                if (n != null) return null
                val v = t.map { Character.digit(it, 10) }.joinToString("").toIntOrNull() ?: return null
                if (v !in 0..100) return null
                n = v
            } else if (t !in NUM_FILL) {
                return null
            }
        }
        return n
    }

    /** Tool ke "setting" naam se target (brightness alag tool hai) */
    fun targetByKey(k: String): FastTarget? = when (k.lowercase().trim()) {
        "hotspot" -> FastTarget.HOTSPOT
        "wifi", "wi-fi" -> FastTarget.WIFI
        "bluetooth" -> FastTarget.BLUETOOTH
        "mobile_data", "mobile data", "data" -> FastTarget.MOBILE_DATA
        "airplane", "airplane_mode" -> FastTarget.AIRPLANE
        "dnd", "do_not_disturb" -> FastTarget.DND
        "rotation", "auto_rotate" -> FastTarget.ROTATION
        "location", "gps" -> FastTarget.LOCATION
        "nfc" -> FastTarget.NFC
        "battery_saver" -> FastTarget.BATTERY_SAVER
        else -> null
    }

    /** Brightness 0..100 percent ko naye percent mein badlo (UP/DOWN 15 point) */
    fun nextBrightness(curPercent: Int, a: FastAction, level: Int): Int = when (a) {
        FastAction.SET -> level
        FastAction.UP -> curPercent + 15
        FastAction.DOWN -> curPercent - 15
        else -> curPercent
    }.coerceIn(1, 100)

    fun percentTo255(p: Int): Int = (p.coerceIn(1, 100) * 255 / 100).coerceIn(1, 255)

    fun percentFrom255(v: Int): Int = (v.coerceIn(0, 255) * 100 / 255)
}
