package com.jarvis.app

import android.content.Context
import java.util.TimeZone

/**
 * Seedhe commands jo AI ko bheje bina phone par hi ho jate hain (privacy + API ki bachat):
 *  - driving mode: "driving mode chalu karo", "driving mode band karo"
 *  - auto-reply: "auto reply chalu karo", "auto reply mein Rahul ko jodo" (har reply aapki haan ke baad hi jata hai)
 *  - reminders: "5 baje yaad dilana ...", "mere reminders batao", "sab reminder hata do"
 *  - to-do list: "todo mein dudh lana jodo", "mere todo batao", "dudh wala todo ho gaya"
 *  - notifications: "notification padho", "notification saaf karo"
 */
object FeatureCommands {

    fun handle(ctx: Context, text: String): String? {
        val now = System.currentTimeMillis()
        val tz = TimeZone.getDefault()
        val d = DrivingLogic.parse(text)
        if (d != null) return runDriving(ctx, d)
        val b = BriefLogic.parse(text)
        if (b != null) return runBrief(ctx, b)
        val av = AvatarLogic.parse(text)
        if (av != null) return runAvatar(ctx, av)
        val ar = AutoReplyLogic.parse(text)
        if (ar != null) return runAutoReply(ctx, ar)
        val r = ReminderLogic.parse(text, now, tz)
        if (r != null) return runReminder(ctx, r, now, tz)
        val t = TodoLogic.parse(text)
        if (t != null) return runTodo(ctx, t)
        val q = QuietLogic.command(text)
        if (q != null) return runQuiet(ctx, q)
        val n = NotificationLogic.parseCommand(text)
        if (n != null) return runNotification(ctx, n)
        val ls = LocalSkillsLogic.parse(text)
        if (ls != null) return LocalSkills.run(ctx, ls)
        return null
    }

    private fun runQuiet(ctx: Context, on: Boolean): String {
        Prefs.setBool(ctx, "quiet_on", on)
        if (!on) return "Quiet mode band ✅"
        val from = Prefs.str(ctx, "quiet_from", "22:00")
        val to = Prefs.str(ctx, "quiet_to", "07:00")
        return "Quiet mode chalu 🌙 Asar " + from + " se " + to + " tak: dheemi awaaz aur chhote jawab." +
            (if (QuietMode.active(ctx)) "" else " Abhi awaaz normal hi rahegi.")
    }

    private fun runAvatar(ctx: Context, c: AvatarCommand): String {
        return when (c) {
            is AvatarCommand.Set ->
                if (Avatars.apply(ctx, c.id)) {
                    Avatars.restartFloating(ctx)
                    "Ab mera chehra: " + AvatarLogic.labelOf(c.id) + " 🎭"
                } else {
                    "Ye avatar lag nahi paya 😕"
                }
            is AvatarCommand.Reset -> {
                Avatars.reset(ctx)
                Avatars.restartFloating(ctx)
                "Purana Jarvi wala chehra wapas aa gaya ✅"
            }
            is AvatarCommand.ShowList ->
                "Avatar: " + AvatarLogic.all.joinToString(", ") { it.label } +
                    ". Bolo: 'avatar ninja lagao', ya Settings → 🎭 3D Avatar."
        }
    }

    private fun runBrief(ctx: Context, c: BriefCommand): String {
        return when (c) {
            is BriefCommand.On -> {
                DailyBrief.enable(ctx, c.hour, c.minute)
                var s = "Daily brief chalu 🌅 roz " + BriefLogic.formatTime(c.hour, c.minute) +
                    ": aaj ke reminder aur baaki kaam ka chhota saar. Band karne ko bolo: 'daily brief band karo'."
                if (!Reminders.notificationsAllowed(ctx)) {
                    s += "\n⚠️ Notifications band hain, Settings → Permissions mein 'Notifications' Allow karo."
                }
                s
            }
            is BriefCommand.Off -> {
                val was = DailyBrief.isOn(ctx)
                DailyBrief.disable(ctx)
                if (was) "Daily brief band ✅" else "Daily brief pehle se band tha 🙂"
            }
            is BriefCommand.Status ->
                if (DailyBrief.isOn(ctx)) "Daily brief chalu hai (roz " + BriefLogic.formatTime(DailyBrief.hour(ctx), DailyBrief.minute(ctx)) + ")"
                else "Daily brief band hai."
            is BriefCommand.ShowNow -> DailyBrief.composeNow(ctx)
        }
    }

