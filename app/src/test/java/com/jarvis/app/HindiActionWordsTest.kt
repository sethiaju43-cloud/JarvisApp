package com.jarvis.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HindiActionWordsTest {

    @Test
    fun devanagariPhoneCommandsAreActions() {
        // aapka asli command jo pehle API tak bina "kaam" samjhe pahunch jata tha
        assertTrue(ActionWords.any("व्हाट्सएप ओपन करो जो पहले प्रोफाइल आएगा उसमें टाइप करो और उसमें हेलो लिखो"))
        assertTrue(ActionWords.any("यूट्यूब ओपन करो"))
        assertTrue(ActionWords.any("कैमरा खोलो"))
        assertTrue(ActionWords.any("टॉर्च चालू करो"))
        assertTrue(ActionWords.any("वॉल्यूम बढ़ाओ और गाना बजाओ"))
        assertTrue(ActionWords.any("स्क्रीनशॉट लो"))
        assertTrue(ActionWords.any("उस बटन पर क्लिक करो"))
    }

    @Test
    fun oldDevanagariWordsStillWork() {
        assertTrue(ActionWords.any("व्हाट्सएप खोल दो"))
        assertTrue(ActionWords.any("राहुल को कॉल करो"))
        assertTrue(ActionWords.any("अलार्म लगा दो"))
    }

    @Test
    fun plainHindiQuestionsAreNotActions() {
        assertFalse(ActionWords.any("तुम्हारा नाम क्या है"))
        assertFalse(ActionWords.any("आज का मौसम कैसा है"))
        assertFalse(ActionWords.any("भारत की राजधानी क्या है"))
    }
}
