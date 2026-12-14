package com.jarvis.app

enum class CallDecision { ALLOW, REJECT, SILENCE }

/**
 * Aane wali call ka faisla: Yume ke CallRules ka Bharat wala roop (+91, 140 wale telemarketer). Android ka koi code nahi, JVM test mein chalta hai.
 * Contacts ke number hamesha aate hain. Anjaan number: prefix ya list mein ho to block, raat ko chup, warna aane do.
 */
object CallRules {

    private fun clean(number: String): String =
        number.replace(" ", "").replace("-", "").replace("(", "").replace(")", "")

    /**
     * "140, 1800;+92" -> ["140", "1800", "+92"]. Bahut chhote prefix (jaise "9") chhod diye jaate hain, warna saare mobile number block ho jaate.
     * "+" se shuru ho to kam se kam 2 ank (country code), warna kam se kam 3 ank.
     */
    fun list(csv: String): List<String> {
        return csv.split(',', ';', ' ', '\n').map { clean(it.trim()) }.filter { s ->
            if (s.isEmpty()) {
                false
            } else if (s.startsWith("+")) {
                s.length - 1 >= 2
            } else {
                s.length >= 3
            }
        }
    }

    /** Bharat ka number jaise log dial karte hain: +91 / 0091 / 91 / 0 hata kar 10 ank */
    fun national(number: String): String {
        val n = clean(number)
        return when {
            n.startsWith("+91") -> n.substring(3)
            n.startsWith("0091") -> n.substring(4)
            n.startsWith("91") && n.length == 12 -> n.substring(2)
            n.startsWith("0") && n.length == 11 -> n.substring(1)
            else -> n
        }
    }

    /** hour (0-23) raat ke dauran hai? from > to ho to aadhi raat paar karta hai (jaise 22 se 7) */
    fun inNight(hour: Int, from: Int, to: Int): Boolean {
        if (from == to) return false
        return if (from < to) hour in from until to else (hour >= from || hour < to)
    }

    /**
     * known = number contacts mein hai. canKnowContacts = Contacts permission mili hai (nahi mili to hum "anjaan" ka andaza nahi laga sakte,
     * isliye raat ko chup karne wala niyam tab nahi chalta).
     */
    fun decide(
        number: String,
        known: Boolean,
        blockPrefixes: List<String>,
        blockNumbers: List<String>,
        silenceUnknownAtNight: Boolean,
        canKnowContacts: Boolean,
        hourNow: Int,
        nightFrom: Int = 22,
        nightTo: Int = 7
    ): CallDecision {
        if (known) return CallDecision.ALLOW
        val n = clean(number)
        val nat = national(n)
        if (blockPrefixes.any { it.isNotEmpty() && (nat.startsWith(it) || n.startsWith(it)) }) return CallDecision.REJECT
        if (nat.isNotEmpty()) {
            val blocked = blockNumbers.map { national(it) }.filter { it.isNotEmpty() }
            if (nat in blocked) return CallDecision.REJECT
        }
        if (silenceUnknownAtNight && canKnowContacts && inNight(hourNow, nightFrom, nightTo)) return CallDecision.SILENCE
        return CallDecision.ALLOW
    }
}
