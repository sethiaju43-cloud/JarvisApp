package com.jarvis.app

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * Phone Scan ka pure logic (Android ke bina, unit tested):
 * - kaunsa command bola gaya (poora vaakya dekhkar, shabd ke tukde nahi: "virus kya hota hai" scan nahi chalayega)
 * - app ke shak ki nishaniyan (asli antivirus nahi, sirf suspicious signs)
 * - security patch kitna purana, quick-settings tiles ki pehchaan
 */

enum class ScanCmd { SCAN, SECURITY, IMPROVE, SETUP, ERRORS, CLEAR_ERRORS, SELFTEST }

class AppFacts(
    val pkg: String,
    val label: String,
    val perms: Set<String>,
    val installer: String?,
    val a11yEnabled: Boolean,
    val adminActive: Boolean,
    val listenerEnabled: Boolean
)

object PhoneScanLogic {

    const val MAX_WORDS = 14

    private val FILLER: Set<String> = setOf(
        "karo", "kar", "do", "dena", "de", "please", "plz", "pls", "zara", "jarvis", "jarvi", "hey",
        "mera", "meri", "mere", "my", "ek", "abhi", "ab", "kijiye", "kijie", "karna",
        "करो", "कर", "दो", "प्लीज", "जार्विस", "जार्वी", "मेरा", "मेरी", "मेरे"
    )

    private val SCAN_CORES: Set<String> = setOf(
        "phone scan", "phone check", "phone ki jaanch", "phone jaanch", "phone ki jach", "phone report",
        "phone ki report", "device scan", "scan phone", "phone capability", "phone capabilities",
        "फोन स्कैन", "फ़ोन स्कैन", "फोन चेक", "फ़ोन चेक", "फोन की जांच", "फ़ोन की जांच", "फोन जांच"
    )

    private val SECURITY_CORES: Set<String> = setOf(
        "virus check", "malware check", "virus scan", "malware scan", "security check", "security scan",
        "phone safe hai", "phone safe hai kya", "phone safe", "phone secure hai", "phone surakshit hai",
        "hacker check", "suspicious apps", "suspicious app", "suspicious apps check", "spyware check",
        "virus dhundo", "वायरस चेक", "वायरस स्कैन", "मैलवेयर चेक", "फोन सुरक्षित है", "फोन सुरक्षित है क्या"
    )

    private val SELFTEST_CORES: Set<String> = setOf(
        "self test", "selftest", "full test", "system test", "self check", "apna test", "सेल्फ टेस्ट", "अपना टेस्ट", "पूरा टेस्ट"
    )

