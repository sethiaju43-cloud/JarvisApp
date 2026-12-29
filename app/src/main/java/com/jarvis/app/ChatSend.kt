package com.jarvis.app

import android.content.Context

/** Chat mein likh kar bhejna: pehle poochho, phir contact ke number se bhejo (galat chat mein na jaye). */
object ChatSend {
    private var waiting: Pair<String, String>? = null
    private var askedAt = 0L
    private var heardName: Pair<String, String>? = null

    fun handle(ctx: Context, raw: String): String? {
        val pending = waiting
        if (pending != null) {
            waiting = null
            if (System.currentTimeMillis() - askedAt < 120000L) {
                if (WhatsAppLogic.isYes(raw)) {
                    heardName?.let { Heard.learn(ctx, it.first, it.second) }
                    heardName = null
                    return PhoneActions.whatsapp(ctx, pending.first + "::" + pending.second)
                }
                if (WhatsAppLogic.isNo(raw) || WhatsAppLogic.isCancel(raw)) return "Theek hai, nahi bheja 🙂"
            }
        }
        ChatSendLogic.direct(raw)?.let { d ->
            val spoken = ContactSearch.english(d.head)
            // Poora naam na mile (STT "Sethi" ko "City" sunta hai) to pehle naam se; bhejne se pehle poora naam dikhta hai
            val found = PhoneActions.contact(ctx, spoken) ?: PhoneActions.contact(ctx, spoken.substringBefore(' '))
                ?: return "\"$spoken\" naam ka ek pakka contact nahi mila 😕 Poora naam bolo (Contacts permission bhi dekho)."
            waiting = found.second to d.message
            heardName = d.head to found.first
            askedAt = System.currentTimeMillis()
            return "${found.first} ko ye bhejun?\n\n\"${d.message}\"\n\nhaan / na"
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
        heardName = null
        askedAt = System.currentTimeMillis()
        return "$name ko ye bhejun?\n\n\"${parts.message}\"\n\nhaan / na"
    }
}
