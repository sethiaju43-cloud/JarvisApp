package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectControlTest {
    private fun w(s: String) = s.split(" ")

    @Test
    fun seedheCommand() {
        listOf("back", "back karo", "home par jao", "neeche scroll karo", "upar scroll karte raho".replace("karte ", ""),
            "recent apps dikhao", "send par tap karo", "settings click karo")
            .forEach { assertTrue(it, DirectControl.isControl(w(it))) }
        listOf("ruko", "stop", "bas karo", "ek minute ruko")
            .forEach { assertTrue(it, DirectControl.isStop(w(it))) }
    }

    @Test
    fun baatCheetAiKePaas() {
        listOf("home ka address batao", "paise back karne hain", "tap water ke fayde", "scroll painting kya hoti hai")
            .forEach { assertFalse(it, DirectControl.isControl(w(it))) }
        listOf("timer stop karo", "bus stop kahan hai")
            .forEach { assertFalse(it, DirectControl.isStop(w(it))) }
    }
}
