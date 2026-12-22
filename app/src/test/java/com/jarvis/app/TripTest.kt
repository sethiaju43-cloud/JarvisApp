package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTest {
    private fun trip(s: String, from: String?, to: String?, mode: TripMode?) = assertEquals(s, Trip(from, to, mode), TripLogic.parse(s))

    @Test fun fullSentences() {
        trip("mujhe chennai se hyderabad train se jaana hai", "chennai", "hyderabad", TripMode.TRAIN)
        trip("main delhi se jaipur bus se jaane wala hun", "delhi", "jaipur", TripMode.BUS)
        trip("bike se hyderabad jaana hai", null, "hyderabad", TripMode.BIKE)
        trip("navigate to delhi", null, "delhi", null)
        trip("मुझे हैदराबाद जाना है और मेरे लिए लोकेशन बना दो ठीक है", null, "हैदराबाद", null)
        trip("मुझे चेन्नई से हैदराबाद ट्रेन से जाना है", "चेन्नई", "हैदराबाद", TripMode.TRAIN)
    }

    @Test fun missingThingsAreAsked() {
        val s = TripSession()
        val a = s.next("मुझे हैदराबाद जाना है", 0L)
        assertNotNull(a)
        assertNull(a!!.url)
        assertTrue(a.reply, a.reply.contains("kaise"))
        val b = s.next("बाइक से", 1000L)
        assertTrue(b!!.url!!, b.url!!.startsWith("google.navigation:q=") && b.url!!.endsWith("&mode=l"))
        assertNull(TripSession().next("abhi train mein jaane wala hun kisi dusri jagah par", 0L)!!.url)
    }

    @Test fun roadMapAfterDestinationReusesIt() {
        val s = TripSession()
        s.next("मुझे हैदराबाद जाना है", 0L)
        val b = s.next("मुझे बाइक से जाना है बाइक से इसलिए पूरा रोड मैप बना कर दो ना", 30_000L)
        assertTrue(b!!.url!!, b.url!!.endsWith("&mode=l"))
    }

    @Test fun anotherPlaceIsAskedNotGuessed() {
        val s = TripSession()
        s.next("hyderabad jaana hai", 0L)
        val r = s.next("abhi main train mein jaane wala hun kisi dusri jagah par", 1000L)
        assertNull(r!!.url)
        assertTrue(r.reply, r.reply.startsWith("Kahan"))
        trip("ghar jaana hai bike se", null, "home", TripMode.BIKE)
    }

    @Test fun otherSentencesAreLeftAlone() {
        for (s in listOf(
            "torch jalao", "jaane do", "mujhe so jana hai", "settings mein jana hai", "home jao", "back jao",
            "hyderabad nahi jaana", "train ka ticket kitna hai", "बस उसी को ओपन करना है", "youtube par gaana chalao",
            "mujhe neend aa rahi hai"
        )) assertNull(s, TripLogic.parse(s))
    }

    @Test fun unrelatedMessageDropsNothingAndIsNotCaught() {
        val s = TripSession()
        s.next("hyderabad jaana hai", 0L)
        assertNull(s.next("torch jalao", 1000L))
    }

    @Test fun darkModSpelling() {
        assertEquals(FastTarget.DARK_MODE, FastPhoneLogic.parse("डार्क मॉड ऑन")!!.target)
    }
}
