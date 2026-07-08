package com.ikou.ai

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform