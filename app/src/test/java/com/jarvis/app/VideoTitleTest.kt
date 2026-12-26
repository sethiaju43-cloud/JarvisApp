package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoTitleTest {
    @Test
    fun sirfNaam() {
        assertEquals("Lab Setup", VideoTitle.clean("Lab Setup – 7 minutes, 44 seconds –  – Cyber Guard, verified"))
        assertEquals("Sea Scooter!", VideoTitle.clean("Sea Scooter! – play Short"))
        assertEquals("Kesariya", VideoTitle.clean("Kesariya - 4 minutes - play video"))
        assertEquals("Part 1 – Intro", VideoTitle.clean("Part 1 – Intro – 13 minutes, 2 seconds"))
    }
}
