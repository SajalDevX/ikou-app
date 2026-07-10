package com.ikou.ai.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.DEFAULT
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

interface PlatformHttpClientEngineFactory {
    fun create(): HttpClientEngine
}

interface HttpClientFactory {
    fun create(): HttpClient
}

class DefaultHttpClientFactory(
    private val engine: HttpClientEngine,
    private val jsonSerializer: Json
) : HttpClientFactory {
    override fun create(): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(jsonSerializer)
        }
        install(Logging) {
            logger = Logger.DEFAULT
            level = LogLevel.ALL
        }
    }
}
