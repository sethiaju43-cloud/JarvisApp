package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedRouterTest {

    private var clock = 0L
    private val health = HealthTracker { clock }
    private val notes = ArrayList<String>()

    private class Probe(
        override val id: String,
        private val outcome: Outcome,
        private val onCall: () -> Unit = {}
    ) : Backend {
        var calls = 0
        override val label: String get() = "P-$id"
        override val isLocal: Boolean = false
        override val supportsVision: Boolean = false
        override val supportsSearch: Boolean = false
        override val capability: Int = 5
        override fun call(req: RouterRequest): Outcome {
            calls++
            onCall()
            return outcome
        }
    }

    private fun core() = RouterCore(health) { }

    private fun req(task: Task = Task.PHONE) = RouterRequest(task, listOf(Pair("user", "hi")), "sys", "sys")

    private fun fail(kind: ErrKind = ErrKind.OTHER, text: String = "x") = Outcome(false, text, kind)

    @Test
    fun budgetStopsASlowChain() {
        val slow = { clock += 30_000L }
        val p1 = Probe("p1|m", fail(), slow)
        val p2 = Probe("p2|m", fail(), slow)
        val p3 = Probe("p3|m", Outcome(true, "ok"), slow)
        val res = core().run(listOf(p1, p2, p3), req(), 2, { false }, 40_000L, null, { clock })
        // 2 model ne 60 sec kha liye: teesra try hi nahi hua
        assertEquals(1, p1.calls)
        assertEquals(1, p2.calls)
        assertEquals(0, p3.calls)
        assertFalse(res.ok)
        assertEquals(2, res.failedBefore.size)
        assertTrue(res.notes.any { it.contains("Samay seema") })
    }

    @Test
    fun withoutABudgetEveryModelIsTried() {
        val slow = { clock += 30_000L }
        val p1 = Probe("p1|m", fail(), slow)
        val p2 = Probe("p2|m", fail(), slow)
        val p3 = Probe("p3|m", Outcome(true, "ok"), slow)
        val res = core().run(listOf(p1, p2, p3), req(), 2, { false }, 0L, null, { clock })
        assertTrue(res.ok)
        assertEquals(1, p3.calls)
    }

    @Test
    fun theFirstModelIsAlwaysTriedEvenWithATinyBudget() {
        val p1 = Probe("p1|m", Outcome(true, "ok"))
        val res = core().run(listOf(p1), req(), 2, { false }, 1L, null, { clock })
        assertTrue(res.ok)
        assertEquals(1, p1.calls)
    }

    @Test
    fun fastSuccessWithinBudgetIsNotAffected() {
        val quick = { clock += 2_000L }
        val p1 = Probe("p1|m", fail(), quick)
        val p2 = Probe("p2|m", Outcome(true, "ok"), quick)
        val res = core().run(listOf(p1, p2), req(), 2, { false }, 40_000L, null, { clock })
        assertTrue(res.ok)
        assertTrue(res.switched)
    }

    @Test
    fun switchNoteIsSentWhenMovingOn() {
        val p1 = Probe("gem|m1", fail(ErrKind.AUTH, "key galat"))
        val p2 = Probe("groq|m2", Outcome(true, "ok"))
        core().run(listOf(p1, p2), req(), 2, { false }, 0L, { s -> notes.add(s) }, { clock })
        assertEquals(1, notes.size)
        assertTrue(notes[0].contains("P-gem m1"))  // note mein "|" hat jaata hai (oneLine)
        assertTrue(notes[0].contains("doosre par ja rahi hoon"))
    }

    @Test
    fun timeoutNoteSaysItIsSlow() {
        val p1 = Probe("gem|m1", fail(ErrKind.OTHER, "dikkat [SocketTimeoutException]"))
        // OTHER kind ka text timeout wala ho tab bhi "dheema" nahi kehte; sirf NETWORK timeout kehta hai
        val p2 = Probe("groq|m2", Outcome(true, "ok"))
        core().run(listOf(p1, p2), req(), 2, { false }, 0L, { s -> notes.add(s) }, { clock })
        assertFalse(notes[0].contains("dheema hai"))

        notes.clear()
        val q1 = Probe("gem2|m1", fail(ErrKind.NETWORK, "dikkat [SocketTimeoutException]"))  // alag id: pehle wala cooldown mein hai
        val q2 = Probe("groq2|m2", Outcome(true, "ok"))
        core().run(listOf(q1, q2), req(), 2, { false }, 0L, { s -> notes.add(s) }, { clock })
        assertTrue(notes[0].contains("dheema hai"))
    }

    @Test
    fun noSwitchNoteForTheLastModelOrOnSuccess() {
        val only = Probe("gem|m1", fail(ErrKind.AUTH, "key galat"))
        core().run(listOf(only), req(), 2, { false }, 0L, { s -> notes.add(s) }, { clock })
        assertTrue(notes.isEmpty())
        val good = Probe("gem|m1", Outcome(true, "ok"))
        core().run(listOf(good), req(), 2, { false }, 0L, { s -> notes.add(s) }, { clock })
        assertTrue(notes.isEmpty())
    }

    @Test
    fun oldBehaviourIsUnchangedWhenNewOptionsAreNotUsed() {
        // NETWORK par pehle jaisa: 1 + 2 retry
        val flaky = Probe("gem|m1", fail(ErrKind.NETWORK, "connection reset"))
        val next = Probe("groq|m2", Outcome(true, "ok"))
        val res = core().run(listOf(flaky, next), req())
        assertEquals(3, flaky.calls)
        assertTrue(res.ok)
        assertEquals(1, next.calls)
    }
}
