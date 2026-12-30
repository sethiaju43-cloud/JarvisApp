package com.jarvis.app

/** Ek vakya mein kitne alag kaam ke shabd hain. Sirf poora shabd ginta hai: "display" mein "play" nahi. */
object TaskWords {

    private val groups = listOf(
        "khol kholo kholna kholiye kholdo kholde kholkar kholke khola open",
        "search dhundo dhundho dhoondo dhoondho",
        "type likh likho likhna likhdo likhkar likhke",
        "click dabao dabaao dabana dabado tap select play",
        "scroll",
        "call",
        "location",
        "alarm alarms timer",
        "photo photos selfie",
        "bhej bhejo bhejna bhejdo bhejde bhejiye bhejkar bhejke send",
        "fullscreen bada",
        "back home recent recents"
    ).map { it.split(" ").toSet() }

    fun countKinds(text: String): Int {
        val words = text.lowercase()
            .replace("full screen", "fullscreen")
            .split(Regex("[\\s,.!?।]+"))
            .toSet()
        return groups.count { g -> g.any { it in words } }
    }
}
