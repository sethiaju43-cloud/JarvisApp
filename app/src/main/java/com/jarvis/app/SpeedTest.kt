package com.jarvis.app

import android.content.Context

/*
 * Model speed test: har provider (jiski key lagi hai) ko ek chhoti request, sab ek saath, aur naapna ki kaun kitna tez hai.
 * Naapi hui speed router ke order mein bhi kaam aati hai (jo tez hai wo pehle).
 */
object SpeedTest {

    /** Is provider ke alawa kitne providers ki key lagi hai aur chalu hain */
    fun otherKeyed(ctx: Context, id: String): Int =
        ProviderRegistry.presets.count { it.id != id && ProviderRegistry.enabled(ctx, it.id) && ProviderRegistry.key(ctx, it.id).isNotBlank() }

    fun run(ctx: Context): String {
        val app = ctx.applicationContext
        val ps = ProviderRegistry.presets.filter { ProviderRegistry.enabled(app, it.id) && ProviderRegistry.key(app, it.id).isNotBlank() }
        if (ps.isEmpty()) return "Koi API key nahi lagi, speed test kisi par nahi chal sakta. Settings -> Providers mein key daalo."
        val rows = java.util.Collections.synchronizedList(ArrayList<SpeedRow>())
        val threads = ArrayList<Thread>()
        for (p in ps) {
            val t = Thread({
                val model = try {
                    ProviderRegistry.chain(app, p.id).firstOrNull() ?: ""
                } catch (e: Exception) {
                    ""
                }
                val t0 = System.currentTimeMillis()
                val res = try {
                    ProviderRegistry.ping(app, p.id)
                } catch (e: Exception) {
                    "❌ " + (e.message ?: "error")
                }
                val ms = System.currentTimeMillis() - t0
                rows.add(SpeedRow(p.name, model, ms, res.startsWith("✅"), res))
            }, "jarvi-speed-" + p.id)
            t.isDaemon = true
            t.start()
            threads.add(t)
        }
        for (t in threads) {
            try {
                t.join(32_000L)
            } catch (e: InterruptedException) {
            }
        }
        val done = ArrayList<SpeedRow>(rows)
        // Jo 32 second mein laute hi nahi unhe bhi dikhao
        for (p in ps) if (done.none { it.provider == p.name }) done.add(SpeedRow(p.name, "", 32_000L, false, "jawab nahi aaya (32 sec)"))
        return SpeedLogic.formatTable(done)
    }
}