    private fun runAutoReply(ctx: Context, c: AutoReplyCommand): String {
        return when (c) {
            is AutoReplyCommand.On -> {
                if (!JarviNotificationListener.isEnabled(ctx)) {
                    "Auto-reply ke liye pehle Settings → Permissions → 'Notification access' Allow karo."
                } else {
                    AutoReply.turnOn(ctx, c.hours)
                    val who = AutoReply.contacts(ctx)
                    var s = "Auto-reply chalu 💬 (" + c.hours + " ghante). Har jawab bhejne se pehle main aapse poochhungi " +
                        "(notification mein Bhejo / Mat bhejo). Group chat mein kabhi nahi bhejti.\nJawab: " + AutoReply.message(ctx)
                    if (!AutoReply.everyone(ctx) && who.isEmpty()) {
                        s += "\n⚠️ Abhi kisi ko chuna nahi hai. Bolo: 'auto reply mein Rahul ko jodo'."
                    }
                    s
                }
            }
            is AutoReplyCommand.Off -> {
                val was = AutoReply.isOn(ctx)
                AutoReply.turnOff(ctx)
                if (was) "Auto-reply band ✅" else "Auto-reply pehle se band tha 🙂"
            }
            is AutoReplyCommand.SetMessage ->
                if (NotificationLogic.looksSecret("", c.text)) {
                    "Is message mein OTP/password jaisi cheez lag rahi hai, ise auto-reply mein nahi rakhungi 🔒"
                } else {
                    AutoReply.setMessage(ctx, c.text)
                    "Auto-reply ka jawab set ho gaya ✅: " + c.text
                }
            is AutoReplyCommand.AddContact ->
                if (c.name == "*") {
                    AutoReply.setEveryone(ctx, true)
                    "Ab sabhi 1-to-1 chat ke liye auto-reply ka draft banegi (group chat mein nahi). Har baar aapse poochhungi ✅"
                } else if (AutoReply.addContact(ctx, c.name)) {
                    "Auto-reply mein jod diya ✅: " + c.name
                } else {
                    c.name + " pehle se list mein hai (ya list bhar gayi hai) 🙂"
                }
            is AutoReplyCommand.RemoveContact ->
                if (c.name == "*") {
                    AutoReply.setEveryone(ctx, false)
                    "Ab sirf aapke chune hue logon ko hi auto-reply ka draft banegi ✅"
                } else if (AutoReply.removeContact(ctx, c.name)) {
                    "Auto-reply se hata diya 🗑: " + c.name
                } else {
                    "Is naam ka koi contact list mein nahi mila 🙂"
                }
            is AutoReplyCommand.ListContacts -> {
                val who = AutoReply.contacts(ctx)
                if (AutoReply.everyone(ctx)) "Auto-reply sabhi 1-to-1 chat ke liye hai (har baar poochhke)."
                else if (who.isEmpty()) "Auto-reply mein abhi koi nahi hai. Bolo: 'auto reply mein Rahul ko jodo'."
                else "Auto-reply in logon ke liye hai: " + who.joinToString(", ")
            }
            is AutoReplyCommand.Status ->
                if (AutoReply.isOn(ctx)) "Auto-reply chalu hai 💬 (lagbhag " + AutoReply.remainingMinutes(ctx) + " minute baaki)"
                else "Auto-reply band hai."
            is AutoReplyCommand.ShowLog -> {
                val lines = AutoReply.logLines(ctx)
                if (lines.isEmpty()) "Auto-reply ne abhi tak kuch nahi bheja 🙂"
                else "Auto-reply ne ye bheje hain:\n" + lines.take(10).joinToString("\n")
            }
        }
    }

