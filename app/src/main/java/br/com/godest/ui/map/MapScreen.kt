package br.com.godest.ui.map

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.godest.R
import br.com.godest.core.geo.GeoPoint
import br.com.godest.core.geo.distanceMeters
import br.com.godest.core.search.PlaceResult
import br.com.godest.core.voice.VoiceGuideState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    onOpenSettings: () -> Unit,
    navigationViewModel: NavigationViewModel = viewModel(),
) {
    val state by navigationViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val controller = remember(context) { MapController(context) }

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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp),
        ) {
            if (!state.navigationActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = navigationViewModel::onQueryChange,
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { navigationViewModel.onSearchSubmitted() },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = navigationViewModel::onSearchSubmitted) {
                        Text(stringResource(R.string.search_action))
                    }
                }

                if (state.searching) {
                    Row(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.padding(end = 12.dp))
                        Text(stringResource(R.string.searching))
                    }
                }

                if (state.searchResults.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.searchResults, key = { it.point.toKey() }) { result ->
                            PlaceResultItem(
                                result = result,
                                origin = state.location?.point,
                                onClick = { navigationViewModel.onPlaceSelected(result) },
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.search_attribution),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                state.searchError?.let { error ->
                    MessageCard(
                        text = error,
                        isError = true,
                        modifier = Modifier.padding(top = 12.dp),
                    )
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp,
                    ) {
                        TextButton(onClick = onOpenSettings) {
                            Text(stringResource(R.string.settings))
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            when {
                state.arrived -> {
                    ArrivedCard(onConclude = navigationViewModel::onCancelDestination)
                }
                state.navigationActive && state.route != null -> {
                    NavigationCard(
                        state = state,
                        onStop = navigationViewModel::onStopNavigation,
                    )
                }
                state.routing -> {
                    MessageCard(
                        text = stringResource(R.string.route_calculating),
                        isError = false,
                        showProgress = true,
                    )
                }
                state.destination != null && state.route != null -> {
                    RoutePreviewCard(
                        state = state,
                        onStart = navigationViewModel::onStartNavigation,
                        onCancel = navigationViewModel::onCancelDestination,
                    )
                }
            }
        }

        if (!state.navigationActive) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .safeDrawingPadding()
                    .padding(end = 16.dp),
            ) {
                IconButton(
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
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_my_location),
                        contentDescription = stringResource(R.string.locate_content_description),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceResultItem(result: PlaceResult, origin: GeoPoint?, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = result.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = result.address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (origin != null) {
                Text(
                    text = stringResource(
                        R.string.distance_from_here,
                        formatDistance(distanceMeters(origin, result.point)),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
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
        colors = CardDefaults.cardColors(
            containerColor = if (isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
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
private fun RoutePreviewCard(
    state: NavigationUiState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    val destination = state.destination ?: return
    val route = state.route ?: return
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = destination.name,
                style = MaterialTheme.typography.titleLarge,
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
                style = MaterialTheme.typography.bodyLarge,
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
    }
}

@Composable
private fun NavigationCard(state: NavigationUiState, onStop: () -> Unit) {
    val route = state.route ?: return
    val maneuver = route.maneuvers.getOrNull(state.maneuverIndex)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = maneuver?.instruction ?: stringResource(R.string.navigation_continue),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            val distanceText = state.distanceToNextManeuverMeters?.let { meters ->
                stringResource(R.string.maneuver_distance, formatDistance(meters))
            }
            if (distanceText != null) {
                Text(
                    text = distanceText,
                    style = MaterialTheme.typography.bodyLarge,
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
            }
            when (state.voiceState) {
                VoiceGuideState.DOWNLOADING -> Text(
                    text = stringResource(R.string.voice_downloading),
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
    }
}

@Composable
private fun ArrivedCard(onConclude: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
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
