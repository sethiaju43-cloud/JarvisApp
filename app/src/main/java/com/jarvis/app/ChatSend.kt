package com.jarvis.app

import android.content.Context

/** Chat mein likh kar bhejna: pehle poochho, phir contact ke number se bhejo (galat chat mein na jaye). */
object ChatSend {
    private var waiting: Pair<String, String>? = null
    private var askedAt = 0L

    fun handle(ctx: Context, raw: String): String? {
        val pending = waiting
        if (pending != null) {
            waiting = null
            if (System.currentTimeMillis() - askedAt < 120000L) {
                if (WhatsAppLogic.isYes(raw)) return PhoneActions.whatsapp(ctx, pending.first + "::" + pending.second)
                if (WhatsAppLogic.isNo(raw) || WhatsAppLogic.isCancel(raw)) return "Theek hai, nahi bheja 🙂"
            }
        }
        val parts = ChatSendLogic.parse(raw) ?: return null
        var opened = ""
        if (parts.head.isNotBlank()) {
            ContactSearch.lastChat = ""
            opened = ContactSearch.handle(ctx, parts.head) ?: return null
        }
        val name = ContactSearch.lastChat
        if (name.isBlank() || System.currentTimeMillis() - ContactSearch.lastChatAt > 600000L) {
            return if (opened.isBlank()) null else opened + "\nChat khulne ke baad \"… likh kar send karo\" bolo."
        }
        waiting = name to parts.message
        askedAt = System.currentTimeMillis()
        return "$name ko ye bhejun?\n\n\"${parts.message}\"\n\nhaan / na"
    }
}
