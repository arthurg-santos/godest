package br.com.godest.ui.map

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.godest.R
import br.com.godest.core.geo.GeoPoint
import br.com.godest.core.geo.distanceMeters
import br.com.godest.core.search.PlaceResult
import br.com.godest.core.voice.VoiceGuideState
import br.com.godest.ui.theme.ThemePreference
import br.com.godest.ui.theme.resolveUseDarkTheme
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onOpenSettings: () -> Unit,
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    navigationViewModel: NavigationViewModel = viewModel(),
) {
    val state by navigationViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val controller = remember(context) { MapController(context) }
    var searchActive by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions.values.any { it }
        if (granted) {
            navigationViewModel.onLocationPermissionGranted()
        } else {
            navigationViewModel.onLocationPermissionDenied()
        }
    }
    val requestLocationPermission = {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    val useDarkTheme = resolveUseDarkTheme(themePreference, isSystemInDarkTheme())
    LaunchedEffect(useDarkTheme) {
        controller.setDarkStyle(useDarkTheme)
    }
    val accentColor = MaterialTheme.colorScheme.primary.toArgb()
    LaunchedEffect(accentColor) {
        controller.setAccentColor(accentColor)
    }
    LaunchedEffect(state.route?.points) {
        controller.updateRoute(state.route?.points.orEmpty())
    }
    LaunchedEffect(state.destination?.point) {
        controller.setDestination(state.destination?.point)
        state.destination?.point?.let { point ->
            controller.moveCamera(point, zoom = 15.0)
        }
    }
    LaunchedEffect(state.location?.point) {
        val deviceLocation = state.location ?: return@LaunchedEffect
        controller.setLocation(deviceLocation.point)
        if (state.followLocation) {
            controller.moveCamera(
                point = deviceLocation.point,
                zoom = if (state.navigationActive) null else 16.0,
                bearing = if (state.navigationActive) deviceLocation.bearingDegrees else null,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoDestMap(
            controller = controller,
            onUserInteraction = navigationViewModel::onUserMapInteraction,
            modifier = Modifier.fillMaxSize(),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            if (!state.navigationActive) {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SearchBar(
                            query = state.query,
                            onQueryChange = navigationViewModel::onQueryChange,
                            onSearch = { navigationViewModel.onSearchSubmitted() },
                            active = searchActive,
                            onActiveChange = { active -> searchActive = active },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(stringResource(R.string.search_hint))
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(
                                        onClick = { navigationViewModel.onQueryChange("") },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(
                                                R.string.clear_search,
                                            ),
                                        )
                                    }
                                }
                            },
                            colors = SearchBarDefaults.colors(
                                containerColor =
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        ) {
                            SearchResultsContent(
                                state = state,
                                onPlaceSelected = { result ->
                                    navigationViewModel.onPlaceSelected(result)
                                    searchActive = false
                                },
                            )
                        }
                        if (!searchActive) {
                            Spacer(Modifier.padding(start = 8.dp))
                            FilledIconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.size(56.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.settings),
                                )
                            }
                        }
                    }

                    state.routeError?.let { error ->
                        MessageCard(
                            text = error,
                            isError = true,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }

                    if (state.locationDenied && state.destination == null) {
                        MessageCard(
                            text = stringResource(R.string.location_denied_hint),
                            isError = false,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        if (state.hasLocationPermission) {
                            navigationViewModel.onRecenterRequested()
                            state.location?.point?.let { point ->
                                controller.moveCamera(point, zoom = 16.0)
                            }
                        } else {
                            requestLocationPermission()
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_my_location),
                        contentDescription = stringResource(R.string.locate_content_description),
                    )
                }
            }

            when {
                state.arrived -> {
                    BottomSheetContent {
                        ArrivedContent(onConclude = navigationViewModel::onCancelDestination)
                    }
                }
                state.navigationActive && state.route != null -> {
                    BottomSheetContent {
                        NavigationContent(
                            state = state,
                            onStop = navigationViewModel::onStopNavigation,
                        )
                    }
                }
                state.routing -> {
                    BottomSheetContent {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.padding(end = 16.dp))
                            Text(
                                text = stringResource(R.string.route_calculating),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
                state.destination != null && state.route != null -> {
                    BottomSheetContent {
                        RoutePreviewContent(
                            state = state,
                            onStart = navigationViewModel::onStartNavigation,
                            onCancel = navigationViewModel::onCancelDestination,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultsContent(
    state: NavigationUiState,
    onPlaceSelected: (PlaceResult) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        when {
            state.searching -> {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.padding(end = 16.dp))
                    Text(
                        text = stringResource(R.string.searching),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            state.searchError != null -> {
                Text(
                    text = state.searchError,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            state.searchResults.isNotEmpty() -> {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    // Índice na chave: dois resultados podem dividir as mesmas
                    // coordenadas e uma chave repetida derruba a LazyColumn.
                    itemsIndexed(
                        state.searchResults,
                        key = { index, result -> "${result.point.toKey()}-$index" },
                    ) { _, result ->
                        PlaceResultItem(
                            result = result,
                            origin = state.location?.point,
                            onClick = { onPlaceSelected(result) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.search_attribution),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            else -> {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PlaceResultItem(result: PlaceResult, origin: GeoPoint?, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(
                text = result.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Column {
                Text(
                    text = result.address,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (origin != null) {
                    Text(
                        text = stringResource(
                            R.string.distance_from_here,
                            formatDistance(distanceMeters(origin, result.point)),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        leadingContent = {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/**
 * Superfície de bottom sheet persistente conforme o Material 3: container
 * surfaceContainerLow, cantos superiores extra-grandes (28dp), elevação 1 e
 * drag handle de 32x4dp centrado no topo.
 */
@Composable
private fun BottomSheetContent(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp, bottom = 16.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    ),
            )
            content()
        }
    }
}

@Composable
private fun MessageCard(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    showProgress: Boolean = false,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showProgress) {
                CircularProgressIndicator(Modifier.padding(end = 12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun RoutePreviewContent(
    state: NavigationUiState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    val destination = state.destination ?: return
    val route = state.route ?: return
    Text(
        text = destination.name,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = destination.address,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 4.dp),
    )
    Text(
        text = stringResource(
            R.string.route_summary,
            formatDistance(route.distanceMeters),
            formatDuration(route.durationSeconds),
        ),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp),
    )
    Text(
        text = stringResource(R.string.route_attribution),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onCancel) {
            Text(stringResource(R.string.cancel))
        }
        Button(onClick = onStart) {
            Text(stringResource(R.string.start_navigation))
        }
    }
}

@Composable
private fun NavigationContent(state: NavigationUiState, onStop: () -> Unit) {
    val route = state.route ?: return
    val maneuver = route.maneuvers.getOrNull(state.maneuverIndex)
    Text(
        text = maneuver?.instruction ?: stringResource(R.string.navigation_continue),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.SemiBold,
    )
    val distanceText = state.distanceToNextManeuverMeters?.let { meters ->
        stringResource(R.string.maneuver_distance, formatDistance(meters))
    }
    if (distanceText != null) {
        Text(
            text = distanceText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    val remainingMeters = state.remainingDistanceMeters
    if (remainingMeters != null && route.distanceMeters > 0) {
        val remainingSeconds =
            route.durationSeconds * (remainingMeters / route.distanceMeters)
        Text(
            text = stringResource(
                R.string.remaining_summary,
                formatDistance(remainingMeters),
                formatDuration(remainingSeconds),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        val progress = 1f - (remainingMeters / route.distanceMeters).toFloat()
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
        )
    }
    if (state.rerouting) {
        Text(
            text = stringResource(R.string.recalculating_route),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
    when (state.voiceState) {
        VoiceGuideState.DOWNLOADING -> Text(
            text = stringResource(R.string.voice_downloading),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        VoiceGuideState.PREPARING -> Text(
            text = stringResource(R.string.voice_preparing),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        VoiceGuideState.UNAVAILABLE -> Text(
            text = stringResource(R.string.voice_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        else -> Unit
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = onStop) {
            Text(stringResource(R.string.stop_navigation))
        }
    }
}

@Composable
private fun ArrivedContent(onConclude: () -> Unit) {
    Text(
        text = stringResource(R.string.arrived_title),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Button(onClick = onConclude) {
            Text(stringResource(R.string.arrived_action))
        }
    }
}

private fun formatDistance(meters: Double): String {
    if (meters < 1_000) {
        return "${meters.roundToInt()} m"
    }
    return String.format(Locale.forLanguageTag("pt-BR"), "%.1f km", meters / 1_000.0)
}

private fun formatDuration(seconds: Double): String {
    val totalMinutes = (seconds / 60.0).roundToInt()
    if (totalMinutes < 60) {
        return "$totalMinutes min"
    }
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0) "$hours h" else "$hours h $minutes min"
}

private fun GeoPoint.toKey(): String = "$latitude,$longitude"
