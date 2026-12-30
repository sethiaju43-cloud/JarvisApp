package com.jarvis.app

/*
 * Jarvi Doctor: phone par jo cheezein kaam ke liye chahiye (permissions, services, API keys, features) unki ek hi jagah jaanch.
 * Pure code (Android ke bina), unit tested. Report mein API key kabhi nahi aati, sirf "key hai/nahi".
 * Bina AI/API ke chalta hai.
 */

enum class DoctorStatus { OK, WARN, INFO }

class DoctorItem(val area: String, val name: String, val status: DoctorStatus, val detail: String = "", val fix: String = "")

object DoctorLogic {

    const val MAX_DETAIL = 90

    private val COMMANDS: Set<String> = setOf(
        "doctor", "diagnosis", "diagnose", "diagnose karo", "health check", "health check karo", "check up", "checkup",
        "system check", "doctor dikhao", "doctor chalao"
    )

    /** User ne "doctor" / "health check" jaisa kuch likha? (poora message yahi ho tabhi) */
    fun isCommand(text: String): Boolean = TaskLogic.normalize(text) in COMMANDS

    private fun clean(s: String, n: Int): String {
        val c = ToolRegistry.oneLine(s)
        return if (c.length <= n) c else c.take(n).trimEnd() + "..."
    }

    private fun icon(s: DoctorStatus): String = when (s) {
        DoctorStatus.OK -> "✅"
        DoctorStatus.WARN -> "⚠️"
        DoctorStatus.INFO -> "ℹ️"
    }

    fun summary(items: List<DoctorItem>): String {
        val ok = items.count { it.status == DoctorStatus.OK }
        val warn = items.count { it.status == DoctorStatus.WARN }
        val head = "🩺 Jarvi Doctor — "
        return if (warn == 0) head + ok + " theek ✅ — sab theek 🎉" else head + ok + " theek ✅, " + warn + " dhyan dene layak ⚠️"
    }

    fun format(items: List<DoctorItem>): String {
        val sb = StringBuilder()
        sb.append(summary(items)).append("\n")
        val areas = LinkedHashSet<String>()
        for (i in items) areas.add(i.area)
        for (a in areas) {
            sb.append("\n[").append(clean(a, 30)).append("]\n")
            for (i in items) {
                if (i.area != a) continue
                sb.append(icon(i.status)).append(" ").append(clean(i.name, 60))
                if (i.detail.isNotBlank()) sb.append(" — ").append(clean(i.detail, MAX_DETAIL))
                sb.append("\n")
            }
        }
        val fixes = items.filter { it.status == DoctorStatus.WARN && it.fix.isNotBlank() }
        if (fixes.isNotEmpty()) {
            sb.append("\n[Kya karein]\n")
            for ((n, i) in fixes.withIndex()) {
                sb.append(n + 1).append(") ").append(clean(i.name, 40)).append(": ").append(clean(i.fix, 160)).append("\n")
            }
        }
        return sb.toString().trim()
    }
}
