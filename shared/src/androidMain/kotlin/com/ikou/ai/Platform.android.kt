package com.ikou.ai

import android.os.Build
import kotlinx.coroutines.Dispatchers

actual class Platform actual constructor() {
    actual val name: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    actual val isAndroid: Boolean = true
    actual val isIOS: Boolean = false
    actual val mainDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Main
}

actual fun getPlatform(): Platform = Platform()