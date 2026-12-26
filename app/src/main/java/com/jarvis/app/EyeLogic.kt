package com.jarvis.app

/** "aankh kholo" jaise hukm pehchano (pure code). "camera kholo" camera app ka hukm hai, use nahi chheenna */
object EyeLogic {
    const val QUESTION = "Is photo mein jo bhi likha hai wo padh kar batao, phir batao kya dikh raha hai. " +
        "Jo saaf na dikhe use andaaze se mat likho, bolo ki saaf nahi dikha."

    private val PATTERN = Regex(
        "^(?:(?:jarvi|जार्वी|apni|अपनी|अब|ab|zara|जरा) )*(?:" +
            "(?:aankh|ankh|aankhen|aankhein|आंख|आँख|आंखें|आँखें) (?:kholo|khol do|खोलो|खोल दो)" +
            "|(?:camera|कैमरा|कैमरे) (?:se|से) (?:dekho|padho|dekh kar batao|padh kar batao|देखो|पढ़ो|देखकर बताओ|देख कर बताओ|पढ़कर बताओ|पढ़ कर बताओ)" +
            ")(?: (?:na|ना|yaar|यार|theek hai|ठीक है))*$"
    )

    private fun same(s: String): String = s.replace("\u095D", "\u0922\u093C")

    fun wants(text: String): Boolean {
        val t = text.lowercase().replace(Regex("[,.!?।]+"), " ").replace(Regex("\\s+"), " ").trim()
        return Regex(same(PATTERN.pattern)).matches(same(t))
    }
}
