package br.com.godest.core.geo

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

fun distanceMeters(from: GeoPoint, to: GeoPoint): Double {
    val earthRadiusMeters = 6_371_000.0
    val deltaLatitude = Math.toRadians(to.latitude - from.latitude)
    val deltaLongitude = Math.toRadians(to.longitude - from.longitude)
    val a = sin(deltaLatitude / 2).pow(2) +
        cos(Math.toRadians(from.latitude)) *
        cos(Math.toRadians(to.latitude)) *
        sin(deltaLongitude / 2).pow(2)
    return 2 * earthRadiusMeters * atan2(sqrt(a), sqrt(1 - a))
}

/** Índice do ponto da rota mais próximo de [location]. */
fun nearestPointIndex(points: List<GeoPoint>, location: GeoPoint): Int {
    var bestIndex = 0
    var bestDistance = Double.MAX_VALUE
    points.forEachIndexed { index, point ->
        val distance = distanceMeters(point, location)
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = index
        }
    }
    return bestIndex
}

/** Distância restante ao destino percorrendo a polyline a partir de [location]. */
fun remainingDistanceMeters(points: List<GeoPoint>, location: GeoPoint): Double {
    if (points.size < 2) return 0.0
    val startIndex = nearestPointIndex(points, location)
    var total = 0.0
    for (index in startIndex until points.lastIndex) {
        total += distanceMeters(points[index], points[index + 1])
    }
    return total
}
