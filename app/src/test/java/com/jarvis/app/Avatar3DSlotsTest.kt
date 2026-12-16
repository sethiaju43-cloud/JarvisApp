package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Avatar3DSlotsTest {
    @Test fun clampOnlyOneOrTwo() {
        assertEquals(1, Avatar3DSlots.clamp(0))
        assertEquals(1, Avatar3DSlots.clamp(1))
        assertEquals(2, Avatar3DSlots.clamp(2))
        assertEquals(1, Avatar3DSlots.clamp(7))
    }

    @Test fun modelPaths() {
        assertEquals(1, Avatar3DSlots.slotForModelPath("/model/current.vrm"))
        assertEquals(2, Avatar3DSlots.slotForModelPath("/model/slot2.vrm"))
        assertNull(Avatar3DSlots.slotForModelPath("/model/../secret"))
        assertNull(Avatar3DSlots.slotForModelPath("/etc/passwd"))
    }

    @Test fun urlCarriesSlot() {
        assertEquals("https://appassets.jarvis.local/avatar3d/avatar.html?slot=2", Avatar3DSlots.url(2))
        assertEquals("https://appassets.jarvis.local/avatar3d/avatar.html?slot=1", Avatar3DSlots.url(9))
    }
}
