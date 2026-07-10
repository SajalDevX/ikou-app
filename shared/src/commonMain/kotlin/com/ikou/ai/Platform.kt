package com.ikou.ai

import kotlinx.coroutines.CoroutineDispatcher

expect class Platform() {
    val name: String
    val isAndroid: Boolean
    val isIOS: Boolean
    val mainDispatcher: CoroutineDispatcher
}

expect fun getPlatform(): Platform
