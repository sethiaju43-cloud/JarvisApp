package com.jarvis.app

/** YouTube ke lambe vivaran mein se sirf video ka naam (pure code) */
object VideoTitle {
    private val TAIL = Regex(
        "\\s+[-–—]\\s+(?:\\d+\\s+(?:hours?|minutes?|seconds?|घंटे|घंटा|मिनट|सेकंड)|play Short).*",
        RegexOption.IGNORE_CASE
    )

    fun clean(desc: String): String = TAIL.replace(desc, "").substringBefore(" - ").trim().take(100)
}
