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
        // jin chabiyon ki shuruaat se company pata na chale
        val choices = listOf("Chhod do", "Mistral", "OpenAI", "DeepSeek", "SambaNova", "Cohere")
        var pick = 0
        fun label() = "Pehchaan na hone wali chabi: " + choices[pick]
        var chooser: android.widget.TextView? = null
        chooser = UiKit.button(c, label()) {
            pick = (pick + 1) % choices.size
            chooser?.text = label()
        }
        container.addView(input)
        container.addView(chooser)
        container.addView(UiKit.button(c, "💾 Pehchano aur save karo") {
            val keys = KeyBunchLogic.split(input.text.toString())
            val groups = keys.groupBy { KeyBunchLogic.company(it) ?: choices[pick] }
            val out = StringBuilder()
            val left = mutableListOf<String>()
            for ((company, list) in groups) {
                val total = if (company == choices[0]) 0 else KeyBunch.add(c, company, list)
                if (total > 0) {
                    out.append("✅ ").append(company).append(": ").append(total).append(" chabi\n")
                } else {
                    left.addAll(list)
                    out.append("❓ save nahi hui: ").append(list.joinToString { KeyBunchLogic.mask(it) }).append('\n')
                }
            }
            input.setText(left.joinToString("\n"))
            status.text = if (keys.isEmpty()) "Koi chabi nahi mili." else out.toString()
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
            }
        })
        container.addView(status)
    }
}
