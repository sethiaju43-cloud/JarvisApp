package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Lehar1Test {
    @Test fun phoneLagaoMeansCall() {
        assertEquals("ACTION: CALL mummy", CallPhrase.parse("mummy ko phone lagao"))
        assertEquals("ACTION: CALL rahul", CallPhrase.parse("mujhe rahul ko phone karo"))
        assertNull(CallPhrase.parse("phone silent karo"))
        assertNull(CallPhrase.parse("mummy ko phone"))
    }

    @Test fun cameraAndCallRules() {
        assertEquals("ACTION: SELFIE", OfflineCommands.parse("selfie lo"))
        assertEquals("ACTION: PHOTO", OfflineCommands.parse("photo kheencho"))
        assertTrue(OfflineCommands.parse("selfie wali photo bhejo") != "ACTION: SELFIE")
        assertEquals("ACTION: CALL rahul", OfflineCommands.parse("rahul ko call karo"))
        assertEquals("ACTION: CALL emergency", OfflineCommands.parse("emergency call karo"))
        val mute = OfflineCommands.parse("call mute karo")
        assertTrue(mute == null || !mute.startsWith("ACTION: CALL"))
        val spk = OfflineCommands.parse("call speaker par karo")
        assertTrue(spk == null || !spk.startsWith("ACTION: CALL"))
    }

    @Test fun youtubeLagao() {
        val c = YouTubeLogic.parse("youtube par arijit singh ke gaane lagao")
        assertNotNull(c)
        assertEquals(YtKind.SEARCH_PLAY, c!!.kind)
        assertTrue(c.query, c.query.contains("arijit singh"))
        assertFalse(c.query.contains("lagao"))
    }

    @Test fun ringerPhrases() {
        assertEquals("silent", (LocalSkillsLogic.parse("phone silent par karo") as LocalCmd.Ringer).mode)
        assertEquals("silent", (LocalSkillsLogic.parse("silent kar do") as LocalCmd.Ringer).mode)
        assertEquals("normal", (LocalSkillsLogic.parse("ringer normal karo") as LocalCmd.Ringer).mode)
        assertNull(LocalSkillsLogic.parse("silent movie kaisi hoti hai"))
    }

    @Test fun deviceInfo() {
        assertEquals(InfoKind.STORAGE, DeviceInfoLogic.parse("storage kitni bachi hai"))
        assertEquals(InfoKind.STORAGE, DeviceInfoLogic.parse("phone mein kitni jagah bachi hai"))
        assertEquals(InfoKind.RAM, DeviceInfoLogic.parse("ram kitni free hai"))
        assertEquals(InfoKind.MODEL, DeviceInfoLogic.parse("mera phone ka model kya hai"))
        assertEquals(InfoKind.MODEL, DeviceInfoLogic.parse("android version kya hai"))
        assertNull(DeviceInfoLogic.parse("storage clean karo"))
        assertNull(DeviceInfoLogic.parse("ram free karo"))
        assertNull(DeviceInfoLogic.parse("aaj ka mausam kaisa hai"))
    }
}
