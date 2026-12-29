package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/*
 * Tool-calling ka Android hissa: provider ko request bhejna (AndroidToolLlm) aur tools chalana (AndroidToolRunner).
 * Settings mein "Naya tool-calling brain (beta)" ON ho tabhi chalta hai. Koi bhi dikkat ho to null/Failed
 * lautata hai aur Brain purane (text-protocol) tareeke par chala jata hai.
 */
object ToolBrain {

    fun enabled(ctx: Context): Boolean = Prefs.bool(ctx, "tools_mode", true)

    /** Pichle tool-mode kaam ka trace (memory mein, "tool trace" bolne par dikhta hai) */
    @Volatile
    var lastTrace: String = ""

    /** Abhi chal rahe kaam ka user ka asli command (background kaam ke jawab ko yaad rakhne ke liye key) */
    @Volatile
    var currentCommand: String = ""

    fun traceReport(): String =
        if (lastTrace.isBlank()) "Abhi tak tool-mode ka koi kaam nahi hua." else "Pichla tool-mode trace:\n" + lastTrace

    fun system(ctx: Context, timeLine: String, memLine: String): String =
        Prompts.toolOnly(ctx, timeLine, memLine) + ToolPrompt.RULES + UNDERSTAND

    private const val UNDERSTAND = "\n\nSAMAJH KE NIYAM:\n" +
        "1. User bolkar likhta hai, shabd galat ho sakte hain. Matlab samjho: kya kaam, kisko, kaunsi cheez.\n" +
        "2. Message, photo ya file bhejne se pehle ek line mein dohrao (kisko, kya) aur haan/na pucho.\n" +
        "3. Naam, photo ya file mein shak ho to andaza mat lagao, ek chhota sawaal pucho.\n" +
        "4. Har kadam ke baad screen dekho. Ek button dabna kaam poora hona nahi hai.\n" +
        "5. Kaam na ho to saaf batao kahan atka."

    /** null = tool path use nahi ho sakta (koi online provider nahi), Brain purane tareeke se chale */
    fun run(ctx: Context, history: List<Pair<String, String>>, system: String, stop: () -> Boolean, command: String = ""): AgentResult? {
        // Budget yahan bhi lagu hai (router jaisa): limit poori ho to purana tareeka chale (wo local model ya budget message dega)
        val budget = Budget.state(ctx)
        if (budget.exceeded) {
            lastTrace = "Budget poora ho gaya: tool mode skip hua, purana tareeka chala."
            return null
        }
        Budget.alertOnce(ctx, budget)?.let { ModelRouter.onStatus?.invoke(it) }
        currentCommand = command
        Favorites.install(ctx)
        val llm = AndroidToolLlm(ctx, system)
        if (!llm.hasCandidates()) {
            lastTrace = "Koi online provider available nahi (tool mode skip hua, purana tareeka chala)."
            return null
        }
        val confirm = ctx.applicationContext.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
            .getBoolean("confirm_send", true)
        val agent = ToolAgent(llm, AndroidToolRunner(ctx, stop), confirm, maxRounds = 12, maxCalls = 20, resultLimit = 3500, stop = stop, fastCommand = if (command.isBlank()) null else command)
        val res = agent.run(ContextTrimmer.trim(history, 6000))
        val tail = when (res) {
            is AgentResult.Done -> "DONE: " + res.text.take(120)
            is AgentResult.NeedConfirm -> "NEED CONFIRM: " + res.line
            is AgentResult.Failed -> "FAILED (purana tareeka chalega): " + res.reason
        }
        lastTrace = (agent.trace + tail).joinToString("\n")
        // Kaam poora hua aur theek raha: seekh lo, taaki agli baar bina API ke ho jaye
        val finished = (res is AgentResult.Done && !res.text.contains("😕") && res.text != "Ruk gayi 🛑") || res is AgentResult.NeedConfirm
        if (finished && !LearnGuard.skip(command, (res as? AgentResult.Done)?.text.orEmpty()) && !stop() && command.isNotBlank() && TaskMemory.learn(ctx, command, agent.executedCalls, agent.hadFailure)) {
            val note = "\n🧠 Ye tareeka yaad kar liya: agli baar yahi kaam bina API ke ho jayega."
            if (res is AgentResult.Done) return AgentResult.Done(res.text + note, res.steps)
            if (res is AgentResult.NeedConfirm) return AgentResult.NeedConfirm(res.question + note, res.line, res.steps)
        }
        return res
    }
}

