package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatSendLogicTest {
    @Test fun poora() = assertEquals(
        ChatSendLogic.Parts("व्हाट्सएप ओपन करो और मिताली का चैट ओपन करो", "है"),
        ChatSendLogic.parse("व्हाट्सएप ओपन करो और मिताली का चैट ओपन करो उसको है लिखकर सेंड करो ठीक है")
    )
    @Test fun sirfMessage() = assertEquals(ChatSendLogic.Parts("", "हाय"), ChatSendLogic.parse("हाय लिखकर सेंड करो"))
    @Test fun naamKo() = assertEquals(
        ChatSendLogic.Parts("मिताली सिटी", "हाय"),
        ChatSendLogic.direct("व्हाट्सएप ओपन करो और मिताली सिटी को हाय लिखकर सेंड करो")
    )
    @Test fun aurKuch() = assertNull(ChatSendLogic.parse("मिताली का चैट खोलो"))
}
