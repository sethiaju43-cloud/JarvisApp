package com.jarvis.app

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/*
 * Notification watch: "jab Rahul ka message aaye ya 'delivery' wala notification aaye to mujhe batana".
 * Bina kisi AI/API call ke, phone par hi. Pure code (Android ke bina), unit tested. Original design.
 *
 * Niyam:
 *  - Sirf wahi notification dekhe jate hain jo Jarvi ke NotificationLogic filter se guzre hain (bank/UPI apps aur OTP/code wale
 *    notification pehle hi chhupa diye jate hain), isliye watch unhe kabhi match nahi karta.
 *  - Match poore shabd ya phrase par hota hai ("rahul" se "rahulsharma" nahi milta).
 *  - Default: ek baar batane ke baad watch khatam. Baar-baar wali watch mein 30 second ka gap aur wahi notification ke
 *    update par dobara nahi.
 *  - Har watch ki umar tay hai (default 24 ghante, zyada se zyada 7 din), aur ek saath 10 se zyada nahi.
 */

class Watch(
    val id: Int,
    val needle: String,
    val app: String, // khaali = koi bhi app
    val once: Boolean,
    val createdAt: Long,
    val expiresAt: Long,
    val speak: Boolean,
    val fired: Int,
    val lastFire: Long,
    val lastSig: String
)

object WatchLogic {

    const val MAX_WATCHES = 10
    const val DEFAULT_HOURS = 24
    const val MAX_HOURS = 168
    const val COOLDOWN_MS = 30_000L
    const val HOUR_MS = 3_600_000L

    /** Itne aam shabd par watch lagana bekaar hai (har notification mil jata) */
    private val GENERIC: Set<String> = setOf(
        "hai", "ka", "ki", "ke", "ko", "se", "me", "mein", "the", "and", "you", "aur", "ye", "wo", "hi", "ok", "yes", "no", "haan", "nahi",
        "kya", "ho", "to", "is", "it", "a", "i", "message", "notification", "msg"
    )

    fun norm(s: String): String {
        val sb = StringBuilder()
        var lastSpace = true
        for (ch in s.lowercase()) {
            if (Character.isLetterOrDigit(ch)) {
                sb.append(ch)
                lastSpace = false
            } else if (!lastSpace) {
                sb.append(' ')
                lastSpace = true
            }
        }
        return sb.toString().trim()
    }

    fun clampHours(h: Int): Int = h.coerceIn(1, MAX_HOURS)

    fun needleError(needle: String): String? {
        val n = norm(needle)
        if (n.length < 3) return "Dhoondhne ka shabd bahut chhota hai. Naam ya koi khaas shabd batao."
        if (n in GENERIC) return "'" + n + "' bahut aam shabd hai, har notification mil jayega. Koi khaas naam ya shabd batao."
        if (n.length > 60) return "Dhoondhne ka shabd bahut lamba hai."
        return null
    }

    /** Notification (app, title, text) is watch se milta hai? Poore shabd/phrase par, app ka naam bhi shamil. */
    fun matches(w: Watch, appLabel: String, title: String, text: String): Boolean {
        val nd = norm(w.needle)
        if (nd.isEmpty()) return false
        val hay = " " + norm(appLabel + " " + title + " " + text) + " "
        if (!hay.contains(" " + nd + " ")) return false
        if (w.app.isNotBlank()) {
            val a = norm(w.app)
            if (a.isNotEmpty() && !norm(appLabel).contains(a)) return false
        }
        return true
    }

    private fun clip(s: String, n: Int): String = if (s.length <= n) s else s.take(n).trimEnd() + "..."

    fun line(w: Watch, appLabel: String, title: String, text: String): String {
        val sb = StringBuilder()
        sb.append("👀 Watch #").append(w.id).append(" mila — ").append(ToolRegistry.oneLine(appLabel).take(30))
        val ti = ToolRegistry.oneLine(title)
        val tx = ToolRegistry.oneLine(text)
        if (ti.isNotEmpty()) sb.append(": ").append(clip(ti, 50))
        if (tx.isNotEmpty()) sb.append(" — ").append(clip(tx, 90))
        return sb.toString()
    }

    fun spoken(w: Watch, appLabel: String, title: String): String {
        val who = ToolRegistry.oneLine(title).take(40)
        return "Watch mila. " + ToolRegistry.oneLine(appLabel).take(30) + (if (who.isNotEmpty()) " par " + who else "") + " se notification aaya."
    }

