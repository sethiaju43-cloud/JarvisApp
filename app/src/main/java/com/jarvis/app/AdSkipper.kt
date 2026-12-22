package com.jarvis.app

/**
 * Gaana chalane ke baad 15 minute tak YouTube par nazar: "Skip ad" button dikhte hi dabata hai.
 * Sirf tab jab YouTube saamne ho. Jo ad skip nahi ho sakta, use poora chalna padta hai.
 */
object AdSkipper {
    private const val YT = "com.google.android.youtube"
    @Volatile private var until = 0L
    private var worker: Thread? = null

    @Synchronized
    fun start() {
        until = System.currentTimeMillis() + 15 * 60_000L
        if (worker?.isAlive == true) return
        val t = Thread {
            while (System.currentTimeMillis() < until) {
                try {
                    val svc = JarvisAccessibilityService.instance ?: break
                    if (svc.rootInActiveWindow?.packageName?.toString() == YT) {
                        svc.clickTile(listOf("skip ads", "skip ad", "विज्ञापन छोड़ें"))
                    }
                    Thread.sleep(1200)
                } catch (e: InterruptedException) {
                    break
                } catch (e: Exception) {
                    try {
                        Thread.sleep(3000)
                    } catch (i: InterruptedException) {
                        break
                    }
                }
            }
        }
        t.isDaemon = true
        worker = t
        t.start()
    }
}
