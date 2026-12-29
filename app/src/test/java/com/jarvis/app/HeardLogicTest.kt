package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeardLogicTest {
    @Test fun sikhana() = assertEquals("city" to "Sethi", HeardLogic.teach("yaad rakho City matlab Sethi"))
    @Test fun hindi() = assertEquals("सिटी" to "सेठी", HeardLogic.teach("याद रखो सिटी मतलब सेठी है"))
    @Test fun aamBaat() = assertNull(HeardLogic.teach("yaad rakho doodh lana hai"))
    @Test fun poorashabd() = assertEquals(
        "मिताली सेठी को, सिटीज़न नहीं",
        HeardLogic.apply("मिताली सिटी को, सिटीज़न नहीं", mapOf("सिटी" to "सेठी"))
    )
}
