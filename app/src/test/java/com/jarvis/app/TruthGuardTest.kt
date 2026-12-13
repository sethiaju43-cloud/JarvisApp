package com.jarvis.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TruthGuardTest {

    @Test
    fun claimAfterFailureIsReplacedWithTruth() {
        val r = TruthGuard.fix("Chat khul gayi, ho gaya!", "Tap nahi hua \uD83D\uDE15", true)
        assertTrue(r.startsWith("Pakka nahi ho paya"))
        assertTrue(r.contains("Tap nahi hua"))
    }

    @Test
    fun honestReplyIsLeftAlone() {
        val own = "Sorry, tap nahi ho paya, ek baar dekh lo"
        assertEquals(own, TruthGuard.fix(own, "Tap nahi hua \uD83D\uDE15", true))
    }

    @Test
    fun successStaysSuccess() {
        assertEquals("Ho gaya \u2705", TruthGuard.fix("Ho gaya \u2705", "Torch jala di", false))
    }

    @Test
    fun noLastResultMeansNoChange() {
        assertEquals("ho gaya", TruthGuard.fix("ho gaya", null, true))
        assertEquals("ho gaya", TruthGuard.fix("ho gaya", " ", true))
    }

    @Test
    fun claimDetection() {
        assertTrue(TruthGuard.claimsDone("Mitali ki chat khul gayi"))
        assertTrue(TruthGuard.claimsDone("Message bhej diya \u2705"))
        assertFalse(TruthGuard.claimsDone("Kaun sa kholun?"))
    }

    @Test
    fun softFailuresCountAsFailures() {
        assertTrue(TaskLogic.isFailure("Send dabaya, par pakka nahi hua, chat dekh lo"))
        assertTrue(TaskLogic.isFailure("\"X\" mila par khul nahi paya, ek baar tap kar do"))
        assertFalse(TaskLogic.isFailure("Torch jala di"))
        assertFalse(TaskLogic.isFailure("'Song' dabaa diya! \uD83D\uDC46"))
    }

    // ---- poora ToolAgent: model "ho gaya" bole par tool fail hua ----
    private class OneCallThenSay(private val say: String) : ToolLlm {
        var n = 0
        override fun next(turns: List<ToolTurn>, tools: List<ToolSpec>): ToolTurn.Model {
            n++
            return if (n == 1) {
                ToolTurn.Model("", listOf(ToolCall("1", "tap_text", JSONObject("{\"text\":\"X\"}"))), null)
            } else {
                ToolTurn.Model(say, emptyList(), null)
            }
        }
    }

    private class FixedRunner(private val out: String) : ToolRunner {
        override fun run(call: ToolCall): ToolOutput = ToolOutput(out)
    }

    private val hist = listOf("user" to "X dabao")

    @Test
    fun agentDoesNotLetModelLieAfterFailedTool() {
        val agent = ToolAgent(OneCallThenSay("Ho gaya, X dabaa diya"), FixedRunner("Tap nahi hua \uD83D\uDE15"))
        val r = agent.run(hist) as AgentResult.Done
        assertTrue(r.text.startsWith("Pakka nahi ho paya"))
    }

    @Test
    fun agentKeepsModelTextAfterSuccess() {
        val agent = ToolAgent(OneCallThenSay("Ho gaya, X dabaa diya"), FixedRunner("Tap ho gaya \u2705"))
        val r = agent.run(hist) as AgentResult.Done
        assertEquals("Ho gaya, X dabaa diya", r.text)
    }
}