    fun describe(w: Watch, now: Long): String {
        val left = ((w.expiresAt - now) / HOUR_MS).toInt().coerceAtLeast(0)
        val sb = StringBuilder()
        sb.append("'").append(w.needle).append("'")
        if (w.app.isNotBlank()) sb.append(" (").append(w.app).append(" mein)")
        sb.append(if (w.once) " — ek baar" else " — baar-baar")
        sb.append(", ").append(left).append(" ghante baaki")
        if (w.speak) sb.append(", bolkar")
        if (w.fired > 0) sb.append(", ").append(w.fired).append(" baar mila")
        return sb.toString()
    }

    fun toJson(items: List<Watch>): String {
        val arr = JSONArray()
        for (w in items) {
            arr.put(
                JSONObject().put("id", w.id).put("n", w.needle).put("a", w.app).put("o", w.once).put("c", w.createdAt)
                    .put("x", w.expiresAt).put("s", w.speak).put("f", w.fired).put("l", w.lastFire).put("g", w.lastSig)
            )
        }
        return arr.toString()
    }

    fun fromJson(raw: String): List<Watch> {
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<Watch>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optInt("id", -1)
                val n = o.optString("n", "")
                if (id < 0 || needleError(n) != null) continue
                out.add(
                    Watch(
                        id, n, o.optString("a", ""), o.optBoolean("o", true), o.optLong("c", 0L), o.optLong("x", 0L),
                        o.optBoolean("s", false), o.optInt("f", 0), o.optLong("l", 0L), o.optString("g", "")
                    )
                )
            }
        } catch (e: JSONException) {
            return emptyList()
        }
        return out.take(MAX_WATCHES)
    }
}

class WatchBook(items: List<Watch>) {

    private val list = ArrayList<Watch>(items)

    fun all(): List<Watch> = ArrayList(list)

    fun prune(now: Long): Int {
        val before = list.size
        list.removeAll { it.expiresAt <= now }
        return before - list.size
    }

    sealed class AddResult {
        class Added(val watch: Watch) : AddResult()
        class Existing(val watch: Watch) : AddResult()
        class Full : AddResult()
        class BadNeedle(val message: String) : AddResult()
    }

    fun add(needle: String, app: String, once: Boolean, hours: Int, speak: Boolean, now: Long): AddResult {
        val err = WatchLogic.needleError(needle)
        if (err != null) return AddResult.BadNeedle(err)
        prune(now)
        val n = WatchLogic.norm(needle)
        val a = WatchLogic.norm(app)
        val dup = list.firstOrNull { WatchLogic.norm(it.needle) == n && WatchLogic.norm(it.app) == a }
        if (dup != null) return AddResult.Existing(dup)
        if (list.size >= WatchLogic.MAX_WATCHES) return AddResult.Full()
        val id = (list.maxOfOrNull { it.id } ?: 0) + 1
        val w = Watch(id, needle.trim().take(60), app.trim().take(30), once, now, now + WatchLogic.clampHours(hours) * WatchLogic.HOUR_MS, speak, 0, 0L, "")
        list.add(w)
        return AddResult.Added(w)
    }

    /** number = list mein dikhne wala 1-based number */
    fun cancel(number: Int): Watch? {
        if (number < 1 || number > list.size) return null
        return list.removeAt(number - 1)
    }

    fun clear(): Int {
        val n = list.size
        list.clear()
        return n
    }

    /**
     * Ek naya notification aaya: kaun si watches bajengi? sig = notification ki pehchaan (key + text), taaki wahi notification
     * ke update par dobara na baje. secret = code/OTP wala (kabhi match nahi hota).
     */
    fun onNotification(sig: String, appLabel: String, title: String, text: String, secret: Boolean, now: Long): List<Watch> {
        if (secret) return emptyList()
        prune(now)
        val fired = ArrayList<Watch>()
        val next = ArrayList<Watch>()
        for (w in list) {
            if (!WatchLogic.matches(w, appLabel, title, text)) {
                next.add(w)
                continue
            }
            if (sig == w.lastSig || (w.lastFire > 0L && now - w.lastFire < WatchLogic.COOLDOWN_MS)) {
                next.add(w)
                continue
            }
            fired.add(w)
            if (!w.once) {
                next.add(Watch(w.id, w.needle, w.app, w.once, w.createdAt, w.expiresAt, w.speak, w.fired + 1, now, sig))
            }
        }
        list.clear()
        list.addAll(next)
        return fired
    }
}
