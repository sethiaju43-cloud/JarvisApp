package com.jarvis.app

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Chat/phone ke kaam ke liye chhote timeout wala client: jo model 20 second mein jawab na de, usse chhodkar agle par jao. */
object NetFast {
    val client: OkHttpClient by lazy {
        Net.api.newBuilder()
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(28, TimeUnit.SECONDS)
            .build()
    }
}
