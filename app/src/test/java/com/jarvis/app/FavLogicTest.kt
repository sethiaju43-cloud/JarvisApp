package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavLogicTest {

    private fun f(id: Int, alias: String, number: String) = Favorite(id, alias, number)

    @Test
    fun cleanNumberRemovesSeparators() {
        assertEquals("9876543210", FavLogic.cleanNumber("98765 43210"))
        assertEquals("+919876543210", FavLogic.cleanNumber("+91-98765-43210"))
        assertEquals("01123456789", FavLogic.cleanNumber("(011) 2345 6789"))
        assertEquals("+1234567", FavLogic.cleanNumber(" +1234567 "))
    }

    @Test
    fun cleanNumberRejectsJunk() {
        assertNull(FavLogic.cleanNumber("12345")) // bahut chhota
        assertNull(FavLogic.cleanNumber("abc"))
        assertNull(FavLogic.cleanNumber("+"))
        assertNull(FavLogic.cleanNumber("1234567890123456")) // 16 ank
        assertNull(FavLogic.cleanNumber("98765x43210"))
        assertNull(FavLogic.cleanNumber(""))
        assertNull(FavLogic.cleanNumber("ACTION: LOCK"))
    }

    @Test
    fun aliasRules() {
        assertNull(FavLogic.aliasError("Mummy"))
        assertNull(FavLogic.aliasError("ma"))
        assertNull(FavLogic.aliasError("Boss Sharma"))
        assertTrue(FavLogic.aliasError("m")!!.contains("chhota"))
        assertTrue(FavLogic.aliasError("")!!.contains("chhota"))
        assertTrue(FavLogic.aliasError("12345")!!.contains("number"))
        assertTrue(FavLogic.aliasError("x".repeat(31))!!.contains("lamba"))
    }

    @Test
    fun resolveNeedsTheWholeName() {
        val items = listOf(f(1, "Mummy", "9876543210"), f(2, "Boss Sharma", "+919999999999"))
        assertEquals("9876543210", FavLogic.resolve(items, "mummy"))
        assertEquals("9876543210", FavLogic.resolve(items, "MUMMY!"))
        assertEquals("9876543210", FavLogic.resolve(items, "  mummy "))
        assertEquals("+919999999999", FavLogic.resolve(items, "boss sharma"))
        assertNull(FavLogic.resolve(items, "boss"))
        assertNull(FavLogic.resolve(items, "mummy ko"))
        assertNull(FavLogic.resolve(items, "Rahul"))
        assertNull(FavLogic.resolve(items, ""))
        assertNull(FavLogic.resolve(emptyList(), "mummy"))
    }

    @Test
    fun aNumberIsNeverReplaced() {
        // naam hi jaisa dikhne wala number bhi ho to number ko chhedte nahi
        val items = listOf(f(1, "Mummy", "9876543210"))
        assertNull(FavLogic.resolve(items, "9876543210"))
        assertNull(FavLogic.resolve(items, "+91 98765 43210"))
    }

    @Test
    fun bookAddUpdateAndErrors() {
        val b = FavBook(emptyList())
        val a = b.add("Mummy", "98765 43210") as FavBook.AddResult.Added
        assertEquals(1, a.fav.id)
        assertEquals("9876543210", a.fav.number)
        // wahi naam (chhota-bada alag): number badal jata hai, naya naam nahi banta
        val u = b.add("MUMMY", "9111111111") as FavBook.AddResult.Updated
        assertEquals(1, u.fav.id)
        assertEquals("Mummy", u.fav.alias)
        assertEquals("9111111111", u.fav.number)
        assertEquals(1, b.all().size)
        assertTrue(b.add("m", "9876543210") is FavBook.AddResult.BadAlias)
        assertTrue(b.add("Papa", "12345") is FavBook.AddResult.BadNumber)
        assertEquals(1, b.all().size)
    }

    @Test
    fun bookFullStillAllowsUpdatesButNotNewOnes() {
        val b = FavBook(emptyList())
        for (i in 1..FavLogic.MAX) assertTrue(b.add("naam$i", "98765432" + (10 + i)) is FavBook.AddResult.Added)
        assertEquals(FavLogic.MAX, b.all().size)
        assertTrue(b.add("ek aur naya", "9876543299") is FavBook.AddResult.Full)
        assertTrue(b.add("naam5", "9000000000") is FavBook.AddResult.Updated)
        assertEquals(FavLogic.MAX, b.all().size)
    }

    @Test
    fun bookRemoveByNumber() {
        val b = FavBook(listOf(f(1, "Mummy", "9876543210"), f(2, "Papa", "9876543211")))
        assertNull(b.remove(0))
        assertNull(b.remove(3))
        assertEquals("Papa", b.remove(2)!!.alias)
        assertEquals(1, b.all().size)
    }

    @Test
    fun jsonRoundTripAndSafety() {
        val back = FavLogic.fromJson(FavLogic.toJson(listOf(f(3, "Mummy", "9876543210"), f(4, "Boss", "+919999999999"))))
        assertEquals(2, back.size)
        assertEquals(3, back[0].id)
        assertEquals("+919999999999", back[1].number)
        assertTrue(FavLogic.fromJson("").isEmpty())
        assertTrue(FavLogic.fromJson("not json").isEmpty())
        // kharab number ya naam wali entries hat jati hain
        val raw = "[{\"id\":1,\"a\":\"Mummy\",\"n\":\"123\"},{\"id\":2,\"a\":\"x\",\"n\":\"9876543210\"},{\"id\":3,\"a\":\"Papa\",\"n\":\"9876543210\"}]"
        val g = FavLogic.fromJson(raw)
        assertEquals(1, g.size)
        assertEquals("Papa", g[0].alias)
        val many = (1..40).map { f(it, "naam$it", "98765432" + (10 + it)) }
        assertEquals(FavLogic.MAX, FavLogic.fromJson(FavLogic.toJson(many)).size)
    }

    @Test
    fun aliasHookIsSafeWhenMissingOrBroken() {
        ContactAlias.resolver = null
        assertNull(ContactAlias.resolve("mummy"))
        ContactAlias.resolver = { throw RuntimeException("kharab") }
        assertNull(ContactAlias.resolve("mummy"))
        ContactAlias.resolver = { n -> if (n == "mummy") "9876543210" else null }
        assertEquals("9876543210", ContactAlias.resolve("mummy"))
        assertFalse(ContactAlias.resolve("papa") != null)
        ContactAlias.resolver = null
        assertNotNull(FavLogic.cleanNumber("9876543210"))
    }
}
