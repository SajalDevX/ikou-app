package com.ikou.ai

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import org.koin.compose.KoinContext
import com.ikou.ai.di.appModule
import com.ikou.ai.di.platformModule
import com.ikou.ai.di.repositoryModule
import com.ikou.ai.di.useCaseModule
import com.ikou.ai.di.viewModelModule

@Composable
fun App() {
    KoinContext {
        MaterialTheme {
            // NavHost will be added in Phase 2
        }
    }
}
