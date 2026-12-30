package br.com.godest.core.search

import br.com.godest.core.geo.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceSearchTest {

    @Test
    fun sortByDistance_putsNearbyResultFirst() {
        // Caso real: busca por "Giassi" retornando Itália antes de Santa Catarina.
        val home = GeoPoint(-26.479, -49.095)
        val italy = PlaceResult(
            name = "Giassi",
            address = "Ghisalba, Itália",
            point = GeoPoint(45.59, 9.86),
        )
        val nearby = PlaceResult(
            name = "Giassi",
            address = "Joinville, Santa Catarina",
            point = GeoPoint(-26.304, -48.845),
        )
        val farther = PlaceResult(
            name = "Giassi",
            address = "Blumenau, Santa Catarina",
            point = GeoPoint(-26.919, -49.066),
        )

        val sorted = sortByDistance(listOf(italy, farther, nearby), home)

        assertEquals(listOf(nearby, farther, italy), sorted)
    }
}
