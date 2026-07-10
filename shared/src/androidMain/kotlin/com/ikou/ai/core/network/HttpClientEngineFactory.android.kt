package com.ikou.ai.core.network

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.android.Android

class AndroidHttpClientEngineFactory : PlatformHttpClientEngineFactory {
    override fun create(): HttpClientEngine = Android.create()
}
