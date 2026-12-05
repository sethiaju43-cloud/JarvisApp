package com.jarvis.app

import org.json.JSONObject

/*
 * Tez jawab ke liye pure niyam (Android ke bina, unit tested). Original design.
 *  - Jo model jaldi jawab deta hai wo pehle; lagbhag barabar tez models mein baari-baari (rotation), taaki sabhi free keys par kaam baant jaye.
 *  - Phone/chat ke kaam ke liye Gemini ko "kam socho, jaldi jawab do" (thinking low). Reasoning/code mein nahi.
 *  - Phone/chat ke liye chhota timeout, aur timeout par us provider ko kuch der ke liye rok do.
 *  - Poore router ke liye samay seema, aur beech mein "dheema hai, doosre par ja rahi hoon" ka sandesh.
 */

class SpeedRow(val provider: String, val model: String, val ms: Long, val ok: Boolean, val note: String)

object SpeedLogic {

    const val TIMEOUT_COOLDOWN_MS = 90_000L
    const val TIMEOUT_PENALTY_MS = 20_000L
    const val DEFAULT_MS = 3_000L
    const val SLOW_MS = 8_000L

    fun providerOf(id: String): String = id.substringBefore("|")

    fun modelOf(id: String): String = id.substringAfter("|", "")

    /** Jin kaamon mein user intezaar karta hai: chhota timeout */
    fun fast(task: Task): Boolean = task == Task.CHAT || task == Task.PHONE || task == Task.SEARCH

    /** Router ko poore kaam par zyada se zyada kitna samay (0 = koi seema nahi) */
    fun budgetMs(task: Task): Long = when (task) {
        Task.CHAT -> 40_000L
        Task.PHONE -> 45_000L
        Task.SEARCH -> 45_000L
        else -> 0L
    }

    /**
     * Timeout ke baad provider ko kitni der rokein. Doosre provider maujood hon to lambi (90 sec, taaki seedha unhe jao);
     * agar yahi ek akela provider hai to sirf 15 sec, warna ek timeout se poori Jarvi band ho jati.
     */
    fun timeoutCooldownMs(otherKeyedProviders: Int): Long = if (otherKeyedProviders >= 1) TIMEOUT_COOLDOWN_MS else 15_000L

    fun isTimeoutText(s: String?): Boolean {
        val t = (s ?: "").lowercase()
        return t.contains("timeout") || t.contains("timed out")
    }

    fun isTimeout(o: Outcome): Boolean = o.kind == ErrKind.NETWORK && isTimeoutText(o.text)

    // ---------- tez + baari-baari ----------

    private fun spreadGroup(list: List<Backend>, speedOf: (Backend) -> Long, counter: Int): List<Backend> {
        if (list.size < 2) return list
        val sorted = list.sortedBy { speedOf(it).coerceAtLeast(1L) }
        val best = speedOf(sorted[0]).coerceAtLeast(1L)
        val group = ArrayList<Backend>()
        val rest = ArrayList<Backend>()
        for (b in sorted) {
            if (group.size < 4 && speedOf(b) <= best * 8L / 5L) group.add(b) else rest.add(b)
        }
        val k = group.size
        val r = if (k > 1) Math.floorMod(counter, k) else 0
        return group.drop(r) + group.take(r) + rest
    }

    /**
     * Tez models pehle, aur lagbhag barabar tez (sabse tez ke 1.6 guna ke andar, 4 tak) mein counter se baari-baari.
     * Kamzor (capability topCap - qualityGap se kam) models hamesha peeche, taaki tez par kamzor model aage na aa jaye.
     */
    fun spread(list: List<Backend>, speedOf: (Backend) -> Long, counter: Int, qualityGap: Int): List<Backend> {
        if (list.size < 2) return list
        val top = list.maxOf { it.capability }
        val good = list.filter { it.capability >= top - qualityGap }
        val weak = list.filter { it.capability < top - qualityGap }
        return spreadGroup(good, speedOf, counter) + weak
    }

    // ---------- Gemini thinking ----------

    private val GEMINI_VER = Regex("gemini-(\\d+)(?:\\.(\\d+))?")

    /** Gemini ko kam socho: 3.x par thinkingLevel low, 2.5 flash par thinkingBudget 0. Reasoning/code aur baaki par kuch nahi. */
    fun thinkingConfig(model: String, task: Task): JSONObject? {
        if (task == Task.REASONING || task == Task.CODE) return null
        val m = model.lowercase().removePrefix("models/")
        val v = GEMINI_VER.find(m) ?: return null
        val major = v.groupValues[1].toIntOrNull() ?: return null
        val minor = v.groupValues[2].toIntOrNull() ?: 0
        if (major >= 3) return JSONObject().put("thinkingLevel", "low")
        if (major == 2 && minor >= 5 && m.contains("flash")) return JSONObject().put("thinkingBudget", 0)
        return null
    }

    fun applyThinking(body: JSONObject, model: String, task: Task) {
        val tc = thinkingConfig(model, task) ?: return
        var gc = body.optJSONObject("generationConfig")
        if (gc == null) {
            gc = JSONObject()
            body.put("generationConfig", gc)
        }
        if (!gc.has("thinkingConfig")) gc.put("thinkingConfig", tc)
    }

    // ---------- sandesh ----------

    fun switchNote(label: String, reason: String, timeout: Boolean): String {
        val l = ToolRegistry.oneLine(label).take(50)
        return "⏳ " + l + (if (timeout) " dheema hai" else " nahi chala (" + ToolRegistry.oneLine(reason).take(30) + ")") + ", doosre par ja rahi hoon..."
    }

    fun secText(ms: Long): String {
        val t = (ms + 50L) / 100L
        return (t / 10L).toString() + "." + (t % 10L).toString() + " sec"
    }

    fun formatTable(rows: List<SpeedRow>): String {
        if (rows.isEmpty()) return "Koi provider nahi mila jis par speed test chale."
        val sorted = rows.sortedWith(compareByDescending<SpeedRow> { it.ok }.thenBy { it.ms })
        val best = sorted.firstOrNull { it.ok }
        val sb = StringBuilder("⚡ Model speed test")
        if (best != null) sb.append(" — sabse tez: ").append(ToolRegistry.oneLine(best.provider)).append(" (").append(secText(best.ms)).append(")")
        sb.append("\n")
        var needHint = false
        for (r in sorted) {
            val icon = if (!r.ok) "❌" else if (r.ms > SLOW_MS) "🐢" else "✅"
            sb.append(icon).append(" ").append(ToolRegistry.oneLine(r.provider))
            if (r.model.isNotBlank()) sb.append(" · ").append(ToolRegistry.oneLine(r.model).take(30))
            sb.append(": ")
            if (r.ok) {
                sb.append(secText(r.ms))
                if (r.ms > SLOW_MS) {
                    sb.append(" — dheema")
                    needHint = true
                }
            } else {
                sb.append(ToolRegistry.oneLine(r.note).take(60))
                needHint = true
            }
            sb.append("\n")
        }
        if (needHint) sb.append("\nDheeme ya fail wale models ko chain mein neeche karo, ya key/provider badlo.")
        return sb.toString().trim()
    }

    private val SPEED_COMMANDS: Set<String> = setOf("speed test", "model speed", "speed check", "model speed test", "speedtest", "models ki speed", "speed test karo")

    fun isSpeedCommand(text: String): Boolean = TaskLogic.normalize(text) in SPEED_COMMANDS
}
