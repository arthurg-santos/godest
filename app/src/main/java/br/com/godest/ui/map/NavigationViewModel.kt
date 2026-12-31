package br.com.godest.ui.map

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.godest.core.geo.GeoPoint
import br.com.godest.core.geo.remainingDistanceMeters
import br.com.godest.core.location.AndroidLocationSource
import br.com.godest.core.location.DeviceLocation
import br.com.godest.core.routing.RouteData
import br.com.godest.core.routing.ValhallaRoutingRepository
import br.com.godest.core.routing.advanceManeuverIndex
import br.com.godest.core.routing.distanceToNextManeuver
import br.com.godest.core.routing.hasArrived
import br.com.godest.core.search.PlaceResult
import br.com.godest.core.search.PlaceSearchRepository
import br.com.godest.R
import br.com.godest.core.voice.PiperVoiceGuide
import br.com.godest.core.voice.VoiceGuideState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NavigationUiState(
    val query: String = "",
    val searching: Boolean = false,
    val searchResults: List<PlaceResult> = emptyList(),
    val searchError: String? = null,
    val destination: PlaceResult? = null,
    val route: RouteData? = null,
    val routing: Boolean = false,
    val routeError: String? = null,
    val location: DeviceLocation? = null,
    val hasLocationPermission: Boolean = false,
    val locationDenied: Boolean = false,
    val followLocation: Boolean = false,
    val navigationActive: Boolean = false,
    val arrived: Boolean = false,
    val maneuverIndex: Int = 0,
    val distanceToNextManeuverMeters: Double? = null,
    val remainingDistanceMeters: Double? = null,
    val voiceState: VoiceGuideState = VoiceGuideState.NOT_PREPARED,
)

class NavigationViewModel(application: Application) : AndroidViewModel(application) {

    private val locationSource = AndroidLocationSource(application)
    private val searchRepository = PlaceSearchRepository()
    private val routingRepository = ValhallaRoutingRepository()
    private val voiceGuide = PiperVoiceGuide(application)

    private val _uiState = MutableStateFlow(NavigationUiState())
    val uiState: StateFlow<NavigationUiState> = _uiState.asStateFlow()

    private var locationJob: Job? = null
    private var routeJob: Job? = null
    private var voicePreparationJob: Job? = null

    init {
        val granted = locationSource.hasLocationPermission()
        _uiState.update {
            it.copy(
                hasLocationPermission = granted,
                location = if (granted) locationSource.lastKnownLocation() else null,
            )
        }
        if (granted) startLocationUpdates()
    }

