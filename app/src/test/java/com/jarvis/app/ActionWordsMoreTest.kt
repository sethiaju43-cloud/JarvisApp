package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionWordsMoreTest {
    @Test fun missedPhoneCommandsAreNowActions() {
        for (s in listOf(
            "batti jalao", "awaaz band karo", "silent kar do", "phone silent par karo",
            "mujhe subah 5 baje jagana", "dark mode on karo", "roshni badhao", "mujhe 6 baje jaga do",
            "बत्ती जलाओ", "आवाज़ कम करो", "मुझे जगाना कल सुबह पांच बजे", "डार्क मोड ऑन करो"
        )) assertTrue(s, ActionWords.any(s))
    }

    @Test fun normalChatIsNotAnAction() {
        for (s in listOf(
            "uski awaaz bahut achhi hai", "kal raat neend nahi aayi", "roshni ka matlab kya hota hai",
            "batti ka bill kitna aata hai", "silent movie kaisi hoti hai", "mera naam kya hai", "tum kaun ho"
        )) assertFalse(s, ActionWords.any(s))
    }

    @Test fun oldWordsStillWork() {
        for (s in listOf("torch jalao", "wifi band karo", "youtube kholo")) assertTrue(s, ActionWords.any(s))
    }
}
