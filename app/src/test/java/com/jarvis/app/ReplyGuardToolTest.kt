package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyGuardToolTest {
    private val fakeClaim = "Dark theme on kar di, jaan! 🌙✨\nTumhara phone ab dark mode mein chalta hai—yeh aankhon ko bhi thoda rest milta hai! 😊"

    @Test fun claimWithoutToolIsCorrected() {
        for (u in listOf("डार्क थीम ऑन करो", "dark theme on karo", "silent kar do"))
            assertTrue(u, ReplyGuard.guard(u, fakeClaim).startsWith("Ye kaam maine kiya nahi"))
    }

    @Test fun questionIsNotTouched() {
        assertEquals(fakeClaim, ReplyGuard.guard("dark theme kya hota hai", fakeClaim))
    }

    @Test fun honestDenialIsKept() {
        val deny = "Ye mujhse nahi ho paya, sorry"
        assertEquals(deny, ReplyGuard.guard("dark theme on karo", deny))
    }
}
