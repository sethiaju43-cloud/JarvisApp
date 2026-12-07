package com.jarvis.app

import android.content.Context

/*
 * Jarvis ke andar ke errors ek jagah likhna (sirf phone mein, kahin bheja nahi jaata).
 * "error batao" bolne par dikhte hain. Crash bhi yahan likha jaata hai.
 * Dhyan: purane chhupe (khaali catch) errors isme nahi aate, sirf jo yahan record() se likhe jaayein aur crash.
 */
object ErrorLog {

    private const val PREFS = "jarvis_errlog"
    private const val KEY = "log"

    @Volatile
    private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                record(app, "CRASH(" + t.name + ")", e)
            } catch (x: Throwable) {
            }
            if (prev != null) prev.uncaughtException(t, e)
        }
    }

    @Synchronized
    fun record(ctx: Context, tag: String, e: Throwable) {
        val top = e.stackTrace.firstOrNull { it.className.startsWith("com.jarvis") }
        val where = if (top != null) " @" + top.fileName + ":" + top.lineNumber else ""
        recordText(ctx, tag, e.javaClass.simpleName + ": " + (e.message ?: "") + where)
    }

    @Synchronized
    fun recordText(ctx: Context, tag: String, msg: String) {
        try {
            val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val next = ErrorLogLogic.append(sp.getString(KEY, "") ?: "", ErrEntry(System.currentTimeMillis(), tag, msg))
            sp.edit().putString(KEY, next).commit()
        } catch (x: Throwable) {
        }
    }

    fun recent(ctx: Context, n: Int): List<ErrEntry> {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ErrorLogLogic.parse(sp.getString(KEY, "") ?: "").takeLast(n).reversed()
    }

    fun count(ctx: Context): Int {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ErrorLogLogic.parse(sp.getString(KEY, "") ?: "").size
    }

    fun clear(ctx: Context) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
