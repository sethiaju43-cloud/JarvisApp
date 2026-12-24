package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Hazri register: switch, YouTube aur call wale ustad sirf apne kaam par haath uthayein. */
class UstadHazriTest {
    @Test fun otherPeoplesWorkIsLeftAlone() {
        for (s in listOf(
            "mummy ko message bhejo torch band karke sona", "papa ko whatsapp karo ki wifi band hai",
            "rahul ko sms bhejo volume kam karo", "amit ko message karo youtube par gaana chalao",
            "gemini se poocho volume kam karo", "likho torch jalao", "type karo wifi band karo",
            "मम्मी को मैसेज भेजो टॉर्च बंद करके सोना"
        )) {
            assertNull(s, FastPhoneLogic.parse(s))
            assertNull(s, YouTubeLogic.parse(s))
            assertNull(s, CallLogic.parse(s))
        }
    }

    @Test fun switchExpert() {
        assertEquals(FastTarget.TORCH, FastPhoneLogic.parse("torch jalao")?.target)
        assertEquals(FastTarget.WIFI, FastPhoneLogic.parse("wifi band karo")?.target)
        assertEquals(FastTarget.VOLUME, FastPhoneLogic.parse("volume kam karo")?.target)
    }

    @Test fun youtubeExpert() {
        assertNotNull(YouTubeLogic.parse("udisa ka song play karo"))
        assertNotNull(YouTubeLogic.parse("youtube par arijit singh ke gaane lagao"))
    }

    @Test fun callExpert() {
        assertEquals(CallKind.ANSWER, CallLogic.parse("call utha lo"))
        assertEquals(CallKind.DECLINE, CallLogic.parse("call kaat do"))
    }
}
