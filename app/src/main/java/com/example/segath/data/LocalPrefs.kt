package com.example.segath.data

import android.content.Context
import androidx.core.content.edit

/** Preferencias que viven solo en este teléfono (el tema debe aplicarse antes del login). */
class LocalPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("segath_prefs", Context.MODE_PRIVATE)

    var darkMode: Boolean
        get() = prefs.getBoolean(KEY_DARK, true)
        set(value) = prefs.edit { putBoolean(KEY_DARK, value) }

    var onboardingSeen: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING, false)
        set(value) = prefs.edit { putBoolean(KEY_ONBOARDING, value) }

    private companion object {
        const val KEY_DARK = "dark_mode"
        const val KEY_ONBOARDING = "onboarding_seen"
    }
}
