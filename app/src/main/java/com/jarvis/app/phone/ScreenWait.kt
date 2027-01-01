package com.jarvis.app

/** Tay samay rukne ki jagah: screen taiyaar hote hi aage badho, dheeme phone par zyada ruko. */
object ScreenWait {
    fun until(timeoutMs: Long, stepMs: Long = 200L, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (true) {
            if (check()) return true
            if (System.currentTimeMillis() >= end) return false
            try {
                Thread.sleep(stepMs)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                return false
            }
        }
    }
}