    fun onLocationPermissionGranted() {
        _uiState.update {
            it.copy(hasLocationPermission = true, locationDenied = false)
        }
        if (locationSource.lastKnownLocation() != null) {
            _uiState.update { state ->
                state.copy(location = locationSource.lastKnownLocation())
            }
        }
        startLocationUpdates()
        routeJob?.cancel()
        _uiState.value.destination?.let { destination ->
            if (_uiState.value.route == null && !_uiState.value.routing) {
                requestRoute(destination)
            }
        }
    }

    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(hasLocationPermission = false, locationDenied = true)
        }
    }

    fun onRecenterRequested() {
        _uiState.update { it.copy(followLocation = true) }
    }

    fun onUserMapInteraction() {
        if (_uiState.value.followLocation) {
            _uiState.update { it.copy(followLocation = false) }
        }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query, searchError = null) }
    }

    fun onSearchSubmitted() {
        val query = _uiState.value.query.trim()
        if (query.isEmpty()) return
        _uiState.update { it.copy(searching = true, searchError = null, searchResults = emptyList()) }
        viewModelScope.launch {
            try {
                val origin = _uiState.value.location?.point
                    ?: locationSource.lastKnownLocation()?.point
                val results = searchRepository.search(query, near = origin)
                _uiState.update {
                    it.copy(
                        searching = false,
                        searchResults = results,
                        searchError = if (results.isEmpty()) {
                            getApplication<Application>().getString(
                                R.string.search_no_results,
                                query,
                            )
                        } else {
                            null
                        },
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        searching = false,
                        searchError = getApplication<Application>().getString(R.string.search_failed),
                    )
                }
            }
        }
    }

    fun onPlaceSelected(place: PlaceResult) {
        _uiState.update {
            it.copy(
                destination = place,
                searchResults = emptyList(),
                query = "",
                route = null,
                routeError = null,
                maneuverIndex = 0,
                arrived = false,
            )
        }
        requestRoute(place)
    }

    fun onCancelDestination() {
        routeJob?.cancel()
        _uiState.update {
            it.copy(
                destination = null,
                route = null,
                routeError = null,
                routing = false,
                navigationActive = false,
                arrived = false,
            )
        }
    }

    fun onStartNavigation() {
        val state = _uiState.value
        if (state.route == null || state.navigationActive) return
        _uiState.update {
            it.copy(
                navigationActive = true,
                followLocation = true,
                maneuverIndex = 0,
                arrived = false,
            )
        }
        ensureVoicePrepared()
    }

    fun onStopNavigation() {
        _uiState.update {
            it.copy(navigationActive = false, arrived = false, maneuverIndex = 0)
        }
    }

    override fun onCleared() {
        voiceGuide.release()
        super.onCleared()
    }

    private fun startLocationUpdates() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            locationSource.locationUpdates().collect { deviceLocation ->
                onLocationUpdated(deviceLocation)
            }
        }
    }

    private fun onLocationUpdated(deviceLocation: DeviceLocation) {
        val state = _uiState.value
        val route = state.route

        if (!state.navigationActive || route == null) {
            _uiState.update { it.copy(location = deviceLocation) }
            return
        }

        if (hasArrived(route, deviceLocation.point)) {
            _uiState.update {
                it.copy(
                    location = deviceLocation,
                    navigationActive = false,
                    arrived = true,
                )
            }
            voiceGuide.speak(getApplication<Application>().getString(R.string.arrived_speech))
            _uiState.update { it.copy(followLocation = false) }
            return
        }

        val newManeuverIndex = advanceManeuverIndex(
            currentIndex = state.maneuverIndex,
            maneuvers = route.maneuvers,
            points = route.points,
            location = deviceLocation.point,
        )
        val maneuverChanged = newManeuverIndex != state.maneuverIndex

        _uiState.update {
            it.copy(
                location = deviceLocation,
                maneuverIndex = newManeuverIndex,
                distanceToNextManeuverMeters = distanceToNextManeuver(
                    currentIndex = newManeuverIndex,
                    maneuvers = route.maneuvers,
                    points = route.points,
                    location = deviceLocation.point,
                ),
                remainingDistanceMeters = remainingDistanceMeters(
                    route.points,
                    deviceLocation.point,
                ),
            )
        }

        if (maneuverChanged) {
            route.maneuvers.getOrNull(newManeuverIndex)?.let { maneuver ->
                voiceGuide.speak(maneuver.instruction)
            }
        }
    }

    /**
     * Baixa o modelo Piper uma única vez (primeira rota calculada) e, nas
     * aberturas seguintes, apenas carrega o modelo já salvo no aparelho.
     * Se a navegação começar antes de ficar pronta, anuncia a primeira
     * manobra assim que a voz estiver pronta.
     */
    private fun ensureVoicePrepared() {
        if (_uiState.value.voiceState == VoiceGuideState.READY) {
            if (_uiState.value.navigationActive) {
                _uiState.value.route?.maneuvers?.firstOrNull()?.let { maneuver ->
                    voiceGuide.speak(maneuver.instruction)
                }
            }
            return
        }
        if (voicePreparationJob?.isActive == true) return
        voicePreparationJob = viewModelScope.launch {
            val initialState = if (voiceGuide.isModelDownloaded()) {
                VoiceGuideState.PREPARING
            } else {
                VoiceGuideState.DOWNLOADING
            }
            _uiState.update { it.copy(voiceState = initialState) }
            val voiceState = voiceGuide.prepare()
            _uiState.update { it.copy(voiceState = voiceState) }
            if (voiceState == VoiceGuideState.READY && _uiState.value.navigationActive) {
                _uiState.value.route?.maneuvers?.firstOrNull()?.let { maneuver ->
                    voiceGuide.speak(maneuver.instruction)
                }
            }
        }
    }

    private fun requestRoute(destination: PlaceResult) {
        val origin: GeoPoint = _uiState.value.location?.point
            ?: locationSource.lastKnownLocation()?.point
            ?: run {
                _uiState.update {
                    it.copy(
                        routeError = getApplication<Application>().getString(R.string.location_needed),
                        locationDenied = !it.hasLocationPermission,
                    )
                }
                return
            }

        routeJob?.cancel()
        _uiState.update { it.copy(routing = true, routeError = null) }
        routeJob = viewModelScope.launch {
            try {
                val route = routingRepository.route(origin, destination.point)
                _uiState.update {
                    it.copy(
                        route = route,
                        routing = false,
                        maneuverIndex = 0,
                        distanceToNextManeuverMeters = null,
                        remainingDistanceMeters = route.distanceMeters,
                    )
                }
                ensureVoicePrepared()
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        routing = false,
                        routeError = getApplication<Application>().getString(R.string.route_failed),
                    )
                }
            }
        }
    }
}
