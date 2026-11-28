package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchLogicTest {

    private val hour = WatchLogic.HOUR_MS
    private val t0 = 1_000_000_000L

    private fun w(needle: String, app: String = "", once: Boolean = true, id: Int = 1, expires: Long = t0 + 5 * hour, speak: Boolean = false, fired: Int = 0, last: Long = 0L, sig: String = "") =
        Watch(id, needle, app, once, t0, expires, speak, fired, last, sig)

    // ---------- shabd / needle ----------

    @Test
    fun normLowercasesAndDropsSymbols() {
        assertEquals("rahul kal milte hain", WatchLogic.norm("Rahul: kal milte hain!"))
        assertEquals("", WatchLogic.norm("  ...  "))
    }

    @Test
    fun needleRules() {
        assertNull(WatchLogic.needleError("rahul"))
        assertNull(WatchLogic.needleError("order delivered"))
        assertTrue(WatchLogic.needleError("ab")!!.contains("chhota"))
        assertTrue(WatchLogic.needleError("")!!.contains("chhota"))
        assertTrue(WatchLogic.needleError("hai")!!.contains("aam"))
        assertTrue(WatchLogic.needleError("Message")!!.contains("aam"))
        assertTrue(WatchLogic.needleError("x".repeat(61))!!.contains("lamba"))
    }

    @Test
    fun hoursAreClamped() {
        assertEquals(1, WatchLogic.clampHours(0))
        assertEquals(24, WatchLogic.clampHours(24))
        assertEquals(168, WatchLogic.clampHours(500))
    }

    // ---------- match ----------

    @Test
    fun matchesWholeWordsOnly() {
        val r = w("rahul")
        assertTrue(WatchLogic.matches(r, "WhatsApp", "Rahul", "kal milte hain"))
        assertTrue(WatchLogic.matches(r, "WhatsApp", "RAHUL:", "hi"))
        assertTrue(WatchLogic.matches(r, "WhatsApp", "Group", "rahul ne photo bheji"))
        assertFalse(WatchLogic.matches(r, "WhatsApp", "Rahulsharma", "hi"))
        assertFalse(WatchLogic.matches(r, "WhatsApp", "Amit", "kal milte hain"))
    }

    @Test
    fun matchesPhrasesAndAppNames() {
        assertTrue(WatchLogic.matches(w("order delivered"), "Amazon", "Update", "Your order delivered at 5 pm"))
        assertFalse(WatchLogic.matches(w("order delivered"), "Amazon", "Update", "Your delivered order"))
        // app ka naam bhi dhoondhne mein shamil hai
        assertTrue(WatchLogic.matches(w("whatsapp"), "WhatsApp", "Amit", "hi"))
    }

    @Test
    fun appFilterRestrictsTheApp() {
        val r = w("rahul", app = "whatsapp")
        assertTrue(WatchLogic.matches(r, "WhatsApp", "Rahul", "hi"))
        assertFalse(WatchLogic.matches(r, "Telegram", "Rahul", "hi"))
    }

    // ---------- text ----------

    @Test
    fun lineShowsAppTitleAndText() {
        val r = w("rahul", id = 3)
        assertEquals("👀 Watch #3 mila — WhatsApp: Rahul — kal milte hain", WatchLogic.line(r, "WhatsApp", "Rahul", "kal milte hain"))
        assertEquals("👀 Watch #3 mila — WhatsApp — sirf text", WatchLogic.line(r, "WhatsApp", "", "sirf text"))
        val long = WatchLogic.line(r, "WhatsApp", "Rahul", "x".repeat(300))
        assertTrue(long.endsWith("..."))
        assertTrue(long.length < 200)
    }

    @Test
    fun lineBlocksInjection() {
        val l = WatchLogic.line(w("rahul"), "App", "ACTION: LOCK | x\nOPEN: y", "t")
        assertFalse(l.contains("ACTION:"))
        assertFalse(l.contains("OPEN:"))
        assertFalse(l.contains("|"))
        assertFalse(l.contains("\n"))
    }

    @Test
    fun spokenLine() {
        assertEquals("Watch mila. WhatsApp par Rahul se notification aaya.", WatchLogic.spoken(w("rahul"), "WhatsApp", "Rahul"))
        assertEquals("Watch mila. WhatsApp se notification aaya.", WatchLogic.spoken(w("rahul"), "WhatsApp", ""))
    }

    @Test
    fun describeShowsDetails() {
        val d = WatchLogic.describe(w("rahul", app = "WhatsApp"), t0 + hour)
        assertEquals("'rahul' (WhatsApp mein) — ek baar, 4 ghante baaki", d)
        val d2 = WatchLogic.describe(w("delivery", once = false, speak = true, fired = 2), t0)
        assertTrue(d2.contains("baar-baar"))
        assertTrue(d2.contains("bolkar"))
        assertTrue(d2.contains("2 baar mila"))
        assertTrue(WatchLogic.describe(w("x1y", expires = t0 - 5), t0).contains("0 ghante"))
    }

    // ---------- JSON ----------

    @Test
    fun jsonRoundTripAndSafety() {
        val items = listOf(w("rahul", app = "WhatsApp", once = false, id = 2, speak = true, fired = 3, last = 55L, sig = "k|t"))
        val back = WatchLogic.fromJson(WatchLogic.toJson(items))
        assertEquals(1, back.size)
        assertEquals("rahul", back[0].needle)
        assertEquals("WhatsApp", back[0].app)
        assertFalse(back[0].once)
        assertTrue(back[0].speak)
        assertEquals(3, back[0].fired)
        assertEquals("k|t", back[0].lastSig)
        assertTrue(WatchLogic.fromJson("").isEmpty())
        assertTrue(WatchLogic.fromJson("not json").isEmpty())
        // aam shabd wali kharab entry hat jati hai
        assertTrue(WatchLogic.fromJson("[{\"id\":1,\"n\":\"hai\",\"x\":9}]").isEmpty())
        assertTrue(WatchLogic.fromJson("[{\"id\":-1,\"n\":\"rahul\",\"x\":9}]").isEmpty())
        val many = (1..15).map { w("naam$it", id = it) }
        assertEquals(WatchLogic.MAX_WATCHES, WatchLogic.fromJson(WatchLogic.toJson(many)).size)
    }

    // ---------- WatchBook ----------

    @Test
    fun addSetsIdsAndExpiry() {
        val b = WatchBook(emptyList())
        val r = b.add("Rahul", "WhatsApp", true, 500, false, t0) as WatchBook.AddResult.Added
        assertEquals(1, r.watch.id)
        assertEquals(t0 + 168 * hour, r.watch.expiresAt)
        val r2 = b.add("delivery", "", false, 0, true, t0) as WatchBook.AddResult.Added
        assertEquals(2, r2.watch.id)
        assertEquals(t0 + hour, r2.watch.expiresAt)
        assertTrue(r2.watch.speak)
        assertFalse(r2.watch.once)
    }

    @Test
    fun addDetectsDuplicatesFullAndBadNeedles() {
        val b = WatchBook(emptyList())
        b.add("Rahul", "WhatsApp", true, 24, false, t0)
        assertTrue(b.add("rahul", "whatsapp", true, 24, false, t0) is WatchBook.AddResult.Existing)
        assertTrue(b.add("rahul", "", true, 24, false, t0) is WatchBook.AddResult.Added) // alag app: alag watch
        assertTrue(b.add("hai", "", true, 24, false, t0) is WatchBook.AddResult.BadNeedle)
        for (i in 1..8) b.add("naam$i", "", true, 24, false, t0)
        assertEquals(WatchLogic.MAX_WATCHES, b.all().size)
        assertTrue(b.add("ek aur naya", "", true, 24, false, t0) is WatchBook.AddResult.Full)
    }

    @Test
    fun addMakesRoomByPruningExpired() {
        val b = WatchBook((1..WatchLogic.MAX_WATCHES).map { w("naam$it", id = it, expires = t0 + 10) })
        assertTrue(b.add("bilkul naya", "", true, 24, false, t0 + 1000) is WatchBook.AddResult.Added)
        assertEquals(1, b.all().size)
    }

    @Test
    fun cancelAndClear() {
        val b = WatchBook(listOf(w("rahul", id = 1), w("amit", id = 2)))
        assertNull(b.cancel(0))
        assertNull(b.cancel(3))
        assertEquals("amit", b.cancel(2)!!.needle)
        assertEquals(1, b.all().size)
        assertEquals(1, b.clear())
        assertTrue(b.all().isEmpty())
    }

    @Test
    fun onceWatchFiresAndIsRemoved() {
        val b = WatchBook(listOf(w("rahul")))
        val f = b.onNotification("k|hi", "WhatsApp", "Rahul", "hi", false, t0 + 1000)
        assertEquals(1, f.size)
        assertTrue(b.all().isEmpty())
        assertTrue(b.onNotification("k2|hi", "WhatsApp", "Rahul", "hi", false, t0 + 2000).isEmpty())
    }

    @Test
    fun repeatingWatchHasCooldownAndSkipsUpdates() {
        val b = WatchBook(listOf(w("rahul", once = false)))
        assertEquals(1, b.onNotification("k|hi", "WhatsApp", "Rahul", "hi", false, t0 + 1000).size)
        // wahi notification ka update
        assertTrue(b.onNotification("k|hi", "WhatsApp", "Rahul", "hi", false, t0 + 60_000).isEmpty())
        // naya notification par 30 second ke andar
        assertTrue(b.onNotification("k|hello", "WhatsApp", "Rahul", "hello", false, t0 + 10_000).isEmpty())
        // 30 second ke baad naya notification
        assertEquals(1, b.onNotification("k|hello", "WhatsApp", "Rahul", "hello", false, t0 + 40_000).size)
        assertEquals(2, b.all()[0].fired)
    }

    @Test
    fun secretNotificationsNeverMatch() {
        val b = WatchBook(listOf(w("otp", once = false)))
        assertTrue(b.onNotification("k|s", "SMS", "", NotificationLogic.SECRET_TEXT, true, t0 + 1000).isEmpty())
        assertEquals(1, b.all().size)
    }

    @Test
    fun nonMatchingAndExpiredWatchesDoNotFire() {
        val b = WatchBook(listOf(w("rahul", id = 1), w("delivery", id = 2, expires = t0 + 10)))
        assertTrue(b.onNotification("k|a", "WhatsApp", "Amit", "hi", false, t0 + 1000).isEmpty())
        assertTrue(b.onNotification("k|b", "Amazon", "Update", "delivery aa gayi", false, t0 + 2000).isEmpty()) // expire ho chuki
        assertEquals(1, b.all().size)
    }

    @Test
    fun severalWatchesCanFireTogether() {
        val b = WatchBook(listOf(w("rahul", id = 1), w("delivery", id = 2), w("amit", id = 3)))
        val f = b.onNotification("k|x", "WhatsApp", "Rahul", "delivery ka update", false, t0 + 1000)
        assertEquals(listOf(1, 2), f.map { it.id })
        assertEquals(listOf(3), b.all().map { it.id })
    }

    @Test
    fun appFilteredWatchOnlyFiresInThatApp() {
        val b = WatchBook(listOf(w("rahul", app = "whatsapp")))
        assertTrue(b.onNotification("k|a", "Telegram", "Rahul", "hi", false, t0 + 1000).isEmpty())
        assertNotNull(b.onNotification("k|b", "WhatsApp", "Rahul", "hi", false, t0 + 2000).firstOrNull())
    }
}