class AndroidToolLlm(private val ctx: Context, private val system: String, private val task: Task = Task.PHONE) : ToolLlm {

    private class Cand(val providerId: String, val model: String)

    private val json = "application/json".toMediaType()
    private val cands = ArrayList<Cand>()
    private val bad = HashSet<String>()

    init {
        try {
            for (b in ModelRouter.plan(ctx, task, false)) {
                if (b.isLocal) continue
                val pid = b.id.substringBefore("|")
                val model = b.id.substringAfter("|", "")
                if (model.isBlank() || ProviderRegistry.preset(pid) == null) continue
                if (ModelRouter.health.inCooldown(pid)) continue
                if (ToolCapability.isMarked(Prefs.str(ctx, "toolbad_" + pid + "|" + model, ""), System.currentTimeMillis())) continue
                cands.add(Cand(pid, model))
                if (cands.size >= 3) break
            }
        } catch (e: Exception) {
            cands.clear()
        }
    }

    fun hasCandidates(): Boolean = cands.isNotEmpty()

    override fun next(turns: List<ToolTurn>, tools: List<ToolSpec>): ToolTurn.Model {
        if (Budget.state(ctx).exceeded) throw ToolAdapterException("Budget poora ho gaya")
        var lastErr = "koi provider nahi"
        for (c in cands) {
            val k = c.providerId + "|" + c.model
            if (k in bad) continue
            val p = ProviderRegistry.preset(c.providerId) ?: continue
            val label = ProviderRegistry.title(ctx, p)
            UsageStats.hit(ctx, label)
            val t0 = System.currentTimeMillis()
            val raw: String = try {
                post(p, c.model, turns, tools)
            } catch (e: CallFail) {
                UsageStats.failure(ctx, label)
                lastErr = e.message ?: "fail"
                if (e.kind == ErrKind.AUTH) ModelRouter.health.cooldown(c.providerId, 10 * 60_000L, "API key galat ya expire")
                else if (e.kind == ErrKind.NETWORK) {
                    val slow = SpeedLogic.isTimeoutText(e.message)
                    ModelRouter.health.cooldown(c.providerId, if (slow) SpeedLogic.timeoutCooldownMs(SpeedTest.otherKeyed(ctx, c.providerId)) else 30_000L, if (slow) "dheema/timeout" else "internet/server dikkat")
                    if (slow) ProviderRegistry.recordLatency(ctx, c.providerId, c.model, SpeedLogic.TIMEOUT_PENALTY_MS)
                }
                else {
                    bad.add(k)
                    if (ToolCapability.isToolRejection(e.kind, lastErr)) {
                        Prefs.setStr(ctx, "toolbad_" + k, System.currentTimeMillis().toString())
                    }
                }
                continue
            }
            try {
                val m = if (p.kind == ProviderKind.GEMINI) GeminiToolAdapter.parse(raw) else OpenAiToolAdapter.parse(raw)
                try {
                    var chars = system.length
                    for (t in turns) if (t is ToolTurn.User) chars += t.text.length
                    UsageStats.tokens(ctx, true, UsageStats.estTokens(chars), UsageStats.estTokens(m.text.length + 40 * m.calls.size))
                } catch (e: Exception) {
                }
                ProviderRegistry.recordLatency(ctx, c.providerId, c.model, System.currentTimeMillis() - t0)
                return m
            } catch (e: ToolAdapterException) {
                lastErr = e.message ?: "jawab samajh nahi aaya"
                bad.add(k)
            }
        }
        throw ToolAdapterException(lastErr)
    }

    private class CallFail(val kind: ErrKind, msg: String) : Exception(msg)

