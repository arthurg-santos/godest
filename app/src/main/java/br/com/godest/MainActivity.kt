package br.com.godest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import br.com.godest.ui.navigation.GoDestNavHost
import br.com.godest.ui.theme.GoDestTheme
import br.com.godest.ui.theme.ThemePreferenceRepository

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val themeRepository = ThemePreferenceRepository(applicationContext)

        setContent {
            var themePreference by remember {
                mutableStateOf(themeRepository.readThemePreference())
            }
            var dynamicColorEnabled by remember {
                mutableStateOf(themeRepository.readDynamicColorEnabled())
            }

            GoDestTheme(
                preference = themePreference,
                dynamicColorEnabled = dynamicColorEnabled,
            ) {
                GoDestNavHost(
                    themePreference = themePreference,
                    onThemePreferenceChange = { preference ->
                        themePreference = preference
                        themeRepository.writeThemePreference(preference)
                    },
                    dynamicColorEnabled = dynamicColorEnabled,
                    onDynamicColorEnabledChange = { enabled ->
                        dynamicColorEnabled = enabled
                        themeRepository.writeDynamicColorEnabled(enabled)
                    },
                )
            }
        }
    }
}
