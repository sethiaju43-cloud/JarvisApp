package com.jarvis.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolPolicyTest {

    private fun call(name: String, json: String = "{}", argsError: Boolean = false) =
        ToolCall("c1", name, JSONObject(json), argsError)

    private fun allow(name: String, json: String = "{}"): ToolCall {
        val d = ToolPolicy.check(call(name, json))
        assertTrue("Allow nahi mila: $name $json", d is ToolDecision.Allow)
        return (d as ToolDecision.Allow).call
    }

    private fun rejectCode(name: String, json: String = "{}", offered: Set<String>? = null, argsError: Boolean = false): String {
        val d = ToolPolicy.check(call(name, json, argsError), offered)
        assertTrue("Reject nahi mila: $name $json", d is ToolDecision.Reject)
        return (d as ToolDecision.Reject).code
    }

    @Test
    fun safeToolsAreAllowed() {
        allow("go_home")
        allow("get_battery_status")
        allow("open_app", "{\"name\":\"YouTube\"}")
        assertEquals(true, allow("set_torch", "{\"on\":\"off\"}").args.getBoolean("on").not())
    }

    @Test
    fun unknownAndBlockedAreRejected() {
        assertEquals("unknown_tool", rejectCode("hack_the_planet"))
        for (n in ToolPolicy.BLOCKED_NAMES) assertEquals("blocked", rejectCode(n))
    }

    @Test
    fun notOfferedToolIsRejected() {
        assertEquals("not_offered", rejectCode("take_photo", "{}", setOf("go_home")))
        val d = ToolPolicy.check(call("go_home"), setOf("go_home"))
        assertTrue(d is ToolDecision.Allow)
    }

    @Test
    fun badJsonArgsRejected() {
        assertEquals("bad_args", rejectCode("open_app", "{}", argsError = true))
    }

    @Test
    fun missingAndEmptyArgs() {
        assertEquals("missing_arg", rejectCode("open_app"))
        assertEquals("bad_arg", rejectCode("open_app", "{\"name\":\"   \"}"))
        assertEquals("missing_arg", rejectCode("open_app", "{\"name\":null}"))
    }

    @Test
    fun enumIsCaseInsensitiveAndChecked() {
        assertEquals("down", allow("scroll_screen", "{\"direction\":\"DOWN\"}").args.getString("direction"))
        assertEquals("bad_arg", rejectCode("scroll_screen", "{\"direction\":\"left\"}"))
    }

    @Test
    fun integerRangesAndCoercion() {
        assertEquals(60, allow("set_volume", "{\"percent\":60.0}").args.getInt("percent"))
        assertEquals(45, allow("set_volume", "{\"percent\":\"45\"}").args.getInt("percent"))
        assertEquals("bad_arg", rejectCode("set_volume", "{\"percent\":150}"))
        assertEquals("bad_arg", rejectCode("set_volume", "{\"percent\":-1}"))
        assertEquals("bad_arg", rejectCode("set_volume", "{\"percent\":50.5}"))
        assertEquals("bad_arg", rejectCode("set_timer", "{\"seconds\":0}"))
        assertEquals("bad_arg", rejectCode("set_timer", "{\"seconds\":\"abc\"}"))
    }

    @Test
    fun stringLengthLimit() {
        val long = "a".repeat(200)
        assertEquals("bad_arg", rejectCode("open_app", "{\"name\":\"$long\"}"))
    }

    @Test
    fun alarmTimeIsValidatedAndPadded() {
        assertEquals("07:05", allow("set_alarm", "{\"time\":\"7:05\"}").args.getString("time"))
        assertEquals("23:59", allow("set_alarm", "{\"time\":\"23:59\"}").args.getString("time"))
        assertEquals("bad_arg", rejectCode("set_alarm", "{\"time\":\"25:00\"}"))
        assertEquals("bad_arg", rejectCode("set_alarm", "{\"time\":\"7:5\"}"))
        assertEquals("bad_arg", rejectCode("set_alarm", "{\"time\":\"subah 7 baje\"}"))
    }

    @Test
    fun eventDateTimeIsNormalized() {
        val c = allow("add_calendar_event", "{\"title\":\"Meeting\",\"datetime\":\"2026-12-01T10:30\"}")
        assertEquals("2026-12-01 10:30", c.args.getString("datetime"))
        assertEquals("bad_arg", rejectCode("add_calendar_event", "{\"title\":\"M\",\"datetime\":\"kal\"}"))
    }

    @Test
    fun urlMustBeHttp() {
        allow("open_url", "{\"url\":\"https://example.com/a?b=1\"}")
        assertEquals("bad_arg", rejectCode("open_url", "{\"url\":\"javascript:alert(1)\"}"))
        assertEquals("bad_arg", rejectCode("open_url", "{\"url\":\"file:///sdcard/x\"}"))
        assertEquals("bad_arg", rejectCode("open_url", "{\"url\":\"example.com\"}"))
    }

    @Test
    fun phoneNumberGivenAsNumberBecomesText() {
        val d = ToolPolicy.check(call("make_call", "{\"target\":9876543210}"))
        assertTrue(d is ToolDecision.Confirm)
        assertEquals("9876543210", (d as ToolDecision.Confirm).call.args.getString("target"))
    }

    @Test
    fun confirmToolsNeverRunDirectly() {
        val d1 = ToolPolicy.check(call("make_call", "{\"target\":\"Rahul\"}"))
        assertTrue(d1 is ToolDecision.Confirm)
        assertTrue((d1 as ToolDecision.Confirm).question.contains("Rahul"))

        val d2 = ToolPolicy.check(call("send_sms", "{\"to\":\"Rahul\",\"message\":\"kal milte hain\"}"))
        assertTrue(d2 is ToolDecision.Confirm)
        assertTrue((d2 as ToolDecision.Confirm).question.contains("kal milte hain"))

        val d3 = ToolPolicy.check(call("whatsapp_send_message", "{\"to\":\"Rahul\",\"message\":\"hi\"}"))
        assertTrue(d3 is ToolDecision.Confirm)
        // galat arguments ho to confirm tak pahunchta hi nahi
        assertEquals("missing_arg", rejectCode("send_sms", "{\"to\":\"Rahul\"}"))
    }

    @Test
    fun tappingSendNeedsConfirmation() {
        for (label in listOf("Send", "send message", "Bhejo", "भेजें", "सेंड")) {
            val d = ToolPolicy.check(call("tap_text", "{\"text\":\"$label\"}"))
            assertTrue(label, d is ToolDecision.Confirm)
        }
        allow("tap_text", "{\"text\":\"Play\"}")
        allow("tap_text", "{\"text\":\"Cancel\"}")
    }

    @Test
    fun p2ReminderAndMediaArgs() {
        val c = allow("add_reminder", "{\"message\":\"dawai\",\"datetime\":\"2026-12-01T09:00\"}")
        assertEquals("2026-12-01 09:00", c.args.getString("datetime"))
        assertTrue(!c.args.has("repeat_daily"))
        assertTrue(allow("add_reminder", "{\"message\":\"dawai\",\"datetime\":\"2026-12-01 09:00\",\"repeat_daily\":\"true\"}").args.getBoolean("repeat_daily"))
        assertEquals("bad_arg", rejectCode("add_reminder", "{\"message\":\"x\",\"datetime\":\"kal subah\"}"))
        assertEquals("missing_arg", rejectCode("add_reminder", "{\"message\":\"x\"}"))
        assertEquals("pause", allow("media_control", "{\"action\":\"PAUSE\"}").args.getString("action"))
        assertEquals("bad_arg", rejectCode("media_control", "{\"action\":\"explode\"}"))
        assertEquals("bad_arg", rejectCode("set_ringer_mode", "{\"mode\":\"loud\"}"))
        assertEquals("silent", allow("set_ringer_mode", "{\"mode\":\"Silent\"}").args.getString("mode"))
        assertEquals("bad_arg", rejectCode("cancel_reminder", "{\"number\":0}"))
        assertEquals(3, allow("cancel_reminder", "{\"number\":3}").args.getInt("number"))
    }

    @Test
    fun p5EmailDialerShareArgs() {
        allow("compose_email", "{\"subject\":\"Hi\",\"body\":\"Namaste\"}")
        assertEquals("a@b.com", allow("compose_email", "{\"subject\":\"Hi\",\"body\":\"x\",\"to\":\"a@b.com\"}").args.getString("to"))
        assertEquals("bad_arg", rejectCode("compose_email", "{\"subject\":\"Hi\",\"body\":\"x\",\"to\":\"not an email\"}"))
        assertEquals("missing_arg", rejectCode("compose_email", "{\"subject\":\"Hi\"}"))
        assertEquals("+91 98765-43210", allow("open_dialer", "{\"number\":\"+91 98765-43210\"}").args.getString("number"))
        assertEquals("9876543210", allow("open_dialer", "{\"number\":9876543210}").args.getString("number"))
        assertEquals("bad_arg", rejectCode("open_dialer", "{\"number\":\"12\"}"))
        assertEquals("bad_arg", rejectCode("open_dialer", "{\"number\":\"call me\"}"))
        assertEquals("bad_arg", rejectCode("open_dialer", "{\"number\":\"*#06#abc\"}"))
        allow("share_text", "{\"text\":\"dekho ye\"}")
        assertTrue(allow("set_driving_mode", "{\"on\":\"true\"}").args.getBoolean("on"))
        allow("recall_memory", "{\"query\":\"meri pasand\"}")
    }

    @Test
    fun p6BackgroundArgs() {
        val c = allow("start_background_task", "{\"kind\":\"Research\",\"brief\":\"electric cars ka future\"}")
        assertEquals("research", c.args.getString("kind"))
        assertEquals("bad_arg", rejectCode("start_background_task", "{\"kind\":\"hack\",\"brief\":\"x\"}"))
        assertEquals("missing_arg", rejectCode("start_background_task", "{\"kind\":\"plan\"}"))
        assertEquals("bad_arg", rejectCode("start_background_task", "{\"kind\":\"plan\",\"brief\":\"" + "a".repeat(700) + "\"}"))
        assertEquals(3, allow("start_background_task", "{\"kind\":\"research\",\"brief\":\"x ki research\",\"workers\":\"3\"}").args.getInt("workers"))
        assertEquals("bad_arg", rejectCode("start_background_task", "{\"kind\":\"research\",\"brief\":\"x\",\"workers\":6}"))
        assertEquals("bad_arg", rejectCode("start_background_task", "{\"kind\":\"research\",\"brief\":\"x\",\"workers\":0}"))
        assertTrue(!allow("start_background_task", "{\"kind\":\"plan\",\"brief\":\"x\"}").args.has("workers"))
        allow("job_status")
        assertEquals(3, allow("job_status", "{\"id\":3}").args.getInt("id"))
        assertEquals("bad_arg", rejectCode("job_status", "{\"id\":0}"))
        allow("cancel_job")
    }

    @Test
    fun p8RoutineArgs() {
        val c = allow("add_routine", "{\"time\":\"7:05\",\"days\":\"Weekdays\",\"ringer_mode\":\"SILENT\",\"volume_percent\":\"30\"}")
        assertEquals("07:05", c.args.getString("time"))
        assertEquals("weekdays", c.args.getString("days"))
        assertEquals("silent", c.args.getString("ringer_mode"))
        assertEquals(30, c.args.getInt("volume_percent"))
        assertEquals("bad_arg", rejectCode("add_routine", "{\"time\":\"25:00\",\"ringer_mode\":\"silent\"}"))
        assertEquals("bad_arg", rejectCode("add_routine", "{\"time\":\"22:30\",\"ringer_mode\":\"loud\"}"))
        assertEquals("bad_arg", rejectCode("add_routine", "{\"time\":\"22:30\",\"volume_percent\":150}"))
        assertEquals("bad_arg", rejectCode("add_routine", "{\"time\":\"22:30\",\"days\":\"sometimes\",\"ringer_mode\":\"silent\"}"))
        assertEquals("missing_arg", rejectCode("add_routine", "{\"ringer_mode\":\"silent\"}"))
        assertEquals("bad_arg", rejectCode("remove_routine", "{\"number\":0}"))
        assertEquals(2, allow("remove_routine", "{\"number\":2}").args.getInt("number"))
        allow("list_routines")
        // call/SMS wale routine ke liye koi raasta nahi: extra field chupchap hata diya jata hai
        val sneaky = allow("add_routine", "{\"time\":\"22:30\",\"ringer_mode\":\"silent\",\"call\":\"Rahul\",\"action\":\"ACTION: CALL Rahul\"}")
        assertTrue(!sneaky.args.has("call"))
        assertTrue(!sneaky.args.has("action"))
    }

    @Test
    fun p9EventArgs() {
        val c = allow("set_event_trigger", "{\"event\":\"Charging\",\"on\":true,\"speak\":\"true\",\"low_battery_percent\":\"15\"}")
        assertEquals("charging", c.args.getString("event"))
        assertTrue(c.args.getBoolean("speak"))
        assertEquals(15, c.args.getInt("low_battery_percent"))
        assertEquals("bad_arg", rejectCode("set_event_trigger", "{\"event\":\"wifi\",\"on\":true}"))
        assertEquals("bad_arg", rejectCode("set_event_trigger", "{\"event\":\"battery\",\"on\":true,\"low_battery_percent\":4}"))
        assertEquals("bad_arg", rejectCode("set_event_trigger", "{\"event\":\"battery\",\"on\":true,\"low_battery_percent\":60}"))
        assertEquals("missing_arg", rejectCode("set_event_trigger", "{\"event\":\"all\"}"))
        allow("list_event_triggers")
    }

    @Test
    fun p10ScreenArgs() {
        allow("read_screen_elements")
        assertEquals(5, allow("tap_element", "{\"id\":\"5\"}").args.getInt("id"))
        assertEquals("bad_arg", rejectCode("tap_element", "{\"id\":0}"))
        assertEquals("bad_arg", rejectCode("tap_element", "{\"id\":100}"))
        assertEquals("missing_arg", rejectCode("tap_element"))
        assertEquals("bad_arg", rejectCode("wait", "{\"seconds\":31}"))
        assertEquals(10, allow("wait", "{\"seconds\":10}").args.getInt("seconds"))
        assertEquals("bad_arg", rejectCode("wait_for_screen_text", "{\"text\":\"Done\",\"timeout_seconds\":61}"))
        assertTrue(!allow("wait_for_screen_text", "{\"text\":\"Done\"}").args.has("timeout_seconds"))
        assertEquals("down", allow("scroll_to", "{\"text\":\"Settings\",\"direction\":\"Down\"}").args.getString("direction"))
        assertEquals("bad_arg", rejectCode("scroll_to", "{\"text\":\"x\",\"max_scrolls\":16}"))
        assertEquals("left", allow("swipe_screen", "{\"direction\":\"LEFT\"}").args.getString("direction"))
        assertEquals("bad_arg", rejectCode("swipe_screen", "{\"direction\":\"diagonal\"}"))
        assertEquals(540, allow("tap_coordinates", "{\"x\":540,\"y\":\"1200\"}").args.getInt("x"))
        assertEquals("bad_arg", rejectCode("tap_coordinates", "{\"x\":-1,\"y\":10}"))
        assertEquals("bad_arg", rejectCode("tap_coordinates", "{\"x\":10,\"y\":5001}"))
        allow("get_lock_state")
    }

    @Test
    fun p11TaskArgs() {
        allow("list_tasks")
        assertEquals(2, allow("forget_task", "{\"number\":2}").args.getInt("number"))
        assertEquals("bad_arg", rejectCode("forget_task", "{\"number\":0}"))
        assertEquals("bad_arg", rejectCode("forget_task", "{\"number\":31}"))
        assertEquals("missing_arg", rejectCode("forget_task"))
    }

    @Test
    fun p12Args() {
        assertTrue(allow("start_background_task", "{\"kind\":\"research\",\"brief\":\"x ki research\",\"fresh\":\"true\"}").args.getBoolean("fresh"))
        assertTrue(!allow("start_background_task", "{\"kind\":\"research\",\"brief\":\"x ki research\"}").args.has("fresh"))
        allow("export_skills")
        allow("cache_status")
        allow("clear_cache")
    }

    @Test
    fun p13WatchArgs() {
        val c = allow("watch_for", "{\"needle\":\"Rahul\",\"app\":\"WhatsApp\",\"once\":\"false\",\"hours\":\"48\",\"speak\":true}")
        assertEquals("Rahul", c.args.getString("needle"))
        assertTrue(!c.args.getBoolean("once"))
        assertEquals(48, c.args.getInt("hours"))
        assertTrue(c.args.getBoolean("speak"))
        assertTrue(!allow("watch_for", "{\"needle\":\"delivery\"}").args.has("hours"))
        assertEquals("missing_arg", rejectCode("watch_for", "{}"))
        assertEquals("bad_arg", rejectCode("watch_for", "{\"needle\":\"" + "a".repeat(61) + "\"}"))
        assertEquals("bad_arg", rejectCode("watch_for", "{\"needle\":\"rahul\",\"hours\":0}"))
        assertEquals("bad_arg", rejectCode("watch_for", "{\"needle\":\"rahul\",\"hours\":169}"))
        allow("list_watches")
        allow("cancel_watch")
        assertEquals(2, allow("cancel_watch", "{\"number\":2}").args.getInt("number"))
        assertTrue(allow("cancel_watch", "{\"all\":true}").args.getBoolean("all"))
        assertEquals("bad_arg", rejectCode("cancel_watch", "{\"number\":0}"))
        assertEquals("bad_arg", rejectCode("cancel_watch", "{\"number\":11}"))
    }

    @Test
    fun p14DiagnosisArgs() {
        allow("run_diagnosis")
        // extra field chupchap hat jata hai
        assertTrue(!allow("run_diagnosis", "{\"show_keys\":true}").args.has("show_keys"))
    }

    @Test
    fun p16FavoriteArgs() {
        val c = allow("add_favorite", "{\"alias\":\"Mummy\",\"number\":\"98765 43210\"}")
        assertEquals("Mummy", c.args.getString("alias"))
        assertEquals("98765 43210", c.args.getString("number"))
        assertEquals("bad_arg", rejectCode("add_favorite", "{\"alias\":\"Mummy\",\"number\":\"abc\"}"))
        assertEquals("missing_arg", rejectCode("add_favorite", "{\"number\":\"9876543210\"}"))
        assertEquals("bad_arg", rejectCode("add_favorite", "{\"alias\":\"" + "a".repeat(31) + "\",\"number\":\"9876543210\"}"))
        allow("list_favorites")
        assertEquals(3, allow("remove_favorite", "{\"number\":3}").args.getInt("number"))
        assertEquals("bad_arg", rejectCode("remove_favorite", "{\"number\":0}"))
        assertEquals("bad_arg", rejectCode("remove_favorite", "{\"number\":31}"))
    }

    @Test
    fun extraArgsAreDropped() {
        val c = allow("go_home", "{\"sneaky\":\"value\"}")
        assertTrue(!c.args.has("sneaky"))
    }

    @Test
    fun resultTruncation() {
        assertEquals("short", ToolPolicy.truncateResult("short"))
        val t = ToolPolicy.truncateResult("x".repeat(2000))
        assertEquals(ToolPolicy.MAX_RESULT_CHARS + 3, t.length)
    }
}