    /** Pehle "kam socho" ke saath; model us field ko na samjhe (400) to bina uske dobara */
    private fun post(p: ProviderPreset, model: String, turns: List<ToolTurn>, tools: List<ToolSpec>): String {
        try {
            return postOnce(p, model, turns, tools, true)
        } catch (e: CallFail) {
            if (p.kind == ProviderKind.GEMINI && e.kind == ErrKind.BAD_REQUEST && (e.message ?: "").lowercase().contains("think")) {
                return postOnce(p, model, turns, tools, false)
            }
            throw e
        }
    }

    private fun postOnce(p: ProviderPreset, model: String, turns: List<ToolTurn>, tools: List<ToolSpec>, think: Boolean): String {
        val key = ProviderRegistry.key(ctx, p.id)
        val base = ProviderRegistry.baseUrl(ctx, p.id)
        val rb = Request.Builder()
        val body: JSONObject
        if (p.kind == ProviderKind.GEMINI) {
            if (key.isBlank()) throw CallFail(ErrKind.AUTH, "Gemini API key nahi hai")
            body = GeminiToolAdapter.buildRequest(system, turns, tools)
            if (think) SpeedLogic.applyThinking(body, model, Task.PHONE)
            rb.url(base + "/models/" + model + ":generateContent").header("x-goog-api-key", key)
        } else {
            if (!Net.isHttps(base)) throw CallFail(ErrKind.BAD_REQUEST, "Sirf https:// URL allowed hai")
            if (key.isBlank() && !p.custom) throw CallFail(ErrKind.AUTH, p.name + " API key nahi hai")
            body = OpenAiToolAdapter.buildRequest(model, system, turns, tools)
            body.put("temperature", 0.3)
            rb.url("$base/chat/completions")
            if (key.isNotBlank()) rb.header("Authorization", "Bearer $key")
        }
        rb.post(body.toString().toRequestBody(json))
        try {
            val out: String = NetFast.client.newCall(rb.build()).execute().use { r ->
                val raw = r.body?.string() ?: ""
                if (!r.isSuccessful) {
                    val msg = OnlineParsers.errorMessage(raw, r.code)
                    throw CallFail(ErrorClassifier.classify(r.code, msg), msg)
                }
                raw
            }
            return out
        } catch (e: CallFail) {
            throw e
        } catch (e: Exception) {
            ModelRouter.lastNetError = e.javaClass.simpleName
            Net.clearDnsCache()
            throw CallFail(ErrKind.NETWORK, "Internet ya API mein dikkat: " + OnlineParsers.redact(e.message ?: ""))
        }
    }
}

class AndroidToolRunner(private val ctx: Context, private val stop: () -> Boolean = { false }) : ToolRunner {

    // Ye tools screen badalte hain: agla kadam lene se pehle thoda ruko
    private val uiTools = setOf("open_app", "tap_text", "type_text", "scroll_screen", "go_home", "go_back", "open_recents", "open_settings", "navigate", "open_url", "play_music")

