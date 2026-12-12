package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LatinLogicTest {

    @Test
    fun loanwordsBecomeEnglish() {
        assertEquals("new", LatinLogic.loan("न्यू"))
        assertEquals("songs", LatinLogic.loan("सोंग्स"))
        assertEquals("youtube", LatinLogic.loan("युटुब"))
    }

    @Test
    fun nuktaDoesNotMatter() {
        // उड़िया: ड़ ek akshar (precomposed) ya ड + nukta, dono "odia"
        assertEquals("odia", LatinLogic.loan("\u0909\u095C\u093F\u092F\u093E"))
        assertEquals("odia", LatinLogic.loan("\u0909\u0921\u093C\u093F\u092F\u093E"))
        assertEquals("news", LatinLogic.loan("\u0928\u094D\u092F\u0942\u091C\u093C"))
    }

    @Test
    fun namesAreNotLoanwords() {
        assertNull(LatinLogic.loan("अरिजीत"))
        assertNull(LatinLogic.loan("मिताली"))
    }

    @Test
    fun apostrophesRemoved() {
        assertEquals("nyu song aega", LatinLogic.stripMarks("n'yu son'g a'ega"))
    }
}
