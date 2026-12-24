package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallLongTest {
    @Test fun longerCallSentences() {
        for (s in listOf("कॉल आ रहा है कॉल कट करो", "call aa raha hai usko kaat do", "कॉल कट करो"))
            assertEquals(s, CallKind.DECLINE, CallLogic.parse(s))
    }

    @Test fun longSentenceWithoutCallWordIsNotACall() {
        assertNull(CallLogic.parse("mere phone ka jo wifi hai wo band karo"))
    }
}
