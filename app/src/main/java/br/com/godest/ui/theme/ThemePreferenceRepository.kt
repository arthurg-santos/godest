package br.com.godest.ui.theme

import android.content.Context

class ThemePreferenceRepository(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun readThemePreference(): ThemePreference {
        val stored = preferences.getString(KEY_THEME_PREFERENCE, null)
        return stored?.let { name ->
            ThemePreference.entries.firstOrNull { it.name == name }
        } ?: ThemePreference.SYSTEM
    }

    fun writeThemePreference(preference: ThemePreference) {
        preferences.edit().putString(KEY_THEME_PREFERENCE, preference.name).apply()
    }

    fun readDynamicColorEnabled(): Boolean =
        preferences.getBoolean(KEY_DYNAMIC_COLOR_ENABLED, true)

    fun writeDynamicColorEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_DYNAMIC_COLOR_ENABLED, enabled).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "appearance"
        const val KEY_THEME_PREFERENCE = "theme_preference"
        const val KEY_DYNAMIC_COLOR_ENABLED = "dynamic_color_enabled"
    }
}
