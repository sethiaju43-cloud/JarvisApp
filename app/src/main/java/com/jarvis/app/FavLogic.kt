package com.jarvis.app

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/*
 * Favorites (contact nicknames): "mummy" = 98xxxxxx. Phir "mummy ko call karo" / "mummy ko message karo" us number par jata hai,
 * chahe contacts mein naam kuch aur likha ho. Number sirf phone par rehta hai, kisi AI ko nahi jata.
 * Pure code (Android ke bina), unit tested. Original design.
 *
 * ContactAlias.resolver ko Android hissa set karta hai; ToolPolicy call/SMS/WhatsApp ke naam ko number mein badalta hai,
 * lekin haan/nahi poochna waisa hi rehta hai ("Mummy (98xxxxxxxx) ko call lagaun?").
 */

class Favorite(val id: Int, val alias: String, val number: String)

/** Naam -> number badalne ka hook (sirf phone par chalta hai). Hook na ho ya fail ho to naam waisa hi rehta hai. */
object ContactAlias {
    @Volatile
    var resolver: ((String) -> String?)? = null

    fun resolve(name: String): String? {
        val r = resolver ?: return null
        return try {
            r(name)
        } catch (e: Exception) {
            null
        }
    }
}

object FavLogic {

    const val MAX = 30

    private val NUM = Regex("^\\+?[0-9]{6,15}$")
    private val SEP = Regex("[\\s\\-().]")

    /** Number saaf karke lauta do (space, -, () hata kar). Sahi number nahi to null. */
    fun cleanNumber(s: String): String? {
        val c = SEP.replace(s.trim(), "")
        return if (NUM.matches(c)) c else null
    }

    fun aliasKey(s: String): String = WatchLogic.norm(s)

    fun aliasError(s: String): String? {
        val k = aliasKey(s)
        if (k.length < 2) return "Naam bahut chhota hai. Koi naam batao, jaise mummy ya boss."
        if (k.all { it.isDigit() || it == ' ' }) return "Naam mein koi shabd hona chahiye, sirf number nahi."
        if (s.trim().length > 30) return "Naam bahut lamba hai."
        return null
    }

    /** text kisi saved naam se milta hai to uska number. Agar text khud number hai to null (badalne ki zaroorat nahi). */
    fun resolve(items: List<Favorite>, text: String): String? {
        if (cleanNumber(text) != null) return null
        val k = aliasKey(text)
        if (k.isEmpty()) return null
        return items.firstOrNull { aliasKey(it.alias) == k }?.number
    }

    fun toJson(items: List<Favorite>): String {
        val arr = JSONArray()
        for (f in items) arr.put(JSONObject().put("id", f.id).put("a", f.alias).put("n", f.number))
        return arr.toString()
    }

    fun fromJson(raw: String): List<Favorite> {
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<Favorite>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val a = o.optString("a", "")
                val n = cleanNumber(o.optString("n", "")) ?: continue
                if (o.optInt("id", -1) < 0 || aliasError(a) != null) continue
                out.add(Favorite(o.optInt("id", 0), a.trim(), n))
            }
        } catch (e: JSONException) {
            return emptyList()
        }
        return out.take(MAX)
    }
}

class FavBook(items: List<Favorite>) {

    private val list = ArrayList<Favorite>(items)

    fun all(): List<Favorite> = ArrayList(list)

    sealed class AddResult {
        class Added(val fav: Favorite) : AddResult()
        class Updated(val fav: Favorite) : AddResult()
        class BadAlias(val message: String) : AddResult()
        class BadNumber : AddResult()
        class Full : AddResult()
    }

    /** Naya naam jodo. Wahi naam pehle se ho to uska number badal do. */
    fun add(alias: String, number: String): AddResult {
        val err = FavLogic.aliasError(alias)
        if (err != null) return AddResult.BadAlias(err)
        val n = FavLogic.cleanNumber(number) ?: return AddResult.BadNumber()
        val key = FavLogic.aliasKey(alias)
        val i = list.indexOfFirst { FavLogic.aliasKey(it.alias) == key }
        if (i >= 0) {
            val f = Favorite(list[i].id, list[i].alias, n)
            list[i] = f
            return AddResult.Updated(f)
        }
        if (list.size >= FavLogic.MAX) return AddResult.Full()
        val f = Favorite((list.maxOfOrNull { it.id } ?: 0) + 1, alias.trim().take(30), n)
        list.add(f)
        return AddResult.Added(f)
    }

    /** number = list mein dikhne wala 1-based number */
    fun remove(number: Int): Favorite? {
        if (number < 1 || number > list.size) return null
        return list.removeAt(number - 1)
    }
}
