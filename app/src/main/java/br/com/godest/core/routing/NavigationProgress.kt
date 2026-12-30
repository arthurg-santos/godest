package br.com.godest.core.routing

import br.com.godest.core.geo.GeoPoint
import br.com.godest.core.geo.distanceMeters

private const val MANEUVER_REACHED_THRESHOLD_METERS = 35.0
private const val DESTINATION_REACHED_THRESHOLD_METERS = 25.0

/**
 * Avança o índice da manobra quando o aparelho está perto do ponto onde a
 * próxima manobra começa. Nunca retrocede e nunca passa da última manobra.
 */
fun advanceManeuverIndex(
    currentIndex: Int,
    maneuvers: List<Maneuver>,
    points: List<GeoPoint>,
    location: GeoPoint,
): Int {
    var index = currentIndex.coerceIn(maneuvers.indices)
    while (index < maneuvers.lastIndex) {
        val nextPointIndex = maneuvers[index + 1].beginShapeIndex.coerceIn(points.indices)
        if (distanceMeters(location, points[nextPointIndex]) <= MANEUVER_REACHED_THRESHOLD_METERS) {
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

fun hasArrived(
    route: RouteData,
    location: GeoPoint,
): Boolean {
    val destination = route.points.lastOrNull() ?: return false
    return distanceMeters(location, destination) <= DESTINATION_REACHED_THRESHOLD_METERS
}
