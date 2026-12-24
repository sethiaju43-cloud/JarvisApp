package com.jarvis.app

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class YaadTextTest {
    private fun msg(s: String): String =
        (ReminderLogic.parse(s, 1_800_000_000_000L, TimeZone.getTimeZone("Asia/Kolkata")) as ReminderCommand.Add).message

    @Test fun extraWordsAreRemoved() {
        assertEquals("मार्केट जाना है", msg("6:20 पर मुझे मार्केट जाना है याद दिला देना ठीक है"))
        assertEquals("दवाई लेनी है", msg("8 बजे दवाई लेनी है याद दिला दो ठीक है"))
        assertEquals("market jaana hai", msg("9 baje market jaana hai yaad dila dena theek hai"))
    }

    @Test fun normalWordsStay() {
        assertEquals("dawai leni hai", msg("5 baje dawai leni hai yaad dilana"))
    }
}
