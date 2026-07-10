package com.ikou.ai.core.storage

import com.russhwolf.settings.Settings as MultiplatformSettings
import com.russhwolf.settings.set

interface Settings {
    var onboardingCompleted: Boolean
    var locale: String?
    var themeMode: Int // 0=system, 1=light, 2=dark
}

class SettingsImpl(
    private val settings: MultiplatformSettings
) : Settings {
    override var onboardingCompleted: Boolean
        get() = settings.getBoolean("onboarding_completed", false)
        set(value) { settings.putBoolean("onboarding_completed", value) }

    override var locale: String?
        get() = settings.getStringOrNull("locale")
        set(value) {
            if (value != null) settings.putString("locale", value)
            else settings.remove("locale")
        }

    override var themeMode: Int
        get() = settings.getInt("theme_mode", 0)
        set(value) { settings.putInt("theme_mode", value) }
}
