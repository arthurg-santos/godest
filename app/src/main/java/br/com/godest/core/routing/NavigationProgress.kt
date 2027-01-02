package br.com.godest.core.routing

import br.com.godest.core.geo.GeoPoint
import br.com.godest.core.geo.distanceMeters
import br.com.godest.core.geo.nearestPointIndex

private const val MANEUVER_REACHED_THRESHOLD_METERS = 35.0
private const val DESTINATION_REACHED_THRESHOLD_METERS = 25.0

/**
 * Avança o índice da manobra quando o aparelho está perto do ponto onde a
 * próxima manobra começa ou já passou desse ponto ao longo da rota. Nunca
 * retrocede e nunca passa da última manobra.
 */
fun advanceManeuverIndex(
    currentIndex: Int,
    maneuvers: List<Maneuver>,
    points: List<GeoPoint>,
    location: GeoPoint,
): Int {
    var index = currentIndex.coerceIn(maneuvers.indices)
    val nearestIndex = nearestPointIndex(points, location)
    while (index < maneuvers.lastIndex) {
        val nextPointIndex = maneuvers[index + 1].beginShapeIndex.coerceIn(points.indices)
        // Avança ao entrar no raio da curva OU ao já ter passado dela ao
        // longo da rota (em curva fechada a distância em linha reta para o
        // ponto da curva pode passar de 35m mesmo após a conversão).
        val reachedByDistance =
            distanceMeters(location, points[nextPointIndex]) <= MANEUVER_REACHED_THRESHOLD_METERS
        if (reachedByDistance || nearestIndex >= nextPointIndex) {
            index++
        } else {
            break
        }
    }
    return index
}

/** Distância até o ponto inicial da próxima manobra. */
fun distanceToNextManeuver(
    currentIndex: Int,
    maneuvers: List<Maneuver>,
    points: List<GeoPoint>,
    location: GeoPoint,
): Double? {
    val nextIndex = currentIndex + 1
    if (nextIndex > maneuvers.lastIndex || points.isEmpty()) return null
    val pointIndex = maneuvers[nextIndex].beginShapeIndex.coerceIn(points.indices)
    return distanceMeters(location, points[pointIndex])
}

/** Menor distância da posição atual até qualquer ponto da rota. */
fun distanceToRouteMeters(points: List<GeoPoint>, location: GeoPoint): Double {
    if (points.isEmpty()) return Double.MAX_VALUE
    val nearest = nearestPointIndex(points, location)
    return distanceMeters(points[nearest], location)
}

/**
 * Verdadeiro quando a posição está longe demais de todos os pontos da rota.
 * É o sinal de que o motorista saiu do caminho previsto.
 */
fun isOffRoute(
    points: List<GeoPoint>,
    location: GeoPoint,
    thresholdMeters: Double = OFF_ROUTE_THRESHOLD_METERS,
): Boolean = distanceToRouteMeters(points, location) > thresholdMeters

const val OFF_ROUTE_THRESHOLD_METERS = 60.0

fun hasArrived(
    route: RouteData,
    location: GeoPoint,
): Boolean {
    val destination = route.points.lastOrNull() ?: return false
    return distanceMeters(location, destination) <= DESTINATION_REACHED_THRESHOLD_METERS
}

/**
 * Texto falado com antecedência, por exemplo
 * "Em 300 metros, vire à esquerda na Rua X.".
 */
fun maneuverAheadAnnouncement(instruction: String, distanceMeters: Double): String {
    val spokenDistance = if (distanceMeters >= 1_000) {
        val kilometers = distanceMeters / 1_000.0
        val formatted = String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f", kilometers)
        "$formatted quilômetros"
    } else {
        val rounded = (distanceMeters / 10.0).let { kotlin.math.round(it) * 10 }.toInt()
        "${rounded.coerceAtLeast(10)} metros"
    }
    val loweredInstruction = instruction.replaceFirstChar { it.lowercase() }
    return "Em $spokenDistance, $loweredInstruction"
}
