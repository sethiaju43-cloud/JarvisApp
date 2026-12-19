package com.jarvis.app

import android.content.Intent

/**
 * Paise/bank wale app tabhi khulein jab user ne saaf naam leke "kholo" bola ho.
 * "phone par hotspot on karo" jaisi baat se PhonePe kabhi nahi khulega.
 * Android ke Intent ke alawa baaki logic JVM test mein chal sakta hai.
 */
object PayGuard {
    /** CommandHandler.handle har baar yahan user ki baat likh deta hai */
    @Volatile
    var lastUserText: String = ""

    private val PREFIXES = listOf(
        "com.phonepe", "com.google.android.apps.nbu.paisa", "net.one97.paytm", "in.org.npci",
        "com.dreamplug", "com.mobikwik", "com.freecharge", "com.bharatpe", "com.google.android.apps.walletnfcrel"
    )
    private val NAMES = listOf(
        "phonepe", "phone pe", "phonepay", "फोनपे", "फोन पे", "paytm", "पेटीएम", "पे टीएम",
        "gpay", "google pay", "गूगल पे", "जीपे", "जी पे", "bhim", "भीम", "cred", "क्रेड",
        "upi", "यूपीआई", "bank", "बैंक", "mobikwik", "freecharge", "bharatpe", "sbi", "hdfc", "icici", "axis", "kotak"
    )
    private val OPEN_W = listOf("kholo", "khol", "open", "ओपन", "खोल")
    private val SETTING_W = setOf(
        "on", "off", "ऑन", "ऑफ", "चालू", "बंद", "band", "chalu", "hotspot", "हॉटस्पॉट", "wifi", "वाईफाई",
        "bluetooth", "ब्लूटूथ", "airplane", "aeroplane", "एयरप्लेन", "torch", "टॉर्च", "volume", "वॉल्यूम", "brightness"
    )
    private val SPLIT = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    fun isMoneyPackage(pkgIn: String?): Boolean {
        val pkg = (pkgIn ?: "").lowercase()
        if (pkg.isEmpty()) return false
        if (pkg.contains("bank") || pkg.contains("upi") || pkg.contains("wallet")) return true
        return PREFIXES.any { pkg.startsWith(it) }
    }

    /** User ne paise wala app saaf naam leke kholne ko kaha? ("phone par hotspot on karo" = nahi) */
    fun explicitRequest(textIn: String): Boolean {
        val t = textIn.lowercase()
        if (t.isBlank()) return false
        val toks = t.split(SPLIT).filter { it.isNotEmpty() }.toSet()
        if (toks.any { it in SETTING_W }) return false
        return NAMES.any { t.contains(it) } && OPEN_W.any { t.contains(it) }
    }

    /** Launch se pehle: paise wala app aur saaf kehna nahi to rok ka message, warna null */
    fun blockMessage(i: Intent): String? {
        val pkg = i.component?.packageName ?: i.`package`
        if (!isMoneyPackage(pkg)) return null
        if (explicitRequest(lastUserText)) return null
        return "Ye paise wala app hai, isliye bina saaf bole nahi kholungi. Kholna ho to bolo: 'PhonePe kholo' (app ka naam aur kholo)."
    }
}
