package com.jarvis.app

/** Launcher icon ke options ka hisaab. Android ka koi code nahi, isliye JVM unit test mein chalta hai. */
object IconLogic {
    /** App ke pehle icon ki id (manifest mein jo alias shuru se ON hai) */
    const val DEFAULT_ID = "purple"

    /** Abhi kaun sa icon laga hai: jo ON mila wo, koi na mile ya kai mile to default */
    fun currentId(enabledIds: List<String>): String {
        if (enabledIds.size == 1) return enabledIds[0]
        return DEFAULT_ID
    }
}