    fun tokens(text: String): List<String> =
        text.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }

    /** Poora message dekhkar command pehchano; kuch na mile to null (tab baat aage AI/baaki rules ke paas jaati hai) */
    fun parse(text: String): ScanCmd? {
        val raw = text.substringBefore("\n\n[").trim()
        val tk = tokens(raw)
        if (tk.isEmpty() || tk.size > MAX_WORDS) return null
        val set = tk.toSet()
        fun any(vararg w: String): Boolean = w.any { it in set }
        val padded = " " + tk.joinToString(" ") + " "
        val core = tk.filter { it !in FILLER }.joinToString(" ")

        val errWord = any("error", "errors", "crash", "एरर")
        if (errWord && any("saaf", "clear", "delete", "hatao", "mita", "mitao", "साफ")) return ScanCmd.CLEAR_ERRORS
        if (errWord && any("batao", "dikhao", "list", "log", "report", "last", "pichla", "pichle", "aaya", "aaye", "hua", "show", "बताओ", "दिखाओ")) {
            return ScanCmd.ERRORS
        }

        val voiceTalk = any("awaaz", "awaz", "voice", "speed", "dheere", "tez", "aavaz")
        if (!voiceTalk &&
            any("behtar", "improve", "sudhaar", "sudhar", "upgrade", "suggestion", "suggestions", "सुधार", "बेहतर") &&
            any("tum", "tu", "tumhe", "tumko", "tujhe", "aap", "apne", "jarvi", "jarvis", "you", "yourself", "khud", "तुम", "तुम्हें", "तुझे", "तुमको") &&
            any("kya", "kaise", "kuch", "suggestion", "suggestions", "batao", "सुझाव", "क्या", "कैसे")
        ) return ScanCmd.IMPROVE

        if (any("galti", "galtiyan", "mistake", "mistakes", "galat", "गलती", "गलतियां") &&
            any("meri", "mere", "mujhse", "mera", "my", "mujhe", "main", "मेरी", "मुझसे", "मुझे")
        ) return ScanCmd.SETUP
        if (core == "setup check" || core == "setup jaanch") return ScanCmd.SETUP

        val question = padded.contains(" kya hai ") || padded.contains(" kya hota ") ||
            any("matlab", "meaning", "what", "kaise", "kyun", "kyon")
        if (!question) {
            val bad = any("virus", "malware", "spyware", "hacker", "hack", "वायरस", "मैलवेयर")
            val act = any("check", "scan", "hai", "dhundo", "dhundh", "jaanch", "jach", "चेक", "स्कैन", "है", "ढूंढो")
            if (bad && act && tk.size <= 8) return ScanCmd.SECURITY
            if (core in SECURITY_CORES) return ScanCmd.SECURITY
        }
        if (core in SCAN_CORES) return ScanCmd.SCAN
        if (core in SELFTEST_CORES) return ScanCmd.SELFTEST
        return null
    }

    // ---------- app ke shak ki nishaniyan ----------

    private val TRUSTED_INSTALLERS: Set<String> = setOf(
        "com.android.vending", "com.google.android.feedback", "com.xiaomi.mipicks", "com.sec.android.app.samsungapps",
        "com.amazon.venezia", "com.huawei.appmarket", "com.heytap.market", "com.oppo.market", "com.vivo.appstore",
        "org.fdroid.fdroid"
    )

    private val SMS_PERMS: Set<String> = setOf(
        "android.permission.READ_SMS", "android.permission.RECEIVE_SMS", "android.permission.SEND_SMS",
        "android.permission.RECEIVE_MMS", "android.permission.RECEIVE_WAP_PUSH"
    )

    fun isTrustedInstaller(installer: String?): Boolean = installer != null && installer in TRUSTED_INSTALLERS

    fun riskReasons(f: AppFacts): List<String> {
        val r = ArrayList<String>()
        if (f.a11yEnabled) r.add("Accessibility chalu (screen padh aur tap kar sakti)")
        if (f.adminActive) r.add("Device admin hai (hatana mushkil ho sakta)")
        if (f.listenerEnabled) r.add("Notifications padh sakti (OTP bhi)")
        if (f.perms.any { it in SMS_PERMS }) r.add("SMS permission maangti")
        if ("android.permission.SYSTEM_ALERT_WINDOW" in f.perms) r.add("Dusri apps ke upar dikh sakti")
        if ("android.permission.REQUEST_INSTALL_PACKAGES" in f.perms) r.add("Naye apps install kar sakti")
        if ("android.permission.READ_CALL_LOG" in f.perms) r.add("Call log padh sakti")
        return r
    }

    fun riskScore(f: AppFacts): Int {
        var s = 0
        if (f.a11yEnabled) s += 5
        if (f.adminActive) s += 5
        if (f.listenerEnabled) s += 3
        if (f.perms.any { it in SMS_PERMS }) s += 3
        if ("android.permission.SYSTEM_ALERT_WINDOW" in f.perms) s += 2
        if ("android.permission.REQUEST_INSTALL_PACKAGES" in f.perms) s += 2
        if ("android.permission.READ_CALL_LOG" in f.perms) s += 2
        val sideloaded = !isTrustedInstaller(f.installer)
        if (sideloaded && s > 0) s += 2
        if (!sideloaded) s /= 2
        return s
    }

    fun riskLabel(score: Int): String = when {
        score >= 8 -> "⛔ zyada shak"
        score >= 5 -> "⚠️ dhyan do"
        else -> ""
    }

    // ---------- security patch ----------

    /** "2025-10-05" jaisi tarikh ab se kitne mahine purani; padh na paye to null */
    fun patchAgeMonths(patch: String?, nowMs: Long): Int? {
        if (patch.isNullOrBlank()) return null
        return try {
            val d = LocalDate.parse(patch.trim())
            val now = java.time.Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()
            ChronoUnit.MONTHS.between(d, now).toInt()
        } catch (e: Exception) {
            null
        }
    }

    // ---------- quick settings tiles ----------

    private val TILE_WORDS: List<Pair<String, List<String>>> = listOf(
        "Hotspot" to listOf("hotspot", "tethering", "हॉटस्पॉट"),
        "Wi-Fi" to listOf("wi-fi", "wifi", "वाई-फ़ाई", "वाई-फाई"),
        "Bluetooth" to listOf("bluetooth", "ब्लूटूथ"),
        "Mobile data" to listOf("mobile data", "cellular", "मोबाइल डेटा"),
        "Airplane mode" to listOf("airplane", "aeroplane", "flight mode", "फ्लाइट"),
        "Torch" to listOf("flashlight", "torch", "टॉर्च", "फ्लैशलाइट"),
        "Auto-rotate" to listOf("auto-rotate", "auto rotate", "rotation", "ऑटो रोटेट"),
        "Do not disturb" to listOf("do not disturb", "dnd", "डू नॉट"),
        "Location" to listOf("location", "लोकेशन"),
        "Battery saver" to listOf("battery saver", "power saving", "बैटरी सेवर"),
        "NFC" to listOf("nfc")
    )

    val TILE_NAMES: List<String> = TILE_WORDS.map { it.first }

    /** Screen ke text mein kaunse tiles dikhe (naam ki list) */
    fun matchTiles(screenText: String): List<String> {
        val t = screenText.lowercase(Locale.ROOT)
        return TILE_WORDS.filter { p -> p.second.any { t.contains(it) } }.map { it.first }
    }
}
