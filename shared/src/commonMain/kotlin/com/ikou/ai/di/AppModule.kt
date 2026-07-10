package com.ikou.ai.di

import com.ikou.ai.core.coroutines.DispatcherProvider
import com.ikou.ai.core.coroutines.DefaultDispatcherProvider
import com.ikou.ai.core.network.HttpClientFactory
import com.ikou.ai.core.network.DefaultHttpClientFactory
import com.ikou.ai.core.storage.Settings
import com.ikou.ai.core.storage.SettingsImpl
import com.russhwolf.settings.Settings as MultiplatformSettings
import kotlinx.serialization.json.Json
import org.koin.dsl.module
import io.ktor.client.engine.HttpClientEngine

val appModule = module {
    // Core infrastructure
    single<DispatcherProvider> { DefaultDispatcherProvider() }
    single<Json> { Json { ignoreUnknownKeys = true } }

    single<HttpClientFactory> { DefaultHttpClientFactory(get<HttpClientEngine>(), get()) }

    // Use default platform settings via factory function
    single<MultiplatformSettings> { com.russhwolf.settings.Settings() }
    single<Settings> { SettingsImpl(get()) }
}
