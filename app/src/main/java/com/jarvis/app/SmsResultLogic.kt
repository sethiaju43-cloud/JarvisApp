package com.jarvis.app

/** SMS ka asli nateeja phone code number mein deta hai, use aam bhasha mein badlo (pure code) */
object SmsResultLogic {
    const val OK = -1 // Activity.RESULT_OK

    fun line(label: String, code: Int): String = when (code) {
        OK -> "✅ $label ko SMS chala gaya"
        2 -> "😕 $label ko SMS nahi gaya: airplane mode ya radio band hai"
        4 -> "😕 $label ko SMS nahi gaya: network nahi hai"
        else -> "😕 $label ko SMS nahi gaya (balance, SMS pack ya SIM check karo). Code $code"
    }
}
