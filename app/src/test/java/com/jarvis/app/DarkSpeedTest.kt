package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DarkSpeedTest {
    private fun cmd(s: String): FastCmd? = FastPhoneLogic.parse(s)

    private fun assertDark(s: String, a: FastAction) {
        val c = cmd(s)
        assertNotNull(s, c)
        assertEquals(s, FastTarget.DARK_MODE, c!!.target)
        assertEquals(s, a, c.action)
    }

    @Test fun darkOn() {
        for (s in listOf(
            "dark mode on karo", "dark theme kar do", "डार्क थीम ऑन करो", "ब्लैक थीम ऑन करो",
            "light mode off karo", "फोन का थीम चेंज कर दो डार्क थीम कर दो ठीक है"
        )) assertDark(s, FastAction.ON)
    }

    @Test fun darkOff() {
        for (s in listOf("dark mode band karo", "dark mode off karo", "light mode on karo", "डार्क मोड बंद करो", "light theme kar do"))
            assertDark(s, FastAction.OFF)
    }

    @Test fun darkStatus() {
        assertDark("dark mode on hai kya", FastAction.STATUS)
    }

    @Test fun notDarkCommands() {
        assertNull(cmd("dark mode kya hota hai"))
        assertNull(cmd("night light on karo"))
        assertNull(cmd("dark theme ka matlab batao"))
    }

    @Test fun oldCommandsUnchanged() {
        assertEquals(FastTarget.TORCH, cmd("torch jalao")!!.target)
        assertEquals(FastTarget.WIFI, cmd("wifi band karo")!!.target)
        assertEquals(FastAction.OFF, cmd("wifi band karo")!!.action)
    }

    @Test fun gptOssThinksLessForTools() {
        val oss = OpenAiToolAdapter.buildRequest("openai/gpt-oss-20b", "", listOf(ToolTurn.User("hi")), emptyList())
        assertEquals("low", oss.optString("reasoning_effort"))
        val other = OpenAiToolAdapter.buildRequest("llama-3.3-70b", "", listOf(ToolTurn.User("hi")), emptyList())
        assertFalse(other.has("reasoning_effort"))
    }
}
