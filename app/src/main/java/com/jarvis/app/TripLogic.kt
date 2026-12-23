package com.jarvis.app

import java.net.URLEncoder

enum class TripMode { BIKE, CAR, TRAIN, BUS, WALK, FLIGHT }

data class Trip(val from: String?, val to: String?, val mode: TripMode?)

/** reply = user ko jawab; url = kya kholna hai (null = sirf poochhna hai) */
data class TripStep(val reply: String, val url: String?)

/**
 * "mujhe Chennai se Hyderabad train se jaana hai" jaisi safar ki baat samajhna (pure code, Android ke bina).
 * Jo cheez pata na ho (kahan? kaise?) wo andaaza nahi lagata, poochhta hai.
 */
object TripLogic {
    private fun words(s: String): Set<String> = s.split(" ").toSet()

    private val VERB = words("jaana jana jaane jane jaunga jaungi jaaunga jaaungi jaun jaau jaaun travel safar जाना जाने जानी जाऊंगा जाऊँगा जाऊंगी जाऊं जाऊँ सफर सफ़र")
    private val ROUTE = words("rasta raasta route directions direction navigation navigate रास्ता रूट नेविगेशन")
    private val NOT_TRIP = words(
        "settings setting app youtube whatsapp facebook instagram menu page screen chat folder gallery " +
            "kab kitna kitne price kiraya ticket matlab kyun kyu mat nahi bhool cancel कब कितना कितने क्यों मत नहीं भूल किराया टिकट"
    )
    // ye shabd hon to baat safar ki nahi, kisi aur kaam ki hai (reminder, message, gaana...)
    private val TASK_WORDS = words("yaad याद dilana dilao dila दिलाना दिलाओ remind reminder रिमाइंड alarm अलार्म timer टाइमर todo टूडू note नोट rakhna रखना jodo जोड़ो message msg messages मैसेज मेसेज sms bhejo भेजो bhej भेज likho लिखो email mail call कॉल meeting song songs gaana gaane gana सॉन्ग गाना गाने play प्ले chalao चलाओ suna sunao सुनाओ tha thi था थी gaya गया gayi padta padti pasand पसंद lagta")
    private val NOT_PLACE = words("so sone kha khana toilet bathroom susu nahane aa mar chale band सो सोने खा खाना नहाने टॉयलेट")
    private val SE = words("se से")
    private val FILLER = words(
        "mujhe main mein me hum hun hu hai hain ab abhi please plz jarvis jarvi ek yaar na to ki han haan hi ho wala wale wali vala vale " +
            "liye mere meri mera pura poora theek thik ok okay karo kar do de dena dijiye bana banao batao bata dikhao dikha chahiye aur isliye " +
            "location map road kal aaj subah shaam raat tha the thi raha rahe rahi kaise tak par pe ko ka ke a the from " +
            "मुझे मैं में मे हम हूं हूँ हु है हैं अब अभी जार्विस जार्वी एक यार ना तो कि हां हाँ ही हो वाला वाले वाली " +
            "लिए मेरे मेरी मेरा पूरा ठीक ओके करो कर दो दे देना दीजिए बना बनाओ बताओ बता दिखाओ दिखा चाहिए और इसलिए " +
            "लोकेशन मैप रोड कल आज सुबह शाम रात था थे थी रहा रहे रही कैसे तक पर पे को का के"
    )
    private val HERE = setOf("yahan", "yaha", "yahaan", "यहां", "यहाँ", "is jagah", "इस जगह", "current", "current jagah")
    private val SOMEWHERE = setOf(
        "us jagah", "उस जगह", "wahan", "waha", "वहां", "वहाँ", "udhar", "उधर", "kahin", "कहीं", "jagah", "जगह",
        "kisi jagah", "kisi dusri jagah", "dusri jagah", "किसी जगह", "किसी दूसरी जगह", "दूसरी जगह"
    )

    private fun tokens(text: String): List<String> = PhoneScanLogic.tokens(text.substringBefore("\n\n[").trim())

