package br.com.godest.ui.map

import android.app.Application
import android.os.SystemClock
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
import br.com.godest.core.routing.distanceToRouteMeters
import br.com.godest.core.routing.hasArrived
import br.com.godest.core.routing.isOffRoute
import br.com.godest.core.routing.maneuverAheadAnnouncement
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
    val rerouting: Boolean = false,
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

    // Anúncios antecipados da próxima manobra: índice anunciado e estágio
    // (0 = nada, 1 = anunciou a ~300m, 2 = anunciou a ~100m).
    private var announcedManeuverIndex = -1
    private var announcedStage = 0

    // Recálculo de rota: quando o desvio começou e a última tentativa.
    private var offRouteSinceElapsedMs: Long? = null
    private var lastRerouteAttemptElapsedMs = 0L
    private var rerouteJob: Job? = null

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
        announcedManeuverIndex = -1
        announcedStage = 0
        offRouteSinceElapsedMs = null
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
        announcedManeuverIndex = -1
        announcedStage = 0
        offRouteSinceElapsedMs = null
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
        announcedManeuverIndex = -1
        announcedStage = 0
        offRouteSinceElapsedMs = null
        rerouteJob?.cancel()
        _uiState.update {
            it.copy(
                navigationActive = false,
                arrived = false,
                maneuverIndex = 0,
                rerouting = false,
            )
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
        val distanceToNext = distanceToNextManeuver(
            currentIndex = newManeuverIndex,
            maneuvers = route.maneuvers,
            points = route.points,
            location = deviceLocation.point,
        )

        _uiState.update {
            it.copy(
                location = deviceLocation,
                maneuverIndex = newManeuverIndex,
                distanceToNextManeuverMeters = distanceToNext,
                remainingDistanceMeters = remainingDistanceMeters(
                    route.points,
                    deviceLocation.point,
                ),
            )
        }

        maybeAnnounceNextManeuver(route, newManeuverIndex, distanceToNext)
        checkOffRoute(route, deviceLocation.point)
    }

    /**
     * Se o motorista saiu da rota por alguns segundos, recalcula uma rota
     * nova a partir da posição atual até o mesmo destino. O intervalo
     * mínimo entre tentativas evita martelar o serviço de roteamento.
     */
    private fun checkOffRoute(route: RouteData, location: GeoPoint) {
        if (_uiState.value.rerouting) return
        val now = SystemClock.elapsedRealtime()
        if (!isOffRoute(route.points, location)) {
            offRouteSinceElapsedMs = null
            return
        }
        val since = offRouteSinceElapsedMs ?: now.also { offRouteSinceElapsedMs = it }
        val longEnoughOffRoute = now - since >= OFF_ROUTE_DURATION_MS
        val cooldownElapsed = now - lastRerouteAttemptElapsedMs >= REROUTE_COOLDOWN_MS
        if (longEnoughOffRoute && cooldownElapsed) {
            triggerReroute(location, now)
        }
    }

    private fun triggerReroute(location: GeoPoint, nowElapsedMs: Long) {
        val destination = _uiState.value.destination?.point ?: return
        offRouteSinceElapsedMs = null
        lastRerouteAttemptElapsedMs = nowElapsedMs
        _uiState.update { it.copy(rerouting = true) }
        voiceGuide.speak(getApplication<Application>().getString(R.string.recalculating_route))
        rerouteJob?.cancel()
        rerouteJob = viewModelScope.launch {
            try {
                val newRoute = routingRepository.route(location, destination)
                announcedManeuverIndex = -1
                announcedStage = 0
                _uiState.update {
                    it.copy(
                        route = newRoute,
                        rerouting = false,
                        maneuverIndex = 0,
                        distanceToNextManeuverMeters = null,
                        remainingDistanceMeters = newRoute.distanceMeters,
                    )
                }
                if (_uiState.value.navigationActive) {
                    announceCurrentNextManeuver()
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(rerouting = false) }
            }
        }
    }

    /**
     * Anuncia a próxima manobra com antecedência: aos ~300m e de novo aos
     * ~100m ("Em 300 metros, vire à esquerda..."). Falar só no ponto da
     * curva seria tarde demais para o motorista se preparar.
     */
    private fun maybeAnnounceNextManeuver(
        route: RouteData,
        maneuverIndex: Int,
        distanceToNextMeters: Double?,
    ) {
        val nextIndex = maneuverIndex + 1
        if (distanceToNextMeters == null || nextIndex > route.maneuvers.lastIndex) return
        if (announcedManeuverIndex != nextIndex) {
            announcedManeuverIndex = nextIndex
            announcedStage = 0
        }
        val instruction = route.maneuvers[nextIndex].instruction
        when {
            distanceToNextMeters <= 100.0 && announcedStage < 2 -> {
                voiceGuide.speak(maneuverAheadAnnouncement(instruction, distanceToNextMeters))
                announcedStage = 2
            }
            distanceToNextMeters <= 300.0 && announcedStage < 1 -> {
                voiceGuide.speak(maneuverAheadAnnouncement(instruction, distanceToNextMeters))
                announcedStage = 1
            }
        }
    }

    /** Anúncio inicial da próxima manobra, com a distância atual. */
    private fun announceCurrentNextManeuver() {
        val state = _uiState.value
        val route = state.route ?: return
        val maneuverIndex = state.maneuverIndex
        val nextIndex = maneuverIndex + 1
        val location = state.location?.point
        val distanceToNext = if (location != null) {
            distanceToNextManeuver(
                currentIndex = maneuverIndex,
                maneuvers = route.maneuvers,
                points = route.points,
                location = location,
            )
        } else {
            null
        }
        if (nextIndex <= route.maneuvers.lastIndex && distanceToNext != null) {
            voiceGuide.speak(
                maneuverAheadAnnouncement(route.maneuvers[nextIndex].instruction, distanceToNext),
            )
            announcedManeuverIndex = nextIndex
            announcedStage = when {
                distanceToNext <= 100.0 -> 2
                distanceToNext <= 300.0 -> 1
                else -> 0
            }
        } else {
            route.maneuvers.getOrNull(maneuverIndex)?.let { maneuver ->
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
                announceCurrentNextManeuver()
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
                announceCurrentNextManeuver()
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

    private companion object {
        const val OFF_ROUTE_DURATION_MS = 5_000L
        const val REROUTE_COOLDOWN_MS = 15_000L
    }
}
