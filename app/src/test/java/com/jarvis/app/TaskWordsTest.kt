package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskWordsTest {
    @Test
    fun shabdKeAndarKaHissaNahiGinta() {
        assertEquals(1, TaskWords.countKinds("display settings kholo"))
        assertEquals(1, TaskWords.countKinds("badalo wallpaper kholo"))
    }

    @Test
    fun doAlagKaamGinta() {
        assertEquals(2, TaskWords.countKinds("youtube kholo gaana play karo"))
        assertEquals(2, TaskWords.countKinds("photo khicho, bhejo"))
        assertEquals(2, TaskWords.countKinds("video kholo full screen karo"))
    }
}
