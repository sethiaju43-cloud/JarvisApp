package com.jarvis.app

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat

class SettingsActivity : ScreenActivity() {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var voiceInfo: android.widget.TextView? = null

    override fun screenTitle() = "Settings"

    private val routeNames = listOf(
        RouteModes.AUTO to "Auto (online pehle, na chale to local)",
        RouteModes.ONLINE to "Sirf online",
        RouteModes.LOCAL_FIRST to "Local pehle (privacy/offline)",
        RouteModes.LOCAL_ONLY to "Sirf local (internet kabhi nahi)"
    )

    override fun build() {
        val c = this
        if (tts == null) {
            tts = TextToSpeech(this, TextToSpeech.OnInitListener { st ->
                ttsReady = st == TextToSpeech.SUCCESS
                refreshVoiceInfo()
            })
        }
        val sp = Prefs.sp(this)

        container.addView(UiKit.button(c, "\uD83C\uDFA8 Design / Theme / Wallpaper badlo") {
            startActivity(Intent(c, DesignActivity::class.java))
        })

        // ---------- AI ----------
        container.addView(UiKit.section(c, "🤖 AI aur Models"))
        container.addView(UiKit.text(c, ModelRouter.statusLine(c), 13f, dim = true))
        container.addView(UiKit.button(c, "📱 Local AI models (offline) + download manager") {
            startActivity(Intent(c, ModelsActivity::class.java))
        })
        container.addView(UiKit.button(c, "☁️ Online AI providers + API keys + Search") {
            startActivity(Intent(c, ProvidersActivity::class.java))
        })
        container.addView(UiKit.button(c, "📊 AI Dashboard (local vs online, bachat)") {
            startActivity(Intent(c, DashboardActivity::class.java))
        })
        container.addView(UiKit.button(c, "🧩 Features (driving, auto-reply, reminders, todo)") {
            startActivity(Intent(c, FeaturesActivity::class.java))
        })
        container.addView(UiKit.button(c, "🎭 3D Avatar chuno (Jarvi ka chehra)") {
            startActivity(Intent(c, AvatarActivity::class.java))
        })
        container.addView(UiKit.button(c, "🧍 3D Character (VRM) — bolta, palak jhapakta") {
            startActivity(Intent(c, Avatar3DActivity::class.java))
        })
        lateinit var f3dA: androidx.appcompat.widget.SwitchCompat
        lateinit var f3dB: androidx.appcompat.widget.SwitchCompat
        val f3dOn = Prefs.bool(c, "float_3d", false)
        val f3dCur = Avatar3DSlots.floatSlot(c)
        f3dA = UiKit.switchRow(c, "Floating Jarvi mein 3D Character 1 (battery zyada lagti hai)", f3dOn && f3dCur == 1) { isOn ->
            if (isOn) {
                Prefs.setInt(c, "float_3d_slot", 1)
                Prefs.setBool(c, "float_3d", true)
                f3dB.isChecked = false
                Avatars.restartFloating(c)
            } else if (Avatar3DSlots.floatSlot(c) == 1) {
                Prefs.setBool(c, "float_3d", false)
                Avatars.restartFloating(c)
            }
        }
        f3dB = UiKit.switchRow(c, "Floating Jarvi mein 3D Character 2", f3dOn && f3dCur == 2) { isOn ->
            if (isOn && !Avatar3DSlots.hasModel(c, 2)) {
                UiKit.toast(c, "Pehle 3D Character screen mein Character 2 ke liye VRM chuno.")
                f3dB.isChecked = false
            } else if (isOn) {
                Prefs.setInt(c, "float_3d_slot", 2)
                Prefs.setBool(c, "float_3d", true)
                f3dA.isChecked = false
                Avatars.restartFloating(c)
            } else if (Avatar3DSlots.floatSlot(c) == 2) {
                Prefs.setBool(c, "float_3d", false)
                Avatars.restartFloating(c)
            }
        }
        container.addView(f3dA)
        container.addView(f3dB)
        container.addView(UiKit.switchRow(c, "🏠 Ghar ke Wi-Fi se judte hi ek kaam karo", Prefs.bool(c, "autowifi_on", false)) {
            Prefs.setBool(c, "autowifi_on", it)
            if (it) WifiAutomation.onEnabled(this)
        })
        container.addView(UiKit.button(c, "🏠 Wi-Fi ka naam aur kaam badlo (ya abhi chala kar dekho)") {
            WifiAutomation.showEditor(this)
        })
        container.addView(UiKit.button(c, "🎭 Character ka naam aur persona (har ek ki alag chat)") {
            Characters.showEditor(this)
        })
        container.addView(UiKit.switchRow(c, "🌙 Raat ka Quiet mode: dheemi awaaz, chhote jawab", Prefs.bool(c, "quiet_on", false)) {
            Prefs.setBool(c, "quiet_on", it)
        })
        container.addView(UiKit.button(c, "🌙 Quiet ka samay aur awaaz badlo") {
            QuietMode.showSettings(this)
        })
        val cur = routeNames.firstOrNull { it.first == Prefs.routeMode(c) }?.second ?: ""
        container.addView(UiKit.button(c, "🔀 Model chunav tareeka: $cur") {
            val ids = routeNames.map { it.second }.toTypedArray()
            AlertDialog.Builder(c).setTitle("Model kaise chune?")
                .setSingleChoiceItems(ids, routeNames.indexOfFirst { it.first == Prefs.routeMode(c) }) { d, i ->
                    Prefs.setStr(c, "route_mode", routeNames[i].first)
                    d.dismiss()
                    rebuild()
                }.show()
        })
        container.addView(UiKit.switchRow(c, "Mushkil jawab ko double-check karo (online, zyada quota lagta hai)", Prefs.doubleCheck(c)) {
            Prefs.setBool(c, "double_check", it)
        })
        container.addView(UiKit.switchRow(c, "Jarvi mujhe pyaar se 'jaan' bulaye", Prefs.callJaan(c)) {
            Prefs.setBool(c, "call_jaan", it)
        })

        // ---------- Voice ----------
        container.addView(UiKit.section(c, "🎤 Voice"))
        val rgLang = RadioGroup(c)
        val rbHi = RadioButton(c).apply { text = "Hindi / Hinglish"; id = 501; setTextColor(ContextCompat.getColor(c, R.color.text_white)) }
        val rbEn = RadioButton(c).apply { text = "English"; id = 502; setTextColor(ContextCompat.getColor(c, R.color.text_white)) }
        val rbOr = RadioButton(c).apply { text = "Odia (\u0B13\u0B21\u0B3C\u0B3F\u0B06), internet chahiye"; id = 503; setTextColor(ContextCompat.getColor(c, R.color.text_white)) }
        rgLang.addView(rbHi); rgLang.addView(rbEn); rgLang.addView(rbOr)
        when (sp.getString("lang", "hi-IN")) {
            "en-IN" -> rbEn.isChecked = true
            "or-IN" -> rbOr.isChecked = true
            else -> rbHi.isChecked = true
        }
        rgLang.setOnCheckedChangeListener { _, id ->
            val picked = when (id) {
                502 -> "en-IN"
                503 -> "or-IN"
                else -> "hi-IN"
            }
            sp.edit().putString("lang", picked).apply()
            refreshVoiceInfo()
            testVoice()
        }
        container.addView(rgLang)

        val saved = VoiceHelper.index(c)
        val rgVoice = RadioGroup(c)
        for (i in VoiceHelper.names.indices) {
            val rb = RadioButton(c)
            rb.id = 1000 + i
            rb.text = VoiceHelper.names[i]
            rb.setTextColor(ContextCompat.getColor(c, R.color.text_white))
            rgVoice.addView(rb)
            if (i == saved) rb.isChecked = true
        }
        rgVoice.setOnCheckedChangeListener { _, id ->
            sp.edit().putInt("voice_idx", id - 1000).apply()
            testVoice()
        }
        container.addView(rgVoice)
        container.addView(UiKit.button(c, "▶ Awaaz sun ke dekho") { testVoice() })
        val info = UiKit.text(c, "", 12f, dim = true)
        voiceInfo = info
        container.addView(info)
        container.addView(UiKit.text(c, VoiceInput.capabilityText(c), 12f, dim = true))
        container.addView(UiKit.button(c, "📥 Offline voice pack (sunne ke liye) download karo") {
            UiKit.toast(c, VoicePack.openRecognitionDownload(c))
        })
        container.addView(UiKit.button(c, "🔊 Offline awaaz (bolne ke liye) download karo") {
            UiKit.toast(c, VoicePack.openTtsData(c))
        })
        val vosk = UiKit.text(c, VoskModels.statusText(c), 12f, dim = true)
        container.addView(vosk)
        container.addView(UiKit.button(c, "🎙 Offline Hindi + English mic download karo (~80 MB)") {
            if (VoskModels.busy) {
                UiKit.toast(c, "Download pehle se chal raha hai")
            } else {
                vosk.text = "Shuru ho raha hai..."
                Thread {
                    val err = VoskModels.installAll(applicationContext) { msg ->
                        runOnUiThread { vosk.text = msg }
                    }
                    runOnUiThread {
                        vosk.text = VoskModels.statusText(c)
                        UiKit.toast(c, err ?: "Offline Hindi + English mic taiyaar ✅")
                    }
                }.start()
            }
        })
        container.addView(UiKit.switchRow(c, "Jawab bolkar sunao (chat mein)", Prefs.speakReplies(c)) { Prefs.setBool(c, "speak_replies", it) })
        container.addView(UiKit.switchRow(c, "Bolne ke baad seedha bhej do (warna pehle text dikhega)", Prefs.voiceAutoSend(c)) { Prefs.setBool(c, "voice_autosend", it) })
        container.addView(UiKit.switchRow(c, "Sirf offline voice (device par, internet nahi)", Prefs.voiceOffline(c)) { Prefs.setBool(c, "voice_offline", it) })
        container.addView(UiKit.text(c, "Mic sirf tab chalta hai jab aap button dabate ho. Background mein chupke se kabhi nahi sunta. (Wake-word / hamesha sunna: pending, jaan-boojhkar nahi banaya.)", 12f, dim = true))
        refreshVoiceInfo()

        // ---------- Meri awaaz (Speaker lock) ----------
        container.addView(UiKit.section(c, "\uD83D\uDD12 Meri awaaz (Speaker lock)"))
        val spkInfo = UiKit.text(c, SpeakerLock.statusText(c), 12f, dim = true)
        container.addView(spkInfo)
        container.addView(UiKit.button(c, "\u2B07\uFE0F Awaaz-pehchaan model download karo (~14 MB)") {
            if (VoskModels.busy) {
                UiKit.toast(c, "Download pehle se chal raha hai")
            } else {
                spkInfo.text = "Shuru ho raha hai..."
                Thread {
                    val err = VoskModels.installSpk(applicationContext) { msg -> runOnUiThread { spkInfo.text = msg } }
                    runOnUiThread {
                        spkInfo.text = SpeakerLock.statusText(c)
                        UiKit.toast(c, err ?: "Awaaz-pehchaan model taiyaar \u2705")
                    }
                }.start()
            }
        })
        container.addView(UiKit.button(c, "\uD83C\uDF99 Meri awaaz sikhao (" + SpeakerLogic.NEEDED + " vakya bolne hain)") {
            if (!SpeakerUi.hasMic(c)) {
                UiKit.toast(c, "Pehle mic permission allow karo")
                startActivity(Intent(c, PermissionsActivity::class.java))
            } else if (SpeakerLock.baseDir(c) == null || !SpeakerLock.installed(c)) {
                UiKit.toast(c, SpeakerLock.notReadyMsg(c))
            } else {
                SpeakerUi.enroll(c) { rebuild() }
            }
        })
        container.addView(UiKit.switchRow(c, "Sirf meri awaaz sunna (Speaker lock)", Prefs.bool(c, "speaker_lock", false)) { on ->
            if (on && !SpeakerLock.ready(c)) {
                Prefs.setBool(c, "speaker_lock", false)
                UiKit.toast(c, SpeakerLock.notReadyMsg(c))
                rebuild()
            } else {
                Prefs.setBool(c, "speaker_lock", on)
                spkInfo.text = SpeakerLock.statusText(c)
            }
        })
        container.addView(UiKit.button(c, "\uD83C\uDF9A Tolerance: " + (SpeakerLock.threshold(c) * 100).toInt() + " (kam = sakht)") {
            val opts = arrayOf("Sakht (40) \u2013 sirf main", "Normal (50)", "Dheela (60) \u2013 awaaz badli ho to")
            val vals = intArrayOf(40, 50, 60)
            AlertDialog.Builder(c).setTitle("Awaaz kitni sakhti se milayein?")
                .setItems(opts) { _, i ->
                    Prefs.setInt(c, "speaker_strict", vals[i])
                    rebuild()
                }.show()
        })
        container.addView(UiKit.button(c, "\uD83E\uDDEA Awaaz test (kitni milti hai)") {
            if (!SpeakerUi.hasMic(c)) {
                UiKit.toast(c, "Pehle mic permission allow karo")
            } else if (!SpeakerLock.ready(c)) {
                UiKit.toast(c, SpeakerLock.notReadyMsg(c))
            } else {
                SpeakerUi.test(c)
            }
        })
        container.addView(UiKit.button(c, "\uD83D\uDDD1 Meri awaaz hatao") {
            SpeakerLock.clear(c)
            rebuild()
        })
        container.addView(UiKit.text(c, "Ye TV aur doosre logon ki awaaz chhaanne ke liye hai, security nahi. Mic ab bhi sirf button dabane par chalta hai. Lock ON ho to awaaz offline Hindi mic ya Groq se check hoti hai; Google ka online mic is mode mein nahi chalta. Groq ke saath awaaz check karne mein 1-2 second extra lagte hain.", 12f, dim = true))

        // ---------- Call protection (spam / anjaan calls) ----------
        fun callRoleHeld(): Boolean {
            if (android.os.Build.VERSION.SDK_INT < 29) return false
            return try {
                getSystemService(android.app.role.RoleManager::class.java).isRoleHeld(android.app.role.RoleManager.ROLE_CALL_SCREENING)
            } catch (e: Exception) {
                false
            }
        }
        container.addView(UiKit.section(c, "\uD83D\uDCDE Call protection (spam / anjaan calls)"))
        container.addView(
            UiKit.text(
                c,
                "Jarvi caller-ID app: " + (if (callRoleHeld()) "\u2705" else "\u274c (neeche wala button dabao)") +
                    "  |  protection: " + (if (Prefs.bool(c, "call_screen_on", false)) "ON" else "band"),
                12f, dim = true
            )
        )
        container.addView(UiKit.button(c, "\uD83D\uDCDE Jarvi ko caller-ID / spam app banao (ek baar)") {
            if (android.os.Build.VERSION.SDK_INT < 29) {
                UiKit.toast(c, "Ye Android 10 ya naye phone par chalta hai")
            } else {
                try {
                    val rm = getSystemService(android.app.role.RoleManager::class.java)
                    if (rm.isRoleHeld(android.app.role.RoleManager.ROLE_CALL_SCREENING)) {
                        UiKit.toast(c, "Jarvi pehle se caller-ID app hai \u2705")
                    } else if (rm.isRoleAvailable(android.app.role.RoleManager.ROLE_CALL_SCREENING)) {
                        startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_CALL_SCREENING), 4711)
                    } else {
                        UiKit.toast(c, "Is phone par ye option nahi mila")
                    }
                } catch (e: Exception) {
                    UiKit.toast(c, "Phone Settings > Apps > Default apps > Caller ID & spam mein Jarvi chuno")
                }
            }
        })
        container.addView(UiKit.switchRow(c, "Call protection ON", Prefs.bool(c, "call_screen_on", false)) { on ->
            Prefs.setBool(c, "call_screen_on", on)
            if (on && !callRoleHeld()) UiKit.toast(c, "Pehle upar wala button dabake Jarvi ko caller-ID app banao")
        })
        container.addView(UiKit.text(c, "In se shuru hone wale number block (comma se). 140 = telemarketer/promotional calls. Chhote (3 ank se kam) prefix ignore hote hain.", 12f, dim = true))
        val callPre = UiKit.input(c, "140, 1800", Prefs.str(c, "call_block_prefixes", "140"))
        callPre.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {
                Prefs.setStr(c, "call_block_prefixes", s?.toString() ?: "")
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        container.addView(callPre)
        container.addView(UiKit.text(c, "Ye khaas number block (comma se, +91 ke saath ya bina):", 12f, dim = true))
        val callNums = UiKit.input(c, "9876543210, +911234567890", Prefs.str(c, "call_block_numbers", ""))
        callNums.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {
                Prefs.setStr(c, "call_block_numbers", s?.toString() ?: "")
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        container.addView(callNums)
        container.addView(UiKit.switchRow(c, "Raat 10 baje se subah 7 tak anjaan calls chup karo", Prefs.bool(c, "call_silence_night", false)) {
            Prefs.setBool(c, "call_silence_night", it)
        })
        container.addView(UiKit.switchRow(c, "Block / chup hone par notification dikhao", Prefs.bool(c, "call_notify", true)) {
            Prefs.setBool(c, "call_notify", it)
        })
        container.addView(UiKit.text(c, "Contacts mein jo number hai woh hamesha aayega (Contacts permission ON honi chahiye, warna raat wala niyam nahi chalta). Chhupa hua number raat ko chup hoga. Block hui call phone ke call log mein dikhegi.", 12f, dim = true))

        // ---------- Assistant behaviour ----------
        container.addView(UiKit.section(c, "💬 Assistant"))
        container.addView(UiKit.switchRow(c, "Floating Jarvi character", sp.getBoolean("floating", true)) { on ->
            sp.edit().putBoolean("floating", on).apply()
            if (on) {
                if (Settings.canDrawOverlays(c)) {
                    ContextCompat.startForegroundService(c, Intent(c, FloatingService::class.java))
                } else {
                    UiKit.toast(c, "Pehle 'Display over other apps' allow karo")
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
            } else stopService(Intent(c, FloatingService::class.java))
        })
        container.addView(UiKit.switchRow(c, "Khud se bolna (idle talk)", sp.getBoolean("idle_talk", true)) { sp.edit().putBoolean("idle_talk", it).apply() })
        container.addView(UiKit.switchRow(c, "Chup rehne par poochna (check-in)", sp.getBoolean("checkin", true)) { sp.edit().putBoolean("checkin", it).apply() })
        container.addView(UiKit.switchRow(c, "SMS/call/WhatsApp bhejne se pehle poochna", sp.getBoolean("confirm_send", true)) { sp.edit().putBoolean("confirm_send", it).apply() })
        container.addView(UiKit.switchRow(c, "Phone control agent (Maya jaisa)", sp.getBoolean("tools_mode", true)) { sp.edit().putBoolean("tools_mode", it).apply() })
        container.addView(UiKit.switchRow(c, "Seekha hua kaam yaad rakho (dobara bina API ke)", sp.getBoolean("learn_tasks", true)) { sp.edit().putBoolean("learn_tasks", it).apply() })
        container.addView(UiKit.switchRow(c, "Jawab yaad rakho (wahi sawaal dobara bina API ke)", sp.getBoolean("answer_cache", true)) { sp.edit().putBoolean("answer_cache", it).apply() })
        container.addView(UiKit.switchRow(c, "Phone chalu hone par khud shuru", sp.getBoolean("auto_start", false)) { sp.edit().putBoolean("auto_start", it).apply() })
        container.addView(UiKit.text(c, "WhatsApp country code (10 ank wale number ke aage)", 13f, dim = true))
        val cc = UiKit.input(c, "91", sp.getString("country_code", "91") ?: "91")
        cc.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {
                sp.edit().putString("country_code", (s?.toString() ?: "").filter { it.isDigit() }.take(4)).apply()
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        container.addView(cc)
        container.addView(UiKit.button(c, "🔐 Permissions") { startActivity(Intent(c, PermissionsActivity::class.java)) })

        // ---------- Dikhawat ----------
        container.addView(UiKit.section(c, "\uD83C\uDFA8 Dikhawat"))
        container.addView(UiKit.button(c, "\uD83C\uDFA8 Design badlo: theme, bijli animation, wallpaper, DP") {
            startActivity(Intent(c, DesignActivity::class.java))
        })
        container.addView(UiKit.text(c, "25 theme, 17 animation (bijli, aurora, galaxy...), gallery wallpaper aur DP frame. Battery Saver ON ho to animation apne aap ruk jati hai.", 12f, dim = true))

        // ---------- Memory & privacy ----------
        container.addView(UiKit.section(c, "🧠 Memory aur Privacy"))
        container.addView(UiKit.switchRow(c, "Long-term memory chalu", Prefs.memoryEnabled(c)) { Prefs.setBool(c, "memory_enabled", it) })
        container.addView(UiKit.button(c, "📝 Memory dekho / badlo / hatao") { startActivity(Intent(c, MemoryActivity::class.java)) })
        container.addView(UiKit.button(c, "🕘 Chat history") { startActivity(Intent(c, HistoryActivity::class.java)) })
        container.addView(UiKit.switchRow(c, "Screen ka text AI ko bhejna allow (band = screen padhna band)", Prefs.screenToAi(c)) { Prefs.setBool(c, "screen_to_ai", it) })
        container.addView(UiKit.button(c, "🗑 Abhi ki chat saaf karo") {
            ChatStore.clear(c); Brain.resetWorking(c); UiKit.toast(c, "Chat saaf ho gayi")
        })
        container.addView(UiKit.button(c, "⚠️ Saara local data mitao") {
            AlertDialog.Builder(c).setTitle("Sab mitana hai?")
                .setMessage("Chat, history, memory aur saari API keys hat jayengi. Downloaded models rahenge (Models screen se hatao).")
                .setPositiveButton("Haan, mita do") { _, _ ->
                    ChatStore.clear(c); ChatStore.clearArchive(c); Brain.clearMemory(c); Characters.wipeAll(c)
                    ApiKeyStore.wipeAll(c)
                    UiKit.toast(c, "Sab mita diya")
                    rebuild()
                }.setNegativeButton("Nahi", null).show()
        })

        // ---------- Battery ----------
        container.addView(UiKit.section(c, "🔋 Battery aur performance"))
        container.addView(UiKit.switchRow(c, "Phone garam / battery kam ho to local model se bacho", Prefs.batterySaver(c)) { Prefs.setBool(c, "battery_saver", it) })
        val idle = Prefs.idleUnloadMin(c)
        container.addView(UiKit.button(c, "⏱ Local model kitni der baad hatayein: " + (if (idle <= 0) "kabhi nahi" else "$idle min")) {
            val opts = arrayOf("1 min", "3 min", "10 min", "Kabhi nahi")
            val vals = intArrayOf(1, 3, 10, 0)
            AlertDialog.Builder(c).setTitle("Idle unload").setItems(opts) { _, i ->
                Prefs.setInt(c, "local_idle_min", vals[i]); rebuild()
            }.show()
        })
        container.addView(UiKit.switchRow(c, "Local model par GPU (experimental, kuch phones par crash kar sakta hai)", Prefs.localGpu(c)) {
            Prefs.setBool(c, "local_gpu", it); LocalLlm.unload("setting badli")
        })

        // ---------- Storage ----------
        container.addView(UiKit.section(c, "💾 Storage usage"))
        val snap = DeviceInfo.snapshot(c)
        container.addView(UiKit.text(c,
            "Local models: " + ModelDownloader.totalInstalledMb(c) + " MB\n" +
                "Chat + history: " + ChatStore.sizeBytes(c) / 1024 + " KB\n" +
                "Memory: " + MemoryStore.sizeBytes(c) / 1024 + " KB\n" +
                "Phone mein khali jagah: " + snap.freeStorageMb + " MB", 13f, dim = true))

        container.addView(UiKit.button(c, "⏹ Jarvis band karo") {
            stopService(Intent(c, FloatingService::class.java)); finishAffinity()
        })
    }

    private fun testVoice() {
        val t = tts
        if (t == null || !ttsReady) { UiKit.toast(this, "Awaaz abhi taiyaar nahi, thodi der baad try karo"); return }
        val en = VoiceHelper.speakLang(this, "") == "en"
        val sample = if (en) "Hello, I am Jarvi. How does my voice sound?" else "Hello, main Jarvi hun. Meri awaaz kaisi lag rahi hai?"
        VoiceHelper.apply(this, t, sample)
        t.speak(sample, TextToSpeech.QUEUE_FLUSH, null, "test")
    }

    private fun refreshVoiceInfo() {
        val t = tts
        val v = voiceInfo
        if (t == null || !ttsReady || v == null) return
        val lang = VoiceHelper.speakLang(this, "")
        val name = if (lang == "en") "English" else "Hindi"
        val st = VoiceHelper.voiceStats(t, lang)
        val how = "Zyada awaaz ke liye phone Settings → Text-to-speech → Google engine mein $name voice data download karo."
        val odiaNote = if (Prefs.sp(this).getString("lang", "hi-IN") == "or-IN")
            "Odia chuni hai: mic Odia sunega (internet chahiye, offline mic sirf Hindi/English). " +
                "Jawab Odia akshar mein ho to Odia awaaz (agar phone mein ho) mein bolega, warna theek se nahi bol payega. "
        else ""
        v.text = odiaNote + (if (st.first + st.second > 0)
            "$name awaaz: " + st.first + " offline (internet ke bina) + " + st.second + " online (internet chahiye). " + how
        else "$name awaaz nahi mili. $how")
    }

    override fun onDestroy() {
        try { tts?.stop(); tts?.shutdown() } catch (e: Exception) { }
        super.onDestroy()
    }
}
