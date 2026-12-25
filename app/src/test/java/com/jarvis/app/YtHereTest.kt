package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YtHereTest {
    private fun here(s: String) = YtSongLogic.isHere(PhoneScanLogic.tokens(s))

    @Test
    fun jahanKhadiHo() {
        assertTrue(here("तुम जहां पर खड़े हो वही वाला गाना प्ले करो"))
        assertTrue(here("jahan khadi ho wahi wala gaana chalao"))
        assertTrue(here("yahan wala video play karo"))
    }

    @Test
    fun doosreVaakyaNahi() {
        assertFalse(here("यूट्यूब में केसरिया गाना प्ले करो"))
        assertFalse(here("yahan padho"))
        assertFalse(here("koi gaana bajao"))
        assertFalse(here("jahan khadi ho wahan gaana band karo"))
    }
}
