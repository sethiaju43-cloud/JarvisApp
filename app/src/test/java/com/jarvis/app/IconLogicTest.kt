package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class IconLogicTest {

    @Test
    fun oneEnabledIsCurrent() {
        assertEquals("red", IconLogic.currentId(listOf("red")))
    }

    @Test
    fun noneEnabledMeansDefault() {
        assertEquals(IconLogic.DEFAULT_ID, IconLogic.currentId(emptyList()))
    }

    @Test
    fun manyEnabledMeansDefault() {
        assertEquals(IconLogic.DEFAULT_ID, IconLogic.currentId(listOf("red", "blue")))
    }
}
