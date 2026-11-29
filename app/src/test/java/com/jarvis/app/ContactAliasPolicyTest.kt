package com.jarvis.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactAliasPolicyTest {

    @After
    fun reset() {
        ContactAlias.resolver = null
    }

    private fun check(name: String, json: String): ToolDecision = ToolPolicy.check(ToolCall("c", name, JSONObject(json)))

    private fun confirm(d: ToolDecision): ToolDecision.Confirm {
        assertTrue("Confirm chahiye tha", d is ToolDecision.Confirm)
        return d as ToolDecision.Confirm
    }

    private fun install() {
        val items = listOf(Favorite(1, "Mummy", "9876543210"), Favorite(2, "Boss", "+919999999999"))
        ContactAlias.resolver = { n -> FavLogic.resolve(items, n) }
    }

    @Test
    fun callNicknameBecomesNumberButStillAsks() {
        install()
        val c = confirm(check("make_call", "{\"target\":\"Mummy\"}"))
        assertTrue(c.question.contains("Mummy (9876543210)"))
        assertTrue(c.question.contains("haan"))
        assertEquals("9876543210", c.call.args.getString("target"))
        assertEquals("ACTION: CALL 9876543210", ToolRegistry.legacyLine(c.call))
    }

    @Test
    fun smsNicknameBecomesNumber() {
        install()
        val c = confirm(check("send_sms", "{\"to\":\"boss\",\"message\":\"kal milte hain\"}"))
        assertTrue(c.question.contains("boss (+919999999999)"))
        assertTrue(c.question.contains("kal milte hain"))
        assertEquals("ACTION: SMS +919999999999 :: kal milte hain", ToolRegistry.legacyLine(c.call))
    }

    @Test
    fun whatsappNicknameBecomesNumber() {
        install()
        val c = confirm(check("whatsapp_send_message", "{\"to\":\"Mummy\",\"message\":\"hi\"}"))
        assertTrue(c.question.contains("Mummy (9876543210)"))
        assertEquals("ACTION: WHATSAPP 9876543210 :: hi", ToolRegistry.legacyLine(c.call))
    }

    @Test
    fun unknownNamesAndNumbersStayAsTheyAre() {
        install()
        val a = confirm(check("make_call", "{\"target\":\"Rahul\"}"))
        assertEquals("Rahul ko call lagaun? (haan / nahi)", a.question)
        assertEquals("Rahul", a.call.args.getString("target"))
        val b = confirm(check("make_call", "{\"target\":\"9876543210\"}"))
        assertEquals("9876543210 ko call lagaun? (haan / nahi)", b.question)
    }

    @Test
    fun withoutAHookNothingChanges() {
        ContactAlias.resolver = null
        val c = confirm(check("make_call", "{\"target\":\"Mummy\"}"))
        assertEquals("Mummy ko call lagaun? (haan / nahi)", c.question)
        assertEquals("ACTION: CALL Mummy", ToolRegistry.legacyLine(c.call))
    }

    @Test
    fun aBrokenHookIsIgnored() {
        ContactAlias.resolver = { throw IllegalStateException("kharab") }
        val c = confirm(check("make_call", "{\"target\":\"Mummy\"}"))
        assertEquals("Mummy ko call lagaun? (haan / nahi)", c.question)
    }

    @Test
    fun otherToolsAreNeverTouched() {
        install()
        val d = check("open_app", "{\"name\":\"Mummy\"}")
        assertTrue(d is ToolDecision.Allow)
        assertEquals("Mummy", (d as ToolDecision.Allow).call.args.getString("name"))
        val t = check("tap_text", "{\"text\":\"Boss\"}")
        assertTrue(t is ToolDecision.Allow)
        assertEquals("Boss", (t as ToolDecision.Allow).call.args.getString("text"))
    }

    @Test
    fun confirmationIsNeverSkippedForANickname() {
        install()
        // nickname se number mil jaye tab bhi call/SMS seedha nahi chalte
        for ((tool, json) in listOf(
            Pair("make_call", "{\"target\":\"Mummy\"}"),
            Pair("send_sms", "{\"to\":\"Mummy\",\"message\":\"hi\"}"),
            Pair("whatsapp_send_message", "{\"to\":\"Mummy\",\"message\":\"hi\"}")
        )) {
            val d = check(tool, json)
            assertFalse(tool, d is ToolDecision.Allow)
            assertTrue(tool, d is ToolDecision.Confirm)
        }
    }

    @Test
    fun learnedMacroStoresTheNumberNotTheNickname() {
        install()
        val c = confirm(check("make_call", "{\"target\":\"Mummy\"}"))
        // seekhne ke liye jo call yaad hota hai wo resolve hua number wala hai
        assertEquals("9876543210", c.call.args.getString("target"))
    }
}
