package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RamFixTest {
    @Test fun devanagariRamSpellings() {
        assertEquals(InfoKind.RAM, DeviceInfoLogic.parse("मेरा फोन का रेम कितना खाली है"))
        assertEquals(InfoKind.RAM, DeviceInfoLogic.parse("रैम कितनी फ्री है"))
        assertEquals(InfoKind.STORAGE, DeviceInfoLogic.parse("मेरा फोन का स्टोरेज कितना खाली है"))
        assertNull(DeviceInfoLogic.parse("रेम साफ करो"))
    }
}
