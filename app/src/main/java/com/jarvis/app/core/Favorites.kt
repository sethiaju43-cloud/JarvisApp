package com.jarvis.app

import android.content.Context

/*
 * Favorites ka Android hissa: store (SharedPreferences), install (naam -> number hook), list, hatana.
 * Bina AI/API ke. Number sirf phone par rehta hai.
 */
object Favorites {

    private const val PREFS = "jarvis_favs"

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun load(ctx: Context) = FavBook(FavLogic.fromJson(sp(ctx).getString("items", "") ?: ""))

    private fun save(ctx: Context, book: FavBook) {
        sp(ctx).edit().putString("items", FavLogic.toJson(book.all())).apply()
    }

    /** Call/SMS/WhatsApp ke naam ko saved number mein badalne ka hook lagao. Har tool-mode kaam ke shuru mein bulao. */
    fun install(ctx: Context) {
        val app = ctx.applicationContext
        ContactAlias.resolver = { name -> FavLogic.resolve(load(app).all(), name) }
    }

    fun count(ctx: Context): Int = load(ctx).all().size

    @Synchronized
    fun add(ctx: Context, alias: String, number: String): String {
        val book = load(ctx)
        return when (val r = book.add(alias, number)) {
            is FavBook.AddResult.BadAlias -> r.message
            is FavBook.AddResult.BadNumber -> "Number sahi nahi lag raha. 6 se 15 ank chahiye, jaise 9876543210 ya +919876543210."
            is FavBook.AddResult.Full -> "Favorites ki limit (" + FavLogic.MAX + ") poori ho gayi. Koi hata do 🗑"
            is FavBook.AddResult.Added -> {
                save(ctx, book)
                done("Yaad kar liya ⭐ ", r.fav)
            }
            is FavBook.AddResult.Updated -> {
                save(ctx, book)
                done("Number badal diya ⭐ ", r.fav)
            }
        }
    }

    private fun done(prefix: String, f: Favorite): String =
        prefix + f.alias + " = " + f.number + ". Ab '" + f.alias + " ko call karo' ya message bolne par isi number par jayega (haan/nahi pehle poochhungi)." +
            (if (f.number.startsWith("+")) "" else " WhatsApp ke liye +91 jaisa country code ke saath save karna behtar hai.")

    @Synchronized
    fun listText(ctx: Context): String {
        val all = load(ctx).all()
        if (all.isEmpty()) return "Abhi koi favorite nahi hai."
        return all.withIndex().joinToString("\n") { (i, f) -> (i + 1).toString() + ") " + f.alias + " — " + f.number }
    }

    @Synchronized
    fun remove(ctx: Context, number: Int): String {
        val book = load(ctx)
        val gone = book.remove(number) ?: return "Is number ka favorite nahi mila. Pehle list_favorites dekho."
        save(ctx, book)
        return "Hata diya 🗑: " + gone.alias
    }
}
