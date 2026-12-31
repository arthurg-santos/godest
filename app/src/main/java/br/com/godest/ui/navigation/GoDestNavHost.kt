package br.com.godest.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import br.com.godest.ui.map.MapScreen
import br.com.godest.ui.settings.SettingsScreen
import br.com.godest.ui.theme.ThemePreference

private object Routes {
    const val MAP = "map"
    const val SETTINGS = "settings"
}

@Composable
fun GoDestNavHost(
    themePreference: ThemePreference,
    onThemePreferenceChange: (ThemePreference) -> Unit,
    dynamicColorEnabled: Boolean = true,
    onDynamicColorEnabledChange: (Boolean) -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = Routes.MAP,
    ) {
        composable(Routes.MAP) {
            MapScreen(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                themePreference = themePreference,
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                themePreference = themePreference,
                onThemePreferenceChange = onThemePreferenceChange,
                dynamicColorEnabled = dynamicColorEnabled,
                onDynamicColorEnabledChange = onDynamicColorEnabledChange,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
