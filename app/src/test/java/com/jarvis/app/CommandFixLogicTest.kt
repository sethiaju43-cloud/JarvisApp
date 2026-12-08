package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandFixLogicTest {

    private fun ws(s: String) = CommandFixLogic.wantsScreen(s, s.split(" ").filter { it.isNotBlank() })

    @Test
    fun screenReadingStillWorks() {
        assertTrue(ws("screen padho"))
        assertTrue(ws("ye padhो"))
        assertTrue(ws("kya likha hai"))
        assertTrue(ws("ye number kiska hai"))
        assertTrue(ws("kya dikh raha hai"))
        assertTrue(ws("is number par call karo number call"))
    }

    @Test
    fun normalQuestionsAreNotScreenReads() {
        assertFalse(ws("padhai ke baare mein batao"))
        assertFalse(ws("padhाई ke baare mein batao"))
        assertFalse(ws("mujhe padhao"))
        assertFalse(ws("taj mahal kisne banwaya aur kiska tha"))
        assertFalse(ws("aaj ka mausam batao"))
    }

    @Test
    fun wipeNeedsExactWords() {
        assertTrue(CommandFixLogic.isWipeCommand(listOf("bhool", "jao")))
        assertTrue(CommandFixLogic.isWipeCommand(listOf("sab", "bhool", "jao")))
        assertFalse(CommandFixLogic.isWipeCommand(listOf("password", "bhool", "jaoता", "hun")))
        assertFalse(CommandFixLogic.isWipeCommand(listOf("mai", "ye", "baat", "bhool", "jao")))
        assertFalse(CommandFixLogic.isWipeCommand(listOf("bhool", "gaya")))
    }

    @Test
    fun yesWords() {
        assertTrue(CommandFixLogic.isYes(listOf("haan")))
        assertTrue(CommandFixLogic.isYes(listOf("हाँ", "kar", "do")))
        assertFalse(CommandFixLogic.isYes(listOf("nahi")))
        assertFalse(CommandFixLogic.isYes(listOf("haan", "par", "pehle", "ye", "batao")))
    }

    @Test
    fun musicHint() {
        assertTrue(CommandFixLogic.hasMusicHint("यूट्यूब पर गाना चलाओ"))
        assertTrue(CommandFixLogic.hasMusicHint("gaana chalu karo"))
        assertFalse(CommandFixLogic.hasMusicHint("कैलकुलेटर चलाओ"))
    }

    @Test
    fun wholeWordControl() {
        assertTrue(CommandFixLogic.hasWord(listOf("home", "jao"), "home"))
        assertFalse(CommandFixLogic.hasWord(listOf("homeवर्क", "dikhao"), "home"))
        assertFalse(CommandFixLogic.hasWord(listOf("feedback", "do"), "back"))
    }

    @Test
    fun ambiguousContacts() {
        assertNull(CommandFixLogic.ambiguousNames(emptyList()))
        assertNull(CommandFixLogic.ambiguousNames(listOf(Pair("Ram", 4), Pair("Ramesh", 3))))
        assertNull(CommandFixLogic.ambiguousNames(listOf(Pair("Ramesh", 3), Pair("Ramesh", 3))))
        val a = CommandFixLogic.ambiguousNames(listOf(Pair("Ramesh", 3), Pair("Ramkishan", 3), Pair("Rohan", 2)))
        assertNotNull(a)
        assertEquals(listOf("Ramesh", "Ramkishan"), a)
    }
}