    override fun run(call: ToolCall): ToolOutput {
        return try {
            when (call.name) {
                "read_screen_text" -> readScreen()
                "search_web" -> searchWeb(call.args.optString("query", ""))
                "get_current_time" -> ToolOutput(
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm, EEEE", java.util.Locale.ENGLISH).format(java.util.Date()),
                    silent = true
                )
                "remember_fact" -> remember(call.args.optString("fact", ""))
                "find_tool" -> findTool(call.args.optString("query", ""))
                "get_weather" -> weather(call.args.optString("city", ""))
                "read_clipboard" -> readClipboard()
                "read_url" -> readUrl(call.args.optString("url", ""))
                "media_control" -> mediaControl(call.args.optString("action", ""))
                "now_playing" -> ToolOutput(LocalSkills.run(ctx, LocalCmd.NowPlaying), silent = true)
                "show_alarms" -> ToolOutput(LocalSkills.run(ctx, LocalCmd.ShowAlarms))
                "set_ringer_mode" -> ToolOutput(LocalSkills.run(ctx, LocalCmd.Ringer(call.args.optString("mode", "normal"))))
                "copy_to_clipboard" -> ToolOutput(LocalSkills.run(ctx, LocalCmd.ClipWrite(call.args.optString("text", ""))))
                "calculate" -> ToolOutput(LocalSkills.run(ctx, LocalCmd.Calc(call.args.optString("expression", ""))), silent = true)
                "add_reminder" -> addReminder(call.args)
                "list_reminders" -> listReminders()
                "cancel_reminder" -> cancelReminder(call.args.optInt("number", 0))
                "add_todo" -> addTodo(call.args.optString("text", ""))
                "list_todos" -> listTodos()
                "set_driving_mode" -> drivingMode(call.args.optBoolean("on", true))
                "recall_memory" -> recall(call.args.optString("query", ""))
                "share_text" -> shareText(call.args.optString("text", ""))
                "compose_email" -> composeEmail(call.args)
                "open_dialer" -> openDialer(call.args.optString("number", ""))
                "start_background_task" -> ToolOutput(SubAgentRunner.start(ctx, call.args.optString("kind", ""), call.args.optString("brief", ""), call.args.optInt("workers", 1), call.args.optBoolean("fresh", false)))
                "add_routine" -> ToolOutput(Routines.addFromArgs(ctx, call.args))
                "list_routines" -> ToolOutput(Routines.listText(ctx), silent = true)
                "remove_routine" -> ToolOutput(Routines.removeByNumber(ctx, call.args.optInt("number", 0)))
                "set_event_trigger" -> ToolOutput(DeviceEvents.setFromArgs(ctx, call.args))
                "list_event_triggers" -> ToolOutput(DeviceEvents.listText(ctx), silent = true)
                "read_screen_elements" -> ScreenTools.readElements(ctx)
                "tap_element" -> withShot(ScreenTools.tapElement(ctx, call.args.optInt("id", 0)))
                "tap_coordinates" -> withShot(ScreenTools.tapCoordinates(ctx, call.args.optInt("x", 0), call.args.optInt("y", 0)))
                "swipe_screen" -> withShot(ScreenTools.swipe(ctx, call.args.optString("direction", "up")))
                "scroll_to" -> withShot(ScreenTools.scrollTo(ctx, call.args.optString("text", ""), call.args.optString("direction", "down"), call.args.optInt("max_scrolls", 8), stop))
                "wait_for_screen_text" -> ScreenTools.waitForText(ctx, call.args.optString("text", ""), call.args.optInt("timeout_seconds", 15), stop)
                "wait" -> ScreenTools.pause(call.args.optInt("seconds", 1), stop)
                "get_lock_state" -> ScreenTools.lockState(ctx)
                "list_tasks" -> ToolOutput(TaskMemory.listText(ctx), silent = true)
                "forget_task" -> ToolOutput(TaskMemory.forget(ctx, call.args.optInt("number", 0)))
                "export_skills" -> ToolOutput(BackupTools.export(ctx))
                "cache_status" -> ToolOutput(AnswerCache.statusText(ctx), silent = true)
                "clear_cache" -> ToolOutput(AnswerCache.clear(ctx))
                "watch_for" -> ToolOutput(NotificationWatch.addFromArgs(ctx, call.args))
                "list_watches" -> ToolOutput(NotificationWatch.listText(ctx), silent = true)
                "cancel_watch" -> ToolOutput(NotificationWatch.cancel(ctx, call.args.optInt("number", 0), call.args.optBoolean("all", false)))
                "run_diagnosis" -> ToolOutput(Doctor.report(ctx))
                "add_favorite" -> ToolOutput(Favorites.add(ctx, call.args.optString("alias", ""), call.args.optString("number", "")))
                "list_favorites" -> ToolOutput(Favorites.listText(ctx), silent = true)
                "remove_favorite" -> ToolOutput(Favorites.remove(ctx, call.args.optInt("number", 0)))
                "speed_test" -> ToolOutput(SpeedTest.run(ctx))
                "job_status" -> ToolOutput(ToolPrompt.untrusted("BACKGROUND TASK", SubAgentRunner.status(call.args.optInt("id", 0))), silent = true)
                "cancel_job" -> ToolOutput(SubAgentRunner.cancel(call.args.optInt("id", 0)))
                "set_phone_setting" -> ToolOutput(FastPhone.applySetting(ctx, call.args.optString("setting", ""), call.args.optBoolean("on", true)))
                "set_brightness" -> ToolOutput(FastPhone.applyBrightness(ctx, call.args.optInt("percent", 50)))
                else -> legacy(call)
            }
        } catch (e: Exception) {
            ToolOutput("Ye kaam nahi ho paya 😕 (" + OnlineParsers.redact(e.message ?: e.javaClass.simpleName).take(80) + ")")
        }
    }

