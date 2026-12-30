package com.jarvis.app

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject

/*
 * Notification watch ka Android hissa: watch lagana, dekhna, hatana, aur notification aane par batana.
 * Notification listener se judta hai (JarviNotificationListener). Bina AI/API ke. Sirf filter se guzre notification dekhta hai.
 */
object NotificationWatch {

    private const val PREFS = "jarvis_watches"
    private const val CHANNEL = "jarvis_watch"

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun load(ctx: Context) = WatchBook(WatchLogic.fromJson(sp(ctx).getString("items", "") ?: ""))

    private fun save(ctx: Context, book: WatchBook) {
        sp(ctx).edit().putString("items", WatchLogic.toJson(book.all())).apply()
    }

    @Synchronized
    fun addFromArgs(ctx: Context, a: JSONObject): String {
        val book = load(ctx)
        val now = System.currentTimeMillis()
        val once = a.optBoolean("once", true)
        val hours = if (a.has("hours")) a.optInt("hours", WatchLogic.DEFAULT_HOURS) else WatchLogic.DEFAULT_HOURS
        val speak = a.optBoolean("speak", false)
        val res = book.add(a.optString("needle", ""), a.optString("app", ""), once, hours, speak, now)
        val access = if (JarviNotificationListener.isEnabled(ctx)) "" else
            "\n⚠️ Notification access band hai, isliye watch tab tak kaam nahi karegi. Settings -> Permissions -> 'Notification access' Allow karo."
        return when (res) {
            is WatchBook.AddResult.BadNeedle -> res.message
            is WatchBook.AddResult.Full -> "Watches ki limit (" + WatchLogic.MAX_WATCHES + ") poori ho gayi. Koi hata do 🗑"
            is WatchBook.AddResult.Existing -> "Ye watch pehle se lagi hai: " + WatchLogic.describe(res.watch, now)
            is WatchBook.AddResult.Added -> {
                save(ctx, book)
                "Watch laga di 👀 " + WatchLogic.describe(res.watch, now) + ". Notification aate hi bina AI ke bata dungi." + access
            }
        }
    }

    @Synchronized
    fun count(ctx: Context): Int {
        val book = load(ctx)
        book.prune(System.currentTimeMillis())
        return book.all().size
    }

    @Synchronized
    fun listText(ctx: Context): String {
        val book = load(ctx)
        val now = System.currentTimeMillis()
        if (book.prune(now) > 0) save(ctx, book)
        val all = book.all()
        if (all.isEmpty()) return "Abhi koi watch nahi lagi hai."
        return all.withIndex().joinToString("\n") { (i, w) -> (i + 1).toString() + ") " + WatchLogic.describe(w, now) }
    }

    @Synchronized
    fun cancel(ctx: Context, number: Int, all: Boolean): String {
        val book = load(ctx)
        if (all) {
            val n = book.clear()
            save(ctx, book)
            return "Saari watches hata di (" + n + ") 🗑"
        }
        val gone = book.cancel(number) ?: return "Is number ki watch nahi mili. Pehle list_watches dekho."
        save(ctx, book)
        return "Watch hata di 🗑: " + WatchLogic.describe(gone, System.currentTimeMillis())
    }

    /** Listener se: naya notification aaya (sirf filter se guzra hua). Watch bajni ho to batao. */
    fun onNotification(ctx: Context, item: NotificationLogic.Item) {
        try {
            val secret = item.text == NotificationLogic.SECRET_TEXT
            val app = ctx.applicationContext
            var fired: List<Watch> = emptyList()
            synchronized(this) {
                val book = load(app)
                if (book.all().isEmpty()) return
                fired = book.onNotification(item.key + "|" + item.text, item.app, item.title, item.text, secret, System.currentTimeMillis())
                save(app, book)
            }
            for (w in fired) announce(app, w, item)
        } catch (e: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun announce(ctx: Context, w: Watch, item: NotificationLogic.Item) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Jarvi watch", NotificationManager.IMPORTANCE_HIGH))
            }
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val title = WatchLogic.line(w, item.app, item.title, item.text)
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title.take(60))
                .setContentText(title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(title))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            NotificationManagerCompat.from(ctx).notify(7800 + w.id, n)
        } catch (e: Exception) {
        }
        if (w.speak) {
            try {
                DrivingSpeaker.say(ctx, DeviceEventLogic.spoken(WatchLogic.spoken(w, item.app, item.title)))
            } catch (e: Exception) {
            }
        }
    }
}