    private fun modeAt(tk: List<String>, i: Int, strictBus: Boolean): TripMode? = when (tk[i]) {
        "train", "rail", "railway", "ट्रेन", "रेल" -> TripMode.TRAIN
        "bus", "बस" -> if (!strictBus || tk.getOrNull(i + 1) in SE) TripMode.BUS else null
        "bike", "motorcycle", "scooter", "scooty", "बाइक", "स्कूटर", "स्कूटी" -> TripMode.BIKE
        "car", "gaadi", "gadi", "taxi", "cab", "कार", "गाड़ी", "गाड़ी", "टैक्सी", "कैब" -> TripMode.CAR
        "paidal", "walk", "walking", "पैदल" -> TripMode.WALK
        "flight", "plane", "aeroplane", "फ्लाइट", "प्लेन", "जहाज", "जहाज़" -> TripMode.FLIGHT
        else -> null
    }

    /** jagah ke shabd saaf karo; null = jagah pata nahi */
    private fun place(part: List<String>): String? {
        val joinedRaw = part.joinToString(" ")
        if (joinedRaw in SOMEWHERE || joinedRaw in HERE) return null
        val clean = part.filter { it !in FILLER }
        val joined = clean.joinToString(" ")
        if (joined.isBlank() || joined in SOMEWHERE || joined in HERE) return null
        if (clean.any { it == "jagah" || it == "जगह" }) return null
        return if (joined == "ghar" || joined == "घर") "home" else joined
    }

    /** "kisi dusri jagah" = nayi jagah, pichhli mat uthao */
    fun saysAnotherPlace(text: String): Boolean =
        tokens(text).any { it == "dusri" || it == "doosri" || it == "kisi" || it == "दूसरी" || it == "किसी" }

    /** null = ye safar ki baat nahi (ya itni uljhi hai ki andaaza nahi lagana) */
    fun parse(text: String): Trip? {
        val tk = tokens(text)
        if (tk.size < 2 || tk.size > 24 || tk.any { it in NOT_TRIP || it in TASK_WORDS }) return null
        val verb = tk.indexOfFirst { it in VERB }
        val roadMap = tk.zipWithNext().any { (a, b) -> (a == "road" && b == "map") || (a == "रोड" && b == "मैप") }
        val route = tk.indexOfFirst { it in ROUTE }
        if (verb < 0 && route < 0 && !roadMap) return null

        var mode: TripMode? = null
        val drop = HashSet<Int>()
        for (i in tk.indices) {
            val m = modeAt(tk, i, true) ?: continue
            mode = m
            drop.add(i)
            val next = tk.getOrNull(i + 1)
            if (next != null && (next in SE || next == "mein" || next == "me" || next == "में")) drop.add(i + 1)
        }

        val end = when {
            verb >= 0 -> verb
            route >= 0 -> route
            else -> tk.indexOfFirst { it == "road" || it == "रोड" }
        }
        var seg = tk.indices.filter { it < end && it !in drop }.map { tk[it] }
        val to = tk.indexOf("to")
        if (verb < 0 && route >= 0 && to > route) seg = tk.drop(to + 1)

        // "5 baje" samay hai, jagah nahi
        seg = seg.filter { w -> w != "baje" && w != "बजे" && !w.all { it.isDigit() } }
        var from: String? = null
        var dest: String?
        val se = seg.indexOfFirst { it in SE }
        if (se >= 0) {
            from = place(seg.take(se))
            dest = place(seg.drop(se + 1).filter { it !in SE })
        } else {
            dest = place(seg)
        }
        if (dest == null && verb >= 0) {
            // "mujhe jaana hai Hyderabad": jagah verb ke baad
            val after = tk.indices.filter { it > verb && it !in drop }.map { tk[it] }.filter { it !in FILLER && it !in SE && it !in VERB && it !in ROUTE }
            if (after.size in 1..2) dest = place(after)
        }
        val all = listOfNotNull(from, dest).flatMap { it.split(" ") }
        if (all.any { it in NOT_PLACE || it in ROUTE }) return null
        if ((from?.split(" ")?.size ?: 0) > 4 || (dest?.split(" ")?.size ?: 0) > 4) return null
        if (mode == null && from == null && dest == null) return null
        return Trip(from, dest, mode)
    }

