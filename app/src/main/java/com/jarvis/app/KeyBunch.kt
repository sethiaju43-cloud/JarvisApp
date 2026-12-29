package com.jarvis.app

import android.content.Context

/** Ek company ki kai chabiyan, phone ke taale (Keystore) mein. Limit ya galat par agli lagti hai. */
object KeyBunch {
    private val SLOT = mapOf(
        "Google Gemini" to "gemini", "Groq" to "groq", "OpenRouter" to "openrouter",
        "Cerebras" to "cerebras", "Mistral" to "mistral"
    )
    private val CUSTOM = listOf("custom", "custom2", "custom3", "custom4")

    fun list(ctx: Context, id: String): List<String> =
        ApiKeyStore.getSecret(ctx, "bunch_$id").split('\n').filter { it.isNotBlank() }

    private fun slot(ctx: Context, company: String): String? = SLOT[company]
        ?: CUSTOM.firstOrNull { ProviderRegistry.platformName(ctx, it) == company }
        ?: CUSTOM.firstOrNull { ProviderRegistry.key(ctx, it).isBlank() && ProviderRegistry.baseUrl(ctx, it).isBlank() }

    /** Har company mein kitni chabi hain */
    fun summary(ctx: Context): String {
        val lines = (SLOT.map { it.value to it.key } + CUSTOM.map { it to ProviderRegistry.platformName(ctx, it) })
            .mapNotNull { (id, company) ->
                val count = (list(ctx, id) + ProviderRegistry.key(ctx, id)).filter { it.isNotBlank() }.distinct().size
                if (count == 0) null else "• " + company.ifBlank { "Custom" } + ": " + count + " chabi"
            }
        return if (lines.isEmpty()) "Abhi koi chabi save nahi hai." else "📋 Aapke paas:\n" + lines.joinToString("\n")
    }

    /** Kitni chabi ab is company mein hain; 0 = jagah nahi mili */
    fun add(ctx: Context, company: String, keys: List<String>): Int {
        val id = slot(ctx, company) ?: return 0
        val current = ProviderRegistry.key(ctx, id)
        val all = (list(ctx, id) + listOf(current) + keys).filter { it.isNotBlank() }.distinct()
        ApiKeyStore.setSecret(ctx, "bunch_$id", all.joinToString("\n"))
        if (current.isBlank()) ProviderRegistry.setKey(ctx, id, all.first())
        if (id in CUSTOM) {
            val platform = PlatformDetect.all.firstOrNull { it.name == company } ?: return 0
            Prefs.setStr(ctx, "prov_${id}_base", platform.base)
            Prefs.setStr(ctx, "prov_${id}_plat", company)
        }
        ProviderRegistry.setEnabled(ctx, id, true)
        return all.size
    }

    /** Agli chabi lagao. false = aur koi nahi */
    @Synchronized
    fun rotate(ctx: Context, id: String): Boolean {
        val next = KeyBunchLogic.next(list(ctx, id), ProviderRegistry.key(ctx, id)) ?: return false
        // setKey custom ka link mita deta hai, isliye seedha taale mein
        if (id == "gemini") ApiKeyStore.setKey(ctx, next) else ApiKeyStore.setSecret(ctx, "prov_$id", next)
        return true
    }

    fun clear(ctx: Context) {
        (SLOT.values + CUSTOM).forEach { ApiKeyStore.setSecret(ctx, "bunch_$it", "") }
    }
}