    private fun legacy(call: ToolCall): ToolOutput {
        val line = ToolRegistry.legacyLine(call) ?: return ToolOutput("This tool is not supported yet.")
        val before = if (call.name in uiTools) screenHash() else 0
        val res = PhoneActions.interpret(ctx, line)
        if (call.name in uiTools) settle(before)
        // Screen badalne wale kaam ke baad nayi screen ka text saath bhejo: model ko alag read_screen_text nahi bulana padta
        val snap = if (call.name in screenAfter) screenSnapshot() else ""
        return ToolOutput(if (snap.isEmpty()) res else res + "\n" + snap)
    }

    /** Screen badalne wale naye tools ke baad bhi nayi screen saath bhejo (runner ne confirm maanga ho to nahi) */
    private fun withShot(o: ToolOutput): ToolOutput {
        if (o.confirmLine != null) return o
        val s = screenSnapshot()
        return if (s.isEmpty()) o else ToolOutput(o.text + "\n" + s, o.reveal, o.silent)
    }

    private fun screenHash(): Int = try {
        JarvisAccessibilityService.instance?.readScreenText()?.hashCode() ?: 0
    } catch (e: Exception) {
        0
    }

    /** UI kaam ke baad screen badal ke thham jaaye to turant aage badho. Badli hi nahi to pehle ki tarah poora 1.5 sec ruko */
    private fun settle(before: Int) {
        val end = System.currentTimeMillis() + 1500L
        var prev = before
        var changed = false
        try {
            while (System.currentTimeMillis() < end) {
                Thread.sleep(150)
                val h = screenHash()
                if (h != before) changed = true
                if (changed && h == prev) return
                prev = h
            }
        } catch (e: InterruptedException) {
        }
    }

    private val screenAfter = setOf("open_app", "tap_text", "type_text", "scroll_screen", "go_home", "go_back", "open_recents")

    private fun screenSnapshot(): String {
        if (!Prefs.screenToAi(ctx)) return ""
        val svc = JarvisAccessibilityService.instance ?: return ""
        if (svc.isPrivateApp()) return "(Ab private app khula hai, iski screen nahi padh sakti.)"
        val s = svc.readScreenText()
        if (s.isBlank()) return ""
        return ToolPrompt.untrusted("SCREEN NOW", s.take(1200))
    }

    private fun readScreen(): ToolOutput {
        if (!Prefs.screenToAi(ctx)) {
            return ToolOutput("User ne Privacy setting mein screen text AI ko bhejna band kiya hai. Settings -> Privacy mein allow karne par hi padh sakti ho.", silent = true)
        }
        val svc = JarvisAccessibilityService.instance
            ?: return ToolOutput("Accessibility band ya atak gayi hai, screen padh nahi sakti. Jarvis Phone Control OFF phir ON karna padega.", silent = true)
        if (svc.isPrivateApp()) {
            return ToolOutput("Ye private app hai (bank, UPI, message ya password), iski screen nahi padh sakti.", silent = true)
        }
        val s = svc.readScreenText()
        val body = if (s.isBlank()) "(screen par koi text nahi mila)" else s.take(2500)
        return ToolOutput(ToolPrompt.untrusted("SCREEN TEXT", body), silent = true)
    }

    // ---- naye tools: mausam, clipboard padhna, link padhna ----

