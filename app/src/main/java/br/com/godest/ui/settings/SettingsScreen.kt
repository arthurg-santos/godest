package br.com.godest.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.com.godest.R
import br.com.godest.ui.theme.ThemePreference

private data class ThemeOption(
    val preference: ThemePreference,
    val labelRes: Int,
    val descriptionRes: Int,
)

private val ThemeOptions = listOf(
    ThemeOption(
        preference = ThemePreference.SYSTEM,
        labelRes = R.string.theme_system,
        descriptionRes = R.string.theme_system_description,
    ),
    ThemeOption(
        preference = ThemePreference.LIGHT,
        labelRes = R.string.theme_light,
        descriptionRes = R.string.theme_light_description,
    ),
    ThemeOption(
        preference = ThemePreference.DARK,
        labelRes = R.string.theme_dark,
        descriptionRes = R.string.theme_dark_description,
    ),
)

private data class Attribution(
    val titleRes: Int,
    val descriptionRes: Int,
    val url: String,
)

private val DataAttributions = listOf(
    Attribution(
        titleRes = R.string.attr_osm_title,
        descriptionRes = R.string.attr_osm_desc,
        url = "https://www.openstreetmap.org/copyright",
    ),
    Attribution(
        titleRes = R.string.attr_openfreemap_title,
        descriptionRes = R.string.attr_openfreemap_desc,
        url = "https://openfreemap.org",
    ),
    Attribution(
        titleRes = R.string.attr_naturalearth_title,
        descriptionRes = R.string.attr_naturalearth_desc,
        url = "https://www.naturalearthdata.com/",
    ),
    Attribution(
        titleRes = R.string.attr_nominatim_title,
        descriptionRes = R.string.attr_nominatim_desc,
        url = "https://nominatim.org/",
    ),
    Attribution(
        titleRes = R.string.attr_valhalla_title,
        descriptionRes = R.string.attr_valhalla_desc,
        url = "https://github.com/valhalla/valhalla",
    ),
)

private val CodeAttributions = listOf(
    Attribution(
        titleRes = R.string.attr_maplibre_title,
        descriptionRes = R.string.attr_maplibre_desc,
        url = "https://github.com/maplibre/maplibre-native",
    ),
    Attribution(
        titleRes = R.string.attr_sherpa_title,
        descriptionRes = R.string.attr_sherpa_desc,
        url = "https://github.com/k2-fsa/sherpa-onnx",
    ),
    Attribution(
        titleRes = R.string.attr_piper_title,
        descriptionRes = R.string.attr_piper_desc,
        url = "https://github.com/rhasspy/piper",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themePreference: ThemePreference,
    onThemePreferenceChange: (ThemePreference) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        val context = LocalContext.current
        fun openUrl(url: String) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.appearance),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            ThemeOptions.forEach { option ->
                ThemeOptionRow(
                    label = stringResource(option.labelRes),
                    description = stringResource(option.descriptionRes),
                    selected = themePreference == option.preference,
                    onClick = { onThemePreferenceChange(option.preference) },
                )
            }

            Text(
                text = stringResource(R.string.attributions),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 32.dp, bottom = 4.dp),
            )
            Text(
                text = stringResource(R.string.attribution_data),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            DataAttributions.forEach { attribution ->
                AttributionRow(
                    title = stringResource(attribution.titleRes),
                    description = stringResource(attribution.descriptionRes),
                    onClick = { openUrl(attribution.url) },
                )
            }

            Text(
                text = stringResource(R.string.attribution_code),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
            )
            CodeAttributions.forEach { attribution ->
                AttributionRow(
                    title = stringResource(attribution.titleRes),
                    description = stringResource(attribution.descriptionRes),
                    onClick = { openUrl(attribution.url) },
                )
            }
        }
    }
}

@Composable
private fun AttributionRow(title: String, description: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ThemeOptionRow(
    label: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(
            modifier = Modifier
                .padding(start = 12.dp)
                .weight(1f),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
