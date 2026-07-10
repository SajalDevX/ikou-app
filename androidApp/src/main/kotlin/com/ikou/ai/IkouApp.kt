package com.ikou.ai

import android.app.Application
import com.ikou.ai.di.appModule
import com.ikou.ai.di.platformModule
import com.ikou.ai.di.repositoryModule
import com.ikou.ai.di.useCaseModule
import com.ikou.ai.di.viewModelModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class IkouApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@IkouApp)
            modules(
                appModule,
                platformModule,
                repositoryModule,
                useCaseModule,
                viewModelModule
            )
        }
    }
}
