package com.ikou.ai.di

import org.koin.core.context.startKoin

private var isInitialized = false

fun initKoin() {
    if (!isInitialized) {
        startKoin {
            modules(
                appModule,
                platformModule,
                repositoryModule,
                useCaseModule,
                viewModelModule
            )
        }
        isInitialized = true
    }
}