    private fun httpText(url: String, max: Int = 200_000): String {
        val req = okhttp3.Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android) Jarvi").build()
        return Net.api.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP " + r.code)
            r.peekBody(max.toLong()).string()
        }
    }

    private fun weatherWord(code: Int): String = when (code) {
        0 -> "aasmaan saaf"
        1, 2, 3 -> "halke baadal"
        45, 48 -> "kohra"
        in 51..57 -> "halki phuhaar"
        in 61..67 -> "baarish"
        in 71..77 -> "baraf"
        in 80..82 -> "baarish ki bauchhar"
        in 95..99 -> "aandhi-toofan"
        else -> "mausam badalta hua"
    }

    private fun weather(cityIn: String): ToolOutput {
        val city = cityIn.trim()
        if (city.isBlank()) return ToolOutput("Kaun se sheher ka mausam? Sheher ka naam poochho.", silent = true)
        return try {
            val g = httpText("https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&name=" + java.net.URLEncoder.encode(city, "UTF-8"))
            val hit = org.json.JSONObject(g).optJSONArray("results")?.optJSONObject(0)
                ?: return ToolOutput("'" + city + "' naam ka sheher nahi mila. Naam dobara bolo.", silent = true)
            val lat = hit.optDouble("latitude")
            val lon = hit.optDouble("longitude")
            val name = hit.optString("name", city)
            val w = httpText(
                "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1"
            )
            val j = org.json.JSONObject(w)
            val c = j.getJSONObject("current")
            val d = j.getJSONObject("daily")
            val line = name + ": abhi " + Math.round(c.getDouble("temperature_2m")) + " degree (mehsoos " +
                Math.round(c.getDouble("apparent_temperature")) + "), " + weatherWord(c.optInt("weather_code", 0)) +
                ", nami " + c.optInt("relative_humidity_2m") + " percent, hawa " + Math.round(c.getDouble("wind_speed_10m")) + " km/h. " +
                "Aaj kam se kam " + Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)) +
                ", zyada se zyada " + Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)) +
                " degree, baarish ki sambhavna " + d.getJSONArray("precipitation_probability_max").optInt(0) + " percent."
            ToolOutput(ToolPrompt.untrusted("WEATHER open-meteo.com", line), silent = true)
        } catch (e: Exception) {
            ToolOutput("Mausam abhi nahi mil paya (internet ya server ki dikkat): " + (e.message ?: "").take(80), silent = true)
        }
    }

    private fun readClipboard(): ToolOutput {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val t = try { cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() } catch (e: Exception) { null }
        if (t.isNullOrBlank()) {
            return ToolOutput("Clipboard khali hai (ya Android ne abhi padhne nahi diya, app khula rakhke dobara bolo).", silent = true)
        }
        if (Regex("^\\s*[0-9]{4,8}\\s*$").matches(t)) {
            return ToolOutput("Clipboard mein ek code (OTP jaisa) hai. Privacy ke liye main use nahi padhungi.", silent = true)
        }
        return ToolOutput(ToolPrompt.untrusted("CLIPBOARD", t.take(1500)), silent = true)
    }

    private fun htmlToText(h: String): String {
        var s = h.replace(Regex("(?is)<(script|style|noscript|svg|head)\\b.*?</\\1>"), " ")
        s = s.replace(Regex("(?is)<br\\s*/?>|</p>|</div>|</li>|</h[1-6]>"), "\n")
        s = s.replace(Regex("(?s)<[^>]*>"), " ")
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
        s = s.replace(Regex("[ \\t\\u00A0]+"), " ").replace(Regex("\\s*\\n\\s*"), "\n").trim()
        return s
    }

    private fun readUrl(urlIn: String): ToolOutput {
        val url = urlIn.trim()
        val u = try { java.net.URI(url) } catch (e: Exception) { null }
        val host = u?.host?.lowercase() ?: ""
        val scheme = u?.scheme?.lowercase() ?: ""
        if ((scheme != "http" && scheme != "https") || host.isBlank()) {
            return ToolOutput("Ye link sahi nahi lag raha.", silent = true)
        }
        val privateHost = host == "localhost" || host.endsWith(".local") || host.endsWith(".internal") || host.contains(":") ||
            Regex("^(10\\.|127\\.|192\\.168\\.|169\\.254\\.|172\\.(1[6-9]|2[0-9]|3[01])\\.|0\\.)").containsMatchIn(host)
        if (privateHost) return ToolOutput("Ye ghar ya private network ka link hai, ise nahi kholungi.", silent = true)
        return try {
            val text = htmlToText(httpText(url, 300_000))
            if (text.isBlank()) ToolOutput("Page se text nahi mila (shayad JavaScript wala page hai).", silent = true)
            else ToolOutput(ToolPrompt.untrusted("WEB PAGE " + host, text.take(3500)), silent = true)
        } catch (e: Exception) {
            ToolOutput("Link nahi khul paya: " + (e.message ?: "").take(80), silent = true)
        }
    }

    private fun searchWeb(q: String): ToolOutput {
        val r = SearchService.search(ctx, q)
        if (r.hits.isEmpty()) {
            return ToolOutput("Search se kuch nahi mila" + (if (r.error.isNotBlank()) " (" + r.error.take(80) + ")" else ""), silent = true)
        }
        return ToolOutput(ToolPrompt.untrusted("SEARCH RESULTS", SearchFormat.promptBlock(r.hits)), silent = true)
    }

    private fun remember(fact: String): ToolOutput {
        val msg = when (MemoryStore.add(ctx, fact, "fact", auto = false)) {
            MemoryStore.AddResult.SAVED -> "Theek hai, yaad rakh liya 📝"
            MemoryStore.AddResult.DUPLICATE -> "Ye mujhe pehle se yaad hai 🙂"
            MemoryStore.AddResult.SENSITIVE_PENDING -> "Ye nijji jaankari lagti hai, isliye user ki haan ke bina save nahi ki 🔒"
            MemoryStore.AddResult.DISABLED -> "Memory band hai. Settings -> Memory mein chalu karo."
            MemoryStore.AddResult.TOO_SHORT -> "Kya yaad rakhun? Thoda aur batao 🙂"
        }
        return ToolOutput(msg)
    }

    private fun mediaControl(action: String): ToolOutput {
        val cmd = when (action) {
            "play" -> LocalCmd.MediaPlay
            "pause" -> LocalCmd.MediaPause
            "next" -> LocalCmd.MediaNext
            "previous" -> LocalCmd.MediaPrev
            else -> return ToolOutput("Unknown action.")
        }
        return ToolOutput(LocalSkills.run(ctx, cmd))
    }

    private fun addReminder(a: JSONObject): ToolOutput {
        val tz = java.util.TimeZone.getDefault()
        val whenMs = ToolTime.parse(a.optString("datetime", ""), tz)
            ?: return ToolOutput("Ye date/time samajh nahi aaya 😕 Sahi date aur time ke saath dobara try karo.")
        val now = System.currentTimeMillis()
        if (whenMs <= now + 10_000L) return ToolOutput("Ye time nikal chuka hai 😕 Aage ka time batao.")
        val repeat = a.optBoolean("repeat_daily", false)
        val msg = a.optString("message", "")
        val item = Reminders.add(ctx, whenMs, msg, repeat)
            ?: return ToolOutput("Reminders ki limit (" + Reminders.MAX_ITEMS + ") poori ho gayi. Kuch hata do 🗑")
        var s = "Theek hai ⏰ " + ReminderLogic.describe(whenMs, now, tz) + (if (repeat) " (roz)" else "") + " yaad dilaungi: " + item.message
        if (!Reminders.notificationsAllowed(ctx)) {
            s += "\n⚠️ Notification band hai, isliye reminder dikhega nahi. Settings -> Permissions mein 'Notifications' Allow karo."
        }
        return ToolOutput(s)
    }

    private fun listReminders(): ToolOutput {
        val items = Reminders.list(ctx)
        if (items.isEmpty()) return ToolOutput("Abhi koi reminder nahi hai.", silent = true)
        val tz = java.util.TimeZone.getDefault()
        val now = System.currentTimeMillis()
        val sb = StringBuilder()
        for ((i, r) in items.withIndex()) {
            sb.append(i + 1).append(") ").append(ReminderLogic.describe(r.whenMs, now, tz))
                .append(if (r.repeatDaily) " (roz)" else "").append(": ").append(r.message).append("\n")
        }
        return ToolOutput(sb.toString().trim(), silent = true)
    }

    private fun cancelReminder(number: Int): ToolOutput {
        val items = Reminders.list(ctx)
        if (number < 1 || number > items.size) return ToolOutput("Is number ka reminder nahi mila. Pehle list_reminders dekho.")
        val r = items[number - 1]
        Reminders.remove(ctx, r.id)
        return ToolOutput("Reminder hata diya 🗑: " + r.message)
    }

    private fun addTodo(text: String): ToolOutput {
        val item = Todos.add(ctx, text) ?: return ToolOutput("To-do list bhar gayi (" + Todos.MAX_ITEMS + "). Kuch hata do 🗑")
        val pending = Todos.list(ctx).count { !it.done }
        return ToolOutput("Todo mein jod diya ✅: " + item.text + " (ab " + pending + " kaam baaki)")
    }

    private fun listTodos(): ToolOutput {
        val pending = Todos.list(ctx).filter { !it.done }
        if (pending.isEmpty()) return ToolOutput("Todo list khali hai 🎉", silent = true)
        val sb = StringBuilder()
        for ((i, t) in pending.withIndex()) sb.append(i + 1).append(") ").append(t.text).append("\n")
        return ToolOutput(sb.toString().trim(), silent = true)
    }

    private fun launch(i: Intent): Boolean {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(i)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun drivingMode(on: Boolean): ToolOutput {
        if (on) {
            DrivingMode.turnOn(ctx)
            var s = "Driving mode chalu 🚗 (" + DrivingMode.DEFAULT_HOURS + " ghante ke liye). Ab chhote jawab aur naye message bolkar sunaungi. Dhyan se chalana 🙏"
            if (!JarviNotificationListener.isEnabled(ctx)) {
                s += "\n(Message sunane ke liye Settings -> Permissions -> 'Notification access' Allow karo.)"
            }
            return ToolOutput(s)
        }
        val was = DrivingMode.isOn(ctx)
        DrivingMode.turnOff(ctx)
        return ToolOutput(if (was) "Driving mode band ✅" else "Driving mode pehle se band tha 🙂")
    }

    private fun recall(q: String): ToolOutput {
        val l = MemoryStore.contextLine(ctx, q)
        if (l.isBlank()) return ToolOutput("Is baare mein mujhe kuch yaad nahi.", silent = true)
        return ToolOutput(ToolPrompt.untrusted("MEMORY", l), silent = true)
    }

    private fun shareText(text: String): ToolOutput {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, text)
        return if (launch(Intent.createChooser(i, "Share"))) ToolOutput("Share menu khol diya 📤 App chuno aur bhej do.")
        else ToolOutput("Share menu nahi khul paya 😕")
    }

    private fun composeEmail(a: JSONObject): ToolOutput {
        val to = a.optString("to", "")
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(to)))
        i.putExtra(Intent.EXTRA_SUBJECT, a.optString("subject", ""))
        i.putExtra(Intent.EXTRA_TEXT, a.optString("body", ""))
        return if (launch(i)) ToolOutput("Email ka draft khol diya ✉️ Bhejna aapko hai, maine kuch bheja nahi.")
        else ToolOutput("Email app nahi khul paya 😕")
    }

    private fun openDialer(number: String): ToolOutput {
        val i = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
        return if (launch(i)) ToolOutput("Dialer khol diya 📞 (call lagayi nahi, aap dabaoge to lagegi)")
        else ToolOutput("Dialer nahi khul paya 😕")
    }

    private fun findTool(q: String): ToolOutput {
        val found = ToolRegistry.search(q)
        if (found.isEmpty()) return ToolOutput("No matching tool found.", silent = true)
        val names = ArrayList<String>()
        for (t in found) names.add(t.name)
        return ToolOutput("Now available: " + names.joinToString(", ") + ". You can call them.", names, silent = true)
    }
}
