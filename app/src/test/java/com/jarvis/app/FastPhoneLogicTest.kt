package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FastPhoneLogicTest {

    private fun check(text: String, t: FastTarget, a: FastAction, level: Int = -1) {
        val c = FastPhoneLogic.parse(text)
        assertNotNull(text, c)
        assertEquals(text, t, c!!.target)
        assertEquals(text, a, c.action)
        assertEquals(text, level, c.level)
    }

    @Test
    fun toggles() {
        check("hotspot on karo", FastTarget.HOTSPOT, FastAction.ON)
        check("mera hotspot on karo", FastTarget.HOTSPOT, FastAction.ON)
        check("हॉटस्पॉट ऑन करो", FastTarget.HOTSPOT, FastAction.ON)
        check("हॉटस्पॉट चालू करो", FastTarget.HOTSPOT, FastAction.ON)
        check("hotspot band karo", FastTarget.HOTSPOT, FastAction.OFF)
        check("wifi on karo", FastTarget.WIFI, FastAction.ON)
        check("wi-fi band kar do", FastTarget.WIFI, FastAction.OFF)
        check("वाईफाई बंद करो", FastTarget.WIFI, FastAction.OFF)
        check("वाई-फाई चालू करो", FastTarget.WIFI, FastAction.ON)
        check("wifi hotspot on karo", FastTarget.HOTSPOT, FastAction.ON)
        check("bluetooth chalu karo", FastTarget.BLUETOOTH, FastAction.ON)
        check("ब्लूटूथ बंद करो", FastTarget.BLUETOOTH, FastAction.OFF)
        check("mobile data off karo", FastTarget.MOBILE_DATA, FastAction.OFF)
        check("मोबाइल डेटा चालू करो", FastTarget.MOBILE_DATA, FastAction.ON)
        check("airplane mode on karo", FastTarget.AIRPLANE, FastAction.ON)
        check("flight mode off", FastTarget.AIRPLANE, FastAction.OFF)
        check("do not disturb on karo", FastTarget.DND, FastAction.ON)
        check("dnd off karo", FastTarget.DND, FastAction.OFF)
        check("auto rotate on karo", FastTarget.ROTATION, FastAction.ON)
        check("nfc on karo", FastTarget.NFC, FastAction.ON)
        check("battery saver on karo", FastTarget.BATTERY_SAVER, FastAction.ON)
        check("location on karo", FastTarget.LOCATION, FastAction.ON)
    }

    @Test
    fun status() {
        check("hotspot on hai kya", FastTarget.HOTSPOT, FastAction.STATUS)
        check("wifi chalu hai", FastTarget.WIFI, FastAction.STATUS)
        check("bluetooth status", FastTarget.BLUETOOTH, FastAction.STATUS)
    }

    @Test
    fun brightness() {
        check("brightness 50 karo", FastTarget.BRIGHTNESS, FastAction.SET, 50)
        check("brightness full karo", FastTarget.BRIGHTNESS, FastAction.SET, 100)
        check("brightness kam karo", FastTarget.BRIGHTNESS, FastAction.DOWN)
        check("brightness zyada karo", FastTarget.BRIGHTNESS, FastAction.UP)
        check("ब्राइटनेस 30 करो", FastTarget.BRIGHTNESS, FastAction.SET, 30)
    }

    @Test
    fun othersAreLeftAlone() {
        val no = listOf(
            "wifi settings kholo", "wifi password batao", "hotspot on karo aur wifi off karo", "wifi aur bluetooth band karo",
            "hotspot", "youtube kholo", "rahul ko call karo", "data kya hota hai", "location batao", "होमवर्क में मदद करो",
            "wifi on off karo", "brightness", "mobile hotspot ka password", "", "aaj ka mausam batao"
        )
        for (q in no) assertNull(q, FastPhoneLogic.parse(q))
    }

    @Test
    fun brightnessMath() {
        assertEquals(50, FastPhoneLogic.nextBrightness(20, FastAction.SET, 50))
        assertEquals(65, FastPhoneLogic.nextBrightness(50, FastAction.UP, -1))
        assertEquals(35, FastPhoneLogic.nextBrightness(50, FastAction.DOWN, -1))
        assertEquals(1, FastPhoneLogic.nextBrightness(5, FastAction.DOWN, -1))
        assertEquals(100, FastPhoneLogic.nextBrightness(95, FastAction.UP, -1))
        assertEquals(255, FastPhoneLogic.percentTo255(100))
        assertEquals(2, FastPhoneLogic.percentTo255(0))
        assertEquals(50, FastPhoneLogic.percentFrom255(128))
    }

    @Test
    fun targetKeys() {
        assertEquals(FastTarget.HOTSPOT, FastPhoneLogic.targetByKey("hotspot"))
        assertEquals(FastTarget.WIFI, FastPhoneLogic.targetByKey("wifi"))
        assertEquals(FastTarget.MOBILE_DATA, FastPhoneLogic.targetByKey("mobile_data"))
        assertEquals(FastTarget.BATTERY_SAVER, FastPhoneLogic.targetByKey("battery_saver"))
        assertNull(FastPhoneLogic.targetByKey("brightness"))
        assertNull(FastPhoneLogic.targetByKey("kuch aur"))
    }

    @Test
    fun torchAndVolume() {
        check("लाइट ऑन करो", FastTarget.TORCH, FastAction.ON)
        check("torch on karo", FastTarget.TORCH, FastAction.ON)
        check("मेरे फोन का टॉर्च लाइट ऑफ करो", FastTarget.TORCH, FastAction.OFF)
        check("टॉर्च जला दो", FastTarget.TORCH, FastAction.ON)
        check("साउंड 50% करो फोन की वॉल्यूम", FastTarget.VOLUME, FastAction.SET, 50)
        check("volume full karo", FastTarget.VOLUME, FastAction.SET, 100)
        check("volume mute karo", FastTarget.VOLUME, FastAction.OFF)
        check("volume kam karo", FastTarget.VOLUME, FastAction.DOWN)
        check("volume zyada karo", FastTarget.VOLUME, FastAction.UP)
        for (q in listOf("night light on karo", "volume", "light kitni hai")) assertNull(q, FastPhoneLogic.parse(q))
        check("light mode on karo", FastTarget.DARK_MODE, FastAction.OFF)
    }

    @Test
    fun settingSpecs() {
        for (t in listOf(
            FastTarget.WIFI, FastTarget.BLUETOOTH, FastTarget.MOBILE_DATA, FastTarget.AIRPLANE,
            FastTarget.LOCATION, FastTarget.NFC, FastTarget.HOTSPOT, FastTarget.BATTERY_SAVER, FastTarget.DND
        )) {
            val sp = FastPhoneLogic.specFor(t)
            assertNotNull(t.name, sp)
            assertTrue(t.name, sp!!.labels.isNotEmpty() && sp.intents.isNotEmpty())
            assertTrue(t.name, sp.labels.all { it == it.lowercase() })
        }
        for (t in listOf(FastTarget.ROTATION, FastTarget.BRIGHTNESS, FastTarget.TORCH, FastTarget.VOLUME)) {
            assertNull(t.name, FastPhoneLogic.specFor(t))
        }
    }

    @Test
    fun hotspotSpecIsSafe() {
        val sp = FastPhoneLogic.specFor(FastTarget.HOTSPOT)!!
        assertTrue(sp.labels.none { it.contains("tether") || it.contains("usb") || it.contains("bluetooth") })
        assertEquals("android.settings.TETHER_SETTINGS", sp.intents.first())
        assertTrue(sp.intents.any { it.startsWith("component:com.android.settings/") })
    }

    @Test
    fun spellingVariants() {
        check("वी-फी ऑफ करो", FastTarget.WIFI, FastAction.OFF)
        check("वाइफाइ ऑन करो", FastTarget.WIFI, FastAction.ON)
        check("डाटा ऑफ करो", FastTarget.MOBILE_DATA, FastAction.OFF)
        check("इंटरनेट ऑफ करो", FastTarget.MOBILE_DATA, FastAction.OFF)
        check("ब्राइटनेस हाई करो", FastTarget.BRIGHTNESS, FastAction.SET, 85)
        check("brightness low karo", FastTarget.BRIGHTNESS, FastAction.SET, 20)
        check("brightness kam karo", FastTarget.BRIGHTNESS, FastAction.DOWN)
    }

    @Test
    fun undoAndFollowUp() {
        for (q in listOf("pehle jaisa karo", "पहले जैसा कर दो", "wapas pehle wali karo", "undo")) assertTrue(q, FastPhoneLogic.isUndo(q))
        for (q in listOf("rahul ko wapas call karo", "hotspot on karo", "wapas karo")) assertFalse(q, FastPhoneLogic.isUndo(q))
        assertEquals(4, FastPhoneLogic.numberOnly("4% कर दो"))
        assertEquals(60, FastPhoneLogic.numberOnly("60 karo"))
        for (q in listOf("5 minute ka timer", "brightness 50", "150 karo", "30 40")) assertNull(q, FastPhoneLogic.numberOnly(q))
    }
}
