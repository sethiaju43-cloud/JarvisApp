package com.jarvis.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedLogicTest {

    private fun fb(id: String, cap: Int = 5) = FakeBackend(id, capability = cap)

    private fun ids(l: List<Backend>) = l.map { it.id }

    private val speeds = mapOf("a" to 1000L, "b" to 1200L, "c" to 1500L, "d" to 5000L, "e" to 1000L, "f" to 1000L, "g" to 1000L, "h" to 1000L, "w" to 100L)

    private fun sp(b: Backend): Long = speeds[b.id] ?: 3000L

    // ---------- pehchaan ----------

    @Test
    fun providerAndModelFromId() {
        assertEquals("gem", SpeedLogic.providerOf("gem|gemini-3.7-flash"))
        assertEquals("gemini-3.7-flash", SpeedLogic.modelOf("gem|gemini-3.7-flash"))
        assertEquals("local", SpeedLogic.providerOf("local"))
        assertEquals("", SpeedLogic.modelOf("local"))
    }

    @Test
    fun fastTasksAndBudgets() {
        for (t in listOf(Task.CHAT, Task.PHONE, Task.SEARCH)) assertTrue(t.name, SpeedLogic.fast(t))
        for (t in listOf(Task.REASONING, Task.CODE, Task.SUMMARIZE, Task.VISION)) assertFalse(t.name, SpeedLogic.fast(t))
        assertEquals(40_000L, SpeedLogic.budgetMs(Task.CHAT))
        assertEquals(45_000L, SpeedLogic.budgetMs(Task.PHONE))
        assertEquals(45_000L, SpeedLogic.budgetMs(Task.SEARCH))
        assertEquals(0L, SpeedLogic.budgetMs(Task.REASONING))
        assertEquals(0L, SpeedLogic.budgetMs(Task.SUMMARIZE))
    }

    @Test
    fun timeoutDetection() {
        assertTrue(SpeedLogic.isTimeoutText("Internet ya API mein dikkat hai. [SocketTimeoutException]"))
        assertTrue(SpeedLogic.isTimeoutText("the request timed out"))
        assertFalse(SpeedLogic.isTimeoutText("connection reset"))
        assertFalse(SpeedLogic.isTimeoutText(null))
        assertTrue(SpeedLogic.isTimeout(Outcome(false, "dikkat [SocketTimeoutException]", ErrKind.NETWORK)))
        assertFalse(SpeedLogic.isTimeout(Outcome(false, "connection reset", ErrKind.NETWORK)))
        // sirf NETWORK kind: server ke "timeout" jaise shabd par nahi
        assertFalse(SpeedLogic.isTimeout(Outcome(false, "upstream timeout", ErrKind.SERVER)))
    }

    @Test
    fun timeoutCooldownDependsOnHavingOtherProviders() {
        assertEquals(90_000L, SpeedLogic.timeoutCooldownMs(1))
        assertEquals(90_000L, SpeedLogic.timeoutCooldownMs(5))
        // akela provider: lambi rok nahi, warna ek timeout se sab band
        assertEquals(15_000L, SpeedLogic.timeoutCooldownMs(0))
    }

    // ---------- tez + baari-baari ----------

    @Test
    fun spreadRotatesAmongSimilarlyFastModels() {
        val list = listOf(fb("a"), fb("b"), fb("c"), fb("d"))
        assertEquals(listOf("a", "b", "c", "d"), ids(SpeedLogic.spread(list, { b -> sp(b) }, 0, 3)))
        assertEquals(listOf("b", "c", "a", "d"), ids(SpeedLogic.spread(list, { b -> sp(b) }, 1, 3)))
        assertEquals(listOf("c", "a", "b", "d"), ids(SpeedLogic.spread(list, { b -> sp(b) }, 2, 3)))
        assertEquals(listOf("a", "b", "c", "d"), ids(SpeedLogic.spread(list, { b -> sp(b) }, 3, 3)))
        assertEquals(listOf("c", "a", "b", "d"), ids(SpeedLogic.spread(list, { b -> sp(b) }, -1, 3)))
    }

    @Test
    fun spreadSortsBySpeedFirst() {
        val list = listOf(fb("c"), fb("a"), fb("d"), fb("b"))
        assertEquals(listOf("a", "b", "c", "d"), ids(SpeedLogic.spread(list, { b -> sp(b) }, 0, 3)))
    }

    @Test
    fun slowModelNeverJumpsAheadOfFastOnes() {
        val list = listOf(fb("d"), fb("a"), fb("b"))
        for (counter in 0..5) assertEquals("d", ids(SpeedLogic.spread(list, { b -> sp(b) }, counter, 3)).last())
    }

    @Test
    fun onlyFourRotateTogether() {
        val list = listOf(fb("a"), fb("e"), fb("f"), fb("g"), fb("h"))
        val r = ids(SpeedLogic.spread(list, { b -> sp(b) }, 1, 3))
        assertEquals(5, r.size)
        assertEquals("h", r.last()) // paanchwa rotation mein shamil nahi
        assertEquals(setOf("a", "e", "f", "g"), r.take(4).toSet())
    }

    @Test
    fun weakModelsStayBehindEvenIfFastest() {
        val list = listOf(fb("w", cap = 1), fb("a", cap = 5), fb("b", cap = 5))
        assertEquals(listOf("a", "b", "w"), ids(SpeedLogic.spread(list, { b -> sp(b) }, 0, 2)))
        // gap ke andar wala kamzor nahi maana jata (cap 3 >= 5 - 2)
        val near = listOf(fb("w", cap = 3), fb("a", cap = 5), fb("b", cap = 5))
        assertEquals("w", ids(SpeedLogic.spread(near, { b -> sp(b) }, 0, 2)).first())
    }

    @Test
    fun spreadHandlesTinyLists() {
        assertTrue(SpeedLogic.spread(emptyList(), { b -> sp(b) }, 0, 3).isEmpty())
        assertEquals(listOf("a"), ids(SpeedLogic.spread(listOf(fb("a")), { b -> sp(b) }, 7, 3)))
    }

    // ---------- planner ----------

    @Test
    fun plannerSpreadsPhoneAndChatButNotStrongTasks() {
        val ons = listOf(fb("a"), fb("b"), fb("c"))
        fun order(task: Task, counter: Int) = ids(RoutePlanner.order(task, RouteModes.AUTO, true, ons, null, false, false, { b -> sp(b) }, counter))
        assertEquals(listOf("a", "b", "c"), order(Task.PHONE, 0))
        assertEquals(listOf("b", "c", "a"), order(Task.PHONE, 1))
        assertEquals(listOf("c", "a", "b"), order(Task.CHAT, 2))
        // reasoning mein capability hi chalti hai, rotation nahi
        val strong = listOf(fb("a", cap = 3), fb("b", cap = 9), fb("c", cap = 5))
        assertEquals(listOf("b", "c", "a"), ids(RoutePlanner.order(Task.REASONING, RouteModes.AUTO, true, strong, null, false, false, { b -> sp(b) }, 5)))
    }

    @Test
    fun plannerWithoutSpeedInfoIsUnchanged() {
        val ons = listOf(fb("a"), fb("b"), fb("c"))
        assertEquals(listOf("a", "b", "c"), ids(RoutePlanner.order(Task.PHONE, RouteModes.AUTO, true, ons, null, false, false)))
        assertEquals(listOf("a", "b", "c"), ids(RoutePlanner.order(Task.CHAT, RouteModes.AUTO, true, ons, null, false, false)))
    }

    // ---------- Gemini thinking ----------

    private fun think(model: String, task: Task = Task.PHONE): JSONObject? = SpeedLogic.thinkingConfig(model, task)

    @Test
    fun gemini3GetsThinkingLevelLow() {
        assertEquals("low", think("gemini-3.7-flash")!!.getString("thinkingLevel"))
        assertEquals("low", think("gemini-3.5-flash")!!.getString("thinkingLevel"))
        assertEquals("low", think("gemini-3-flash-preview")!!.getString("thinkingLevel"))
        assertEquals("low", think("models/gemini-3.6-flash")!!.getString("thinkingLevel"))
    }

    @Test
    fun gemini25FlashGetsBudgetZero() {
        assertEquals(0, think("gemini-2.5-flash")!!.getInt("thinkingBudget"))
        assertEquals(0, think("models/gemini-2.5-flash-lite")!!.getInt("thinkingBudget"))
        assertFalse(think("gemini-2.5-flash")!!.has("thinkingLevel"))
    }

    @Test
    fun otherModelsAndHeavyTasksAreLeftAlone() {
        assertNull(think("gemini-2.5-pro")) // pro mein thinking band nahi ho sakti
        assertNull(think("gemini-1.5-flash"))
        assertNull(think("gemini-2.0-flash"))
        assertNull(think("gemma-3-27b-it"))
        assertNull(think("llama-3.3-70b-versatile"))
        assertNull(think("gemini-3.7-flash", Task.REASONING))
        assertNull(think("gemini-3.7-flash", Task.CODE))
        assertEquals("low", think("gemini-3.7-flash", Task.CHAT)!!.getString("thinkingLevel"))
        assertEquals("low", think("gemini-3.7-flash", Task.SEARCH)!!.getString("thinkingLevel"))
    }

    @Test
    fun applyThinkingCreatesOrExtendsGenerationConfig() {
        val empty = JSONObject()
        SpeedLogic.applyThinking(empty, "gemini-3.7-flash", Task.PHONE)
        assertEquals("low", empty.getJSONObject("generationConfig").getJSONObject("thinkingConfig").getString("thinkingLevel"))

        val body = JSONObject("{\"generationConfig\":{\"temperature\":0.3,\"maxOutputTokens\":800}}")
        SpeedLogic.applyThinking(body, "gemini-2.5-flash", Task.CHAT)
        val gc = body.getJSONObject("generationConfig")
        assertEquals(0.3, gc.getDouble("temperature"), 0.0001)
        assertEquals(800, gc.getInt("maxOutputTokens"))
        assertEquals(0, gc.getJSONObject("thinkingConfig").getInt("thinkingBudget"))

        // pehle se thinkingConfig ho to chhedte nahi
        val own = JSONObject("{\"generationConfig\":{\"thinkingConfig\":{\"thinkingLevel\":\"high\"}}}")
        SpeedLogic.applyThinking(own, "gemini-3.7-flash", Task.PHONE)
        assertEquals("high", own.getJSONObject("generationConfig").getJSONObject("thinkingConfig").getString("thinkingLevel"))

        // jis model/kaam ke liye kuch nahi, body waisi hi
        val untouched = JSONObject("{\"contents\":[]}")
        SpeedLogic.applyThinking(untouched, "llama-3.3-70b", Task.PHONE)
        assertFalse(untouched.has("generationConfig"))
        SpeedLogic.applyThinking(untouched, "gemini-3.7-flash", Task.REASONING)
        assertFalse(untouched.has("generationConfig"))
    }

    // ---------- sandesh ----------

    @Test
    fun switchNoteExplainsWhy() {
        val t = SpeedLogic.switchNote("Google Gemini · gemini-3.7-flash", "network", true)
        assertTrue(t.contains("dheema hai"))
        assertTrue(t.contains("doosre par ja rahi hoon"))
        val e = SpeedLogic.switchNote("Groq", "quota", false)
        assertTrue(e.contains("nahi chala (quota)"))
        assertFalse(SpeedLogic.switchNote("ACTION: LOCK | x\nOPEN: y", "r", true).contains("ACTION:"))
    }

    @Test
    fun secondsText() {
        assertEquals("0.9 sec", SpeedLogic.secText(900))
        assertEquals("2.5 sec", SpeedLogic.secText(2450))
        assertEquals("12.3 sec", SpeedLogic.secText(12345))
        assertEquals("0.0 sec", SpeedLogic.secText(0))
    }

    @Test
    fun speedTableSortsAndExplains() {
        val t = SpeedLogic.formatTable(listOf(
            SpeedRow("Gemini", "gemini-3.7-flash", 12000, true, "✅"),
            SpeedRow("Groq", "llama-3.3-70b", 900, true, "✅"),
            SpeedRow("Mistral", "mistral-small", 0, false, "❌ key galat"),
            SpeedRow("OpenRouter", "free-model", 2500, true, "✅")
        ))
        assertTrue(t.startsWith("⚡ Model speed test — sabse tez: Groq (0.9 sec)"))
        assertTrue(t.indexOf("Groq") < t.indexOf("OpenRouter"))
        assertTrue(t.indexOf("OpenRouter") < t.indexOf("Gemini"))
        assertTrue(t.indexOf("Gemini") < t.indexOf("Mistral"))
        assertTrue(t.contains("✅ Groq · llama-3.3-70b: 0.9 sec"))
        assertTrue(t.contains("🐢 Gemini · gemini-3.7-flash: 12.0 sec — dheema"))
        assertTrue(t.contains("❌ Mistral · mistral-small: ❌ key galat"))
        assertTrue(t.contains("chain mein neeche"))
    }

    @Test
    fun speedTableWhenAllGoodHasNoHintAndEmptyIsHandled() {
        val t = SpeedLogic.formatTable(listOf(SpeedRow("Groq", "x", 800, true, "✅")))
        assertFalse(t.contains("chain mein neeche"))
        assertTrue(SpeedLogic.formatTable(emptyList()).contains("Koi provider nahi"))
        val none = SpeedLogic.formatTable(listOf(SpeedRow("Groq", "", 0, false, "error")))
        assertFalse(none.contains("sabse tez"))
    }

    @Test
    fun speedCommandWords() {
        for (t in listOf("speed test", "Speed Test!", "jarvi speed test", "model speed", "model speed test", "speedtest", "models ki speed")) {
            assertTrue(t, SpeedLogic.isSpeedCommand(t))
        }
        for (t in listOf("speed badhao", "mera internet speed kya hai", "test karo", "", "namaste")) {
            assertFalse(t, SpeedLogic.isSpeedCommand(t))
        }
    }
}
