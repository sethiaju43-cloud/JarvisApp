package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class CallDeclineTest {
    @Test fun kaatWordsEndTheCall() {
        for (s in listOf("call kaat do", "call kat do", "call disconnect karo", "phone kaat do", "call cut karo"))
            assertEquals(s, CallKind.DECLINE, CallLogic.parse(s))
    }

    @Test fun answerStillWorks() {
        assertEquals(CallKind.ANSWER, CallLogic.parse("call utha lo"))
    }
}
