package br.com.godest.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePreferenceTest {

    @Test
    fun systemPreference_followsSystemTheme() {
        assertTrue(resolveUseDarkTheme(ThemePreference.SYSTEM, systemInDarkTheme = true))
        assertFalse(resolveUseDarkTheme(ThemePreference.SYSTEM, systemInDarkTheme = false))
    }

    @Test
    fun lightPreference_neverUsesDarkTheme() {
        assertFalse(resolveUseDarkTheme(ThemePreference.LIGHT, systemInDarkTheme = true))
        assertFalse(resolveUseDarkTheme(ThemePreference.LIGHT, systemInDarkTheme = false))
    }

    @Test
    fun darkPreference_alwaysUsesDarkTheme() {
        assertTrue(resolveUseDarkTheme(ThemePreference.DARK, systemInDarkTheme = true))
        assertTrue(resolveUseDarkTheme(ThemePreference.DARK, systemInDarkTheme = false))
    }
}
