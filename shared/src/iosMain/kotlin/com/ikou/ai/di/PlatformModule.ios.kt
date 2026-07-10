package com.ikou.ai.di

import com.ikou.ai.core.storage.SecureStorage
import com.ikou.ai.core.storage.IOSSecureStorage
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.dsl.module
import org.koin.core.module.Module

actual val platformModule: Module = module {
    single<SecureStorage> { IOSSecureStorage() }
    single<HttpClientEngine> { Darwin.create() }
}
