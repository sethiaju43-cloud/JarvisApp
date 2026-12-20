package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NegationGuardTest {
    @Test fun negatedPhoneCommandsAreBlocked() {
        for (s in listOf(
            "torch band mat karo", "wifi on mat karo", "volume kam mat karo", "torch nahi jalani",
            "mujhe torch nahi chahiye", "screenshot mat lo", "phone lock mat karo",
            "rahul ko call mat karo", "call mat karna", "don't turn off the torch"
        )) assertTrue(s, NegationGuard.blocks(s))
    }

    @Test fun normalCommandsStillRun() {
        for (s in listOf(
            "torch jalao", "torch band karo", "wifi on karo", "volume kam karo", "screenshot lo",
            "rahul ko call karo", "call utha lo", "alarm lagao kal subah 7 baje",
            "do not disturb on karo", "torch kyun nahi chal rahi", "wifi kaise on hota hai", "torch band karna mat bhoolna?"
        )) assertFalse(s, NegationGuard.blocks(s))
    }

    @Test fun chatWithoutCommandIsNotBlocked() {
        for (s in listOf("mera naam kya hai", "main nahi jaanta", "wifi nahi chal raha", "aaj mausam kaisa hai"))
            assertFalse(s, NegationGuard.blocks(s))
    }

    @Test fun contextSuffixIsIgnored() {
        assertFalse(NegationGuard.blocks("torch jalao\n\n[screen: mat khelo]"))
    }
}
