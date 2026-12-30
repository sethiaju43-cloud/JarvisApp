package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NameKeyTest {
    @Test
    fun spellingKaFarqChalta() {
        assertEquals(NameKey.of("Mitali Shetty"), NameKey.of("mitali setti"))
        assertNotEquals(NameKey.of("Mitali"), NameKey.of("Mithila"))
    }
}
