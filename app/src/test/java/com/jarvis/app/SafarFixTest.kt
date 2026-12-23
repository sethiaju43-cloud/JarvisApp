package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SafarFixTest {
    @Test fun otherWorkIsNotStolenByTravel() {
        for (s in listOf(
            "kal 5 baje office jaana hai yaad dilana", "mujhe kal subah school jaana hai alarm lagao",
            "10 minute baad yaad dilao market jaana hai", "yaad rakhna mujhe sunday ko delhi jaana hai",
            "todo mein jodo bank jaana hai", "mummy ko sms bhejo main train se aa raha hun jaana hai",
            "rahul ko message bhejo kal mumbai jaana hai", "market jana hai yaad dilana",
            "udisa jaane wala gaana play karo", "kal market jaana tha", "mujhe school jaana padta hai",
            "कल ऑफिस जाना है याद दिलाना"
        )) assertNull(s, TripLogic.parse(s))
    }

    @Test fun travelStillWorks() {
        assertNotNull(TripLogic.parse("bike se hyderabad jaana hai"))
        assertEquals(Trip("chennai", "hyderabad", TripMode.TRAIN), TripLogic.parse("chennai se hyderabad train se jaana hai"))
        assertEquals(Trip(null, "delhi", TripMode.TRAIN), TripLogic.parse("5 baje train se delhi jaana hai"))
    }
}
