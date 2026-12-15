package com.jarvis.app

/**
 * Tap ke baad sach batane wala. Pehle "dabaa diya! \uD83D\uDC46" bina dekhe bol diya jata tha, chahe screen par kuch hua ho ya nahi.
 * Ab dabane se pehle aur baad ki screen ki pehchaan (text + checked/selected ki haalat) milate hain.
 * Android ka koi code nahi, JVM test mein chalta hai.
 */
object TapCheck {
    /** fingerprint 0 = pata nahi (accessibility band ya private app). null = bata nahi sakte, true = screen badli, false = nahi badli */
    fun changed(before: Int, after: Int): Boolean? {
        if (before == 0 || after == 0) return null
        return before != after
    }

    /**
     * result ki pehli line ko sach se jodta hai. Pehli line pehle se dikkat bata rahi ho to kuch nahi badalta.
     * Screen nahi badli: "pakka nahi ki tap ka asar hua" likhta hai (TaskLogic ise dikkat maanta hai, isliye model "ho gaya" nahi bol sakta).
     */
    fun withVerdict(result: String, changed: Boolean?): String {
        if (changed == null) return result
        val nl = result.indexOf('\n')
        val first = if (nl >= 0) result.substring(0, nl) else result
        val rest = if (nl >= 0) result.substring(nl) else ""
        if (TaskLogic.isFailure(first)) return result
        val f = first.trimEnd().removeSuffix("\uD83D\uDC46").trimEnd()
        return if (changed) {
            f + " (screen badli \u2713)" + rest
        } else {
            f + " par screen badli nahi, pakka nahi ki tap ka asar hua \uD83D\uDC40" + rest
        }
    }
}
