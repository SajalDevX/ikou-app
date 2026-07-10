package com.ikou.ai.di

import com.ikou.ai.core.storage.SecureStorage
import com.ikou.ai.core.storage.AndroidSecureStorage
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.android.Android
import org.koin.dsl.module
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module

actual val platformModule: Module = module {
    single<SecureStorage> { AndroidSecureStorage(androidContext()) }
    single<HttpClientEngine> { Android.create() }
}
