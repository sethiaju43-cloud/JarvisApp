package com.jarvis.app

import android.text.InputType
import android.view.WindowManager

/** Ek hi dibbe mein saari chabiyan */
class KeyBunchActivity : ScreenActivity() {

    override fun screenTitle() = "Chabi ka gucchha"

    override fun build() {
        val c = this
        // chabi wali screen ka screenshot na bane
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val input = UiKit.input(c, "Saari chabiyan yahan paste karo, har ek nayi line mein")
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        input.setSingleLine(false)
        input.minLines = 5
        input.maxLines = 12
        val status = UiKit.text(c, "", 13f)
        val have = UiKit.text(c, KeyBunch.summary(c), 14f)
        container.addView(have)
        container.addView(input)
        var busy = false
        container.addView(UiKit.button(c, "💾 Pehchano aur save karo") {
            val keys = KeyBunchLogic.split(input.text.toString())
            if (keys.isEmpty()) {
                status.text = "Koi chabi nahi mili."
            } else if (!busy) {
                busy = true
                status.text = "Pehchan rahi hun... " + keys.size + " chabi"
                Thread {
                    // Pakki shuruaat se turant; baaki company ki official site par jaanch kar
                    val found = keys.map { key ->
                        key to (KeyBunchLogic.company(key) ?: PlatformDetect.detect(key)?.platform?.name)
                    }
                    runOnUiThread {
                        val out = StringBuilder()
                        val left = mutableListOf<String>()
                        for ((company, pairs) in found.groupBy { it.second }) {
                            val list = pairs.map { it.first }
                            val total = if (company == null) 0 else KeyBunch.add(c, company, list)
                            if (total > 0) {
                                out.append("✅ ").append(company).append(": ").append(total).append(" chabi\n")
                            } else {
                                left.addAll(list)
                                out.append("❌ save nahi hui: ").append(list.joinToString { KeyBunchLogic.mask(it) }).append('\n')
                            }
                        }
                        if (left.isNotEmpty()) out.append("Internet aur chabi check karo, phir dobara dabao.")
                        input.setText(left.joinToString("\n"))
                        status.text = out.toString()
                        have.text = KeyBunch.summary(c)
                        busy = false
                    }
                }.start()
            }
        })
        var sure = false
        container.addView(UiKit.button(c, "🗑 Extra chabiyan hatao") {
            if (!sure) {
                sure = true
                status.text = "Pakka? Dobara dabao. Jo chabi abhi lagi hai wo rahegi."
            } else {
                sure = false
                KeyBunch.clear(c)
                status.text = "✅ Extra chabiyan hat gayi."
                have.text = KeyBunch.summary(c)
            }
        })
        container.addView(status)
    }
}
