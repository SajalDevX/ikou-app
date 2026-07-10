package com.ikou.ai

import kotlinx.coroutines.Dispatchers
import platform.UIKit.UIDevice

actual class Platform actual constructor() {
    actual val name: String = "iOS ${UIDevice.currentDevice.systemVersion}"
    actual val isAndroid: Boolean = false
    actual val isIOS: Boolean = true
    actual val mainDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Main
}

actual fun getPlatform(): Platform = Platform()