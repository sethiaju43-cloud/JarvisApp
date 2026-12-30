package com.jarvis.app

/**
 * Hindi (Devanagari) shabd ko English akshar mein likhne ke chhote niyam. Android ka code nahi, JVM test hota hai.
 * Angrezi ke shabd jo Hindi mein likhe aate hain ("न्यू सोंग्स") seedhe asli spelling mein badalte hain ("new songs").
 */
object LatinLogic {

    private val LOAN: Map<String, String> = HashMap<String, String>().apply {
        fun add(en: String, vararg hi: String) {
            for (h in hi) put(h, en)
        }
        // gaane / video
        add("song", "सॉन्ग", "सोंग", "सॉंग", "सांग", "सोन्ग")
        add("songs", "सॉन्ग्स", "सोंग्स", "सॉंग्स", "सांग्स", "सोन्ग्स")
        add("new", "न्यू", "नयू", "न्यु")
        add("video", "वीडियो", "विडियो", "वीडिओ", "वीडीयो")
        add("videos", "वीडियोज", "विडियोज", "वीडियोस")
        add("music", "म्यूजिक", "म्यूसिक")
        add("movie", "मूवी")
        add("movies", "मूवीज", "मूवीस")
        add("reel", "रील")
        add("reels", "रील्स")
        add("playlist", "प्लेलिस्ट")
        add("live", "लाइव")
        add("trending", "ट्रेंडिंग")
        add("hit", "हिट")
        add("top", "टॉप")
        add("best", "बेस्ट")
        add("full", "फुल")
        add("hd", "एचडी")
        add("remix", "रीमिक्स")
        add("lyrics", "लिरिक्स")
        add("cover", "कवर")
        add("official", "ऑफिशियल", "ओफिशियल")
        // app aur cheezein
        add("youtube", "यूट्यूब", "युटुब", "यूटूब", "यूट्यूब")
        add("whatsapp", "व्हाट्सएप", "व्हाट्सऐप", "वाट्सएप", "वाट्सऐप", "व्हाट्सअप", "वॉट्सएप", "वॉट्सऐप")
        add("google", "गूगल")
        add("facebook", "फेसबुक")
        add("instagram", "इंस्टाग्राम")
        add("telegram", "टेलीग्राम", "टेलिग्राम")
        add("spotify", "स्पॉटिफाई", "स्पोटिफाई")
        add("chrome", "क्रोम")
        add("gmail", "जीमेल")
        add("camera", "कैमरा")
        add("gallery", "गैलरी")
        add("settings", "सेटिंग्स", "सेटिंग", "सेटिंगस")
        add("message", "मैसेज", "मेसेज")
        add("messages", "मैसेजेस", "मैसेजेज")
        add("chat", "चैट")
        add("status", "स्टेटस")
        add("call", "कॉल", "कोल")
        add("phone", "फोन")
        add("mobile", "मोबाइल")
        add("number", "नंबर")
        add("contact", "कॉन्टैक्ट", "कांटैक्ट")
        add("photo", "फोटो")
        add("screenshot", "स्क्रीनशॉट")
        add("online", "ऑनलाइन", "ओनलाइन")
        add("download", "डाउनलोड")
        add("install", "इंस्टॉल", "इंस्टाल")
        add("app", "ऐप", "एप", "ऐप्प")
        add("wifi", "वाईफाई", "वाइफाई")
        add("bluetooth", "ब्लूटूथ")
        add("volume", "वॉल्यूम")
        add("brightness", "ब्राइटनेस")
        add("torch", "टॉर्च")
        add("location", "लोकेशन")
        add("map", "मैप")
        add("maps", "मैप्स")
        add("news", "न्यूज")
        add("weather", "वेदर")
        add("time", "टाइम")
        add("search", "सर्च")
        add("open", "ओपन")
        add("play", "प्ले")
        add("pause", "पॉज")
        add("stop", "स्टॉप")
        add("send", "सेंड")
        // ghar ke naam (contact aksar aise hi saved hote hain)
        add("mummy", "मम्मी")
        add("papa", "पापा")
        add("dad", "डैड")
        add("mom", "मॉम")
        add("bhaiya", "भैया")
        add("didi", "दीदी")
        // bhashaayein
        add("odia", "उडिया", "ओडिया")
        add("hindi", "हिंदी", "हिन्दी")
        add("english", "इंग्लिश", "अंग्रेजी")
        add("tamil", "तमिल")
        add("telugu", "तेलुगु", "तेलुगू")
        add("bhojpuri", "भोजपुरी")
        add("punjabi", "पंजाबी")
        add("marathi", "मराठी")
        add("bengali", "बंगाली")
        add("gujarati", "गुजराती")
    }

    /** Nukta (ज़, ड़, फ़ ...) hata do, taaki "न्यूज़" aur "न्यूज" ek ginein */
    fun normalize(w: String): String {
        return w.trim()
            .replace("\u093C", "")
            .replace("\u095B", "\u091C")
            .replace("\u095C", "\u0921")
            .replace("\u095D", "\u0922")
            .replace("\u095E", "\u092B")
    }

    /** Angrezi ka shabd jo Hindi mein likha aaya ho, to uski asli English spelling; warna null */
    fun loan(w: String): String? = LOAN[normalize(w)]

    /** Transliteration ke beech ka ' hata do ("n'yu" -> "nyu") */
    fun stripMarks(t: String): String = t.replace("'", "").replace("\u2019", "").replace("`", "")
}
