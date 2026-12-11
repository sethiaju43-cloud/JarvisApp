package com.jarvis.app

/**
 * WhatsApp ke chhote niyam. Is file mein Android ka koi code nahi hai,
 * isliye JVM unit tests mein seedha test hota hai.
 */
object WhatsAppLogic {
    /** Normal WhatsApp aur WhatsApp Business */
    val PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    private val SEND_LABELS = setOf("send", "भेजें", "भेजे", "भेजना")

    fun isWhatsAppPackage(pkg: String?): Boolean {
        if (pkg == null) return false
        return PACKAGES.contains(pkg)
    }

    /** Send button ka label (English ya Hindi). "Voice message" jaisa label Send nahi hai. */
    fun isSendLabel(label: String?): Boolean {
        if (label == null) return false
        val l = label.trim().trimEnd('.', '!', '।').lowercase()
        return SEND_LABELS.contains(l)
    }

    /** Ek hi naam ke kai contact hon to poochhne wala jawab */
    fun ambiguousMessage(names: List<String>): String {
        val list = names.take(4).joinToString(", ")
        return "Kai contact mile: " + list + ". Kisko bhejna hai? Poora naam batao 🙂"
    }
}