    private fun runDriving(ctx: Context, c: DrivingCommand): String {
        return when (c) {
            DrivingCommand.ON -> {
                DrivingMode.turnOn(ctx)
                var s = "Driving mode chalu 🚗 (" + DrivingMode.DEFAULT_HOURS + " ghante ke liye). Ab main chhote jawab dungi " +
                    "aur naye message bolkar sunaungi. Band karne ko bolo: 'driving mode band karo'. Dhyan se chalana 🙏"
                if (!JarviNotificationListener.isEnabled(ctx)) {
                    s += "\n(Message sunane ke liye Settings → Permissions → 'Notification access' Allow karo.)"
                }
                s
            }
            DrivingCommand.OFF -> {
                val was = DrivingMode.isOn(ctx)
                DrivingMode.turnOff(ctx)
                if (was) "Driving mode band ✅" else "Driving mode pehle se band tha 🙂"
            }
            DrivingCommand.STATUS ->
                if (DrivingMode.isOn(ctx)) "Driving mode chalu hai 🚗 (lagbhag " + DrivingMode.remainingMinutes(ctx) + " minute baaki)"
                else "Driving mode band hai."
        }
    }

    private fun runTodo(ctx: Context, c: TodoCommand): String {
        return when (c) {
            is TodoCommand.Add -> {
                val item = Todos.add(ctx, c.text)
                if (item == null) {
                    "To-do list bhar gayi (" + Todos.MAX_ITEMS + "). Kuch hata do 🗑"
                } else {
                    val pending = Todos.list(ctx).count { !it.done }
                    "Todo mein jod diya ✅: " + c.text + " (ab " + pending + " kaam baaki)"
                }
            }
            is TodoCommand.MissingText -> "Kya jodun? Jaise: 'todo mein dudh lana jodo' 📝"
            is TodoCommand.ShowAll -> {
                val items = Todos.list(ctx)
                val pending = items.filter { !it.done }
                val doneCount = items.size - pending.size
                if (items.isEmpty()) {
                    "Todo list khali hai 🙂 Bolo: 'todo mein dudh lana jodo'"
                } else if (pending.isEmpty()) {
                    "Sab kaam ho chuke hain 🎉 ($doneCount ho gaye). 'sab todo hata do' bolke list saaf kar sakte ho."
                } else {
                    val sb = StringBuilder("Aapke ").append(pending.size).append(" kaam baaki hain:")
                    for ((i, item) in pending.withIndex()) sb.append("\n").append(i + 1).append(") ").append(item.text)
                    if (doneCount > 0) sb.append("\n✅ ").append(doneCount).append(" ho chuke")
                    sb.toString()
                }
            }
            is TodoCommand.Done -> {
                val pending = Todos.list(ctx).filter { !it.done }
                if (c.about.isEmpty()) {
                    "Kaun sa kaam hua? 'mere todo batao' bolkar dekh lo."
                } else {
                    val m = SelfCommands.bestMatch(c.about, pending.map { it.text }, 0.5)
                    when {
                        m.index < 0 -> "Is naam ka koi baaki kaam nahi mila 🙂"
                        m.ambiguous -> "Isse milte-julte kai kaam hain. Thoda saaf bolo."
                        else -> {
                            val item = pending[m.index]
                            Todos.markDone(ctx, item.id)
                            "Shabash 🎉 ho gaya: " + item.text
                        }
                    }
                }
            }
            is TodoCommand.Remove -> {
                val items = Todos.list(ctx)
                if (c.about.isEmpty()) {
                    "Kaun sa kaam hataun? 'mere todo batao' bolkar dekh lo, ya 'sab todo hata do' bolo."
                } else {
                    val m = SelfCommands.bestMatch(c.about, items.map { it.text }, 0.5)
                    when {
                        m.index < 0 -> "Is naam ka koi kaam nahi mila 🙂"
                        m.ambiguous -> "Isse milte-julte kai kaam hain. Thoda saaf bolo ya 'sab todo hata do' bolo."
                        else -> {
                            val item = items[m.index]
                            Todos.remove(ctx, item.id)
                            "Todo se hata diya 🗑: " + item.text
                        }
                    }
                }
            }
            is TodoCommand.ClearAll -> {
                val n = Todos.removeAll(ctx)
                if (n == 0) "Todo list pehle se khali thi 🙂" else "Saari todo list saaf kar di ($n kaam) 🗑"
            }
        }
    }

