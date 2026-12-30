package com.jarvis.app

import org.json.JSONArray
import org.json.JSONObject

class ErrEntry(val t: Long, val tag: String, val msg: String)

/** Error log ka pure logic: lambi key jaisi cheezein chhupa do, sirf pichle CAP error rakho */
object ErrorLogLogic {

    const val CAP = 40
    const val MAX_MSG = 220

    private val longToken = Regex("[A-Za-z0-9_\\-]{32,}")

    fun redact(s: String): String = longToken.replace(s, "***")

    fun append(json: String, e: ErrEntry, cap: Int = CAP): String {
        val arr = try {
            JSONArray(if (json.isBlank()) "[]" else json)
        } catch (x: Exception) {
            JSONArray()
        }
        val o = JSONObject()
        o.put("t", e.t)
        o.put("g", redact(e.tag).take(40))
        o.put("m", redact(e.msg).take(MAX_MSG))
        arr.put(o)
        val out = JSONArray()
        val start = maxOf(0, arr.length() - cap)
        for (i in start until arr.length()) out.put(arr.get(i))
        return out.toString()
    }

    fun parse(json: String): List<ErrEntry> {
        val out = ArrayList<ErrEntry>()
        try {
            val arr = JSONArray(if (json.isBlank()) "[]" else json)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(ErrEntry(o.optLong("t", 0L), o.optString("g", ""), o.optString("m", "")))
            }
        } catch (x: Exception) {
        }
        return out
    }
}
