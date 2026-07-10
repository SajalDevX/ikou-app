package com.ikou.ai

import androidx.compose.ui.window.ComposeUIViewController
import com.ikou.ai.di.initKoin

fun MainViewController() = ComposeUIViewController {
    initKoin()
    App()
}