    private fun runReminder(ctx: Context, r: ReminderCommand, now: Long, tz: TimeZone): String {
        return when (r) {
            is ReminderCommand.Add -> {
                val item = Reminders.add(ctx, r.whenMs, r.message, r.repeatDaily)
                if (item == null) {
                    "Reminders ki limit (" + Reminders.MAX_ITEMS + ") poori ho gayi. Kuch hata do 🗑"
                } else {
                    var s = "Theek hai ⏰ " + ReminderLogic.describe(r.whenMs, now, tz) +
                        (if (r.repeatDaily) " (roz)" else "") + " yaad dilaungi: " + r.message
                    if (!Reminders.notificationsAllowed(ctx)) {
                        s += "\n⚠️ Notification band hai, isliye reminder dikhega nahi. Settings → Permissions mein 'Notifications' Allow karo."
                    }
                    s
                }
            }
            is ReminderCommand.MissingTime ->
                "Kab yaad dilaun? Jaise: '5 baje " + (if (r.message.isEmpty()) "dawai leni hai" else r.message) +
                    " yaad dilana' ya '10 minute baad ...' ⏰"
            is ReminderCommand.ShowAll -> {
                val items = Reminders.list(ctx)
                if (items.isEmpty()) {
                    "Abhi koi reminder nahi hai. Bolo: '5 baje yaad dilana ...' ⏰"
                } else {
                    val sb = StringBuilder("Aapke ").append(items.size).append(" reminder hain:")
                    for ((i, item) in items.withIndex()) {
                        sb.append("\n").append(i + 1).append(") ")
                            .append(ReminderLogic.describe(item.whenMs, now, tz))
                            .append(if (item.repeatDaily) " (roz)" else "")
                            .append(": ").append(item.message)
                    }
                    sb.toString()
                }
            }
            is ReminderCommand.CancelAll -> {
                val n = Reminders.removeAll(ctx)
                if (n == 0) "Koi reminder tha hi nahi 🙂" else "Saare $n reminder hata diye 🗑"
            }
            is ReminderCommand.Cancel -> {
                val items = Reminders.list(ctx)
                if (r.about.isEmpty()) {
                    "Kaun sa reminder hataun? 'mere reminders batao' bolkar dekh lo, ya 'sab reminder hata do' bolo."
                } else {
                    val m = SelfCommands.bestMatch(r.about, items.map { it.message }, 0.5)
                    when {
                        m.index < 0 -> "Is naam ka koi reminder nahi mila 🙂"
                        m.ambiguous -> "Isse milte-julte kai reminder hain. Thoda saaf bolo ya 'sab reminder hata do' bolo."
                        else -> {
                            val item = items[m.index]
                            Reminders.remove(ctx, item.id)
                            "Reminder hata diya 🗑: " + item.message
                        }
                    }
                }
            }
        }
    }

    private fun runNotification(ctx: Context, c: NotificationLogic.Command): String {
        if (!JarviNotificationListener.isEnabled(ctx)) {
            return "Notification padhne ke liye Settings → Permissions → 'Notification access' Allow karo. " +
                "Ye sirf phone par chalta hai, cloud AI ko kuch nahi jata 🔒 " +
                "(Android 13+ par pehle Settings → Apps → Jarvis → ⋮ → 'Allow restricted settings' dabana pad sakta hai.)"
        }
        return when (c) {
            NotificationLogic.Command.READ -> NotificationLogic.speak(NotificationStore.recent(System.currentTimeMillis()))
            NotificationLogic.Command.READ_MESSAGES -> {
                val m = NotificationLogic.messagesOnly(NotificationStore.recent(System.currentTimeMillis()))
                if (m.isEmpty()) "Notification mein abhi koi naya message nahi hai 🙂" else NotificationLogic.speak(m)
            }
            NotificationLogic.Command.CLEAR -> {
                val svc = JarviNotificationListener.instance
                if (svc == null) {
                    "Notification service abhi jud nahi paayi. Thodi der baad dobara bolo, ya Permissions mein ek baar OFF phir ON karo."
                } else {
                    svc.dismissAll()
                    "Saare notification saaf kar diye ✅"
                }
            }
        }
    }
}