    /** "kaise jaoge?" ka chhota jawab: "train se", "bike", "बस से" */
    fun modeReply(text: String): TripMode? {
        val tk = tokens(text)
        if (tk.isEmpty() || tk.size > 5) return null
        var mode: TripMode? = null
        for (i in tk.indices) {
            val m = modeAt(tk, i, false)
            if (m != null) mode = m else if (tk[i] !in FILLER && tk[i] !in SE && tk[i] !in VERB) return null
        }
        return mode
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun maps(from: String?, to: String, travel: String): String =
        "https://www.google.com/maps/dir/?api=1" + (if (from != null) "&origin=" + enc(from) else "") +
            "&destination=" + enc(to) + "&travelmode=" + travel

    private fun search(q: String): String = "https://www.google.com/search?q=" + enc(q)

    fun step(trip: Trip): TripStep {
        val to = trip.to
            ?: return TripStep("Kahan jaana hai? Aise bolo: 'Chennai se Hyderabad train se jaana hai' 🙂", null)
        val from = trip.from
        val path = (if (from != null) from + " se " else "") + to
        val mode = trip.mode
            ?: return TripStep(path + " kaise jaoge: bike, car, train, bus, flight ya paidal?", null)
        return when (mode) {
            TripMode.BIKE -> TripStep("🏍️ " + path + " ka bike wala raasta Maps mein khol diya.",
                if (from == null) "google.navigation:q=" + enc(to) + "&mode=l" else maps(from, to, "two-wheeler"))
            TripMode.CAR -> TripStep("🚗 " + path + " ka car wala raasta Maps mein khol diya.",
                if (from == null) "google.navigation:q=" + enc(to) + "&mode=d" else maps(from, to, "driving"))
            TripMode.WALK -> TripStep("🚶 " + path + " ka paidal raasta Maps mein khol diya.",
                if (from == null) "google.navigation:q=" + enc(to) + "&mode=w" else maps(from, to, "walking"))
            TripMode.TRAIN -> if (from != null)
                TripStep("🚆 " + path + " ki trains Google par search kar di. Time aur ticket wahan dekh lo (ticket main book nahi karti).",
                    search(from + " to " + to + " trains"))
            else TripStep("🚆 " + to + " ka train/bus wala raasta Maps mein khol diya.", maps(null, to, "transit"))
            TripMode.BUS -> if (from != null)
                TripStep("🚌 " + path + " ki buses Google par search kar di.", search(from + " to " + to + " bus"))
            else TripStep("🚌 " + to + " ka bus/train wala raasta Maps mein khol diya.", maps(null, to, "transit"))
            TripMode.FLIGHT -> TripStep("✈️ " + path + " ki flights Google par search kar di.",
                search(if (from != null) "flights from " + from + " to " + to else "flights to " + to))
        }
    }
}

/** adhoori baat yaad rakhna: "Hyderabad jaana hai" -> "kaise?" -> "train se" */
class TripSession {
    private var last: Trip? = null
    private var at = 0L

    fun next(text: String, now: Long): TripStep? {
        val prev = last?.takeIf { now - at < 5 * 60_000L }
        val answer = if (prev != null && prev.mode == null && now - at < 2 * 60_000L) TripLogic.modeReply(text) else null
        var trip = if (answer != null) prev!!.copy(mode = answer) else TripLogic.parse(text) ?: return null
        // "bike se jaana hai, road map bana do": jagah pichhli baat se
        if (answer == null && trip.to == null && trip.from == null && prev?.to != null && !TripLogic.saysAnotherPlace(text)) trip = trip.copy(from = prev.from, to = prev.to)
        last = trip
        at = now
        return TripLogic.step(trip)
    }
}
