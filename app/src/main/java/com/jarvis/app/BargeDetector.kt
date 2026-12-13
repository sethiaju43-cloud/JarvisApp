package com.jarvis.app

/**
 * Beech mein tokne ka faisla. Mic ki awaaz ka zor (rms) frame-dar-frame deta hai aur ye batata hai ki user bolna shuru kiya ya nahi.
 *
 * Pehle sirf shuru ke 600 ms ka ausat lekar uska 2.2 guna threshold banta tha. Kahani jaisi lambi, utaar-chadhav wali awaaz mein
 * Jarvi ki apni tez lines usse upar chali jati thi aur wo khud ko "user bola" samajh kar rukk jati thi (aur mic chalu ho jata tha).
 *
 * Ab Jarvi ki apni awaaz ka sabse tez level yaad rakha jata hai (dheere dheere bhulta hai), aur user tabhi maana jata hai jab awaaz
 * us se kaafi tez ho aur kuch der tak rahe. Android ka koi code nahi, JVM test mein chalta hai.
 */
class BargeDetector(
    private val calibFrames: Int = 30,
    private val factor: Double = 1.7,
    private val floor: Double = 1500.0,
    private val needLoud: Int = 12,
    private val decay: Double = 0.997
) {
    private var own = 0.0
    private var n = 0
    private var loud = 0

    /** true = user bol raha hai. Har 20 ms ke frame ka rms yahan do. */
    fun feed(rms: Double): Boolean {
        if (n < calibFrames) {
            own = maxOf(own, rms)
            n++
            return false
        }
        val thr = maxOf(own * factor, floor)
        if (rms > thr) {
            loud++
        } else {
            loud = maxOf(0, loud - 1)
            own = maxOf(own * decay, rms)
        }
        return loud >= needLoud
    }
}
