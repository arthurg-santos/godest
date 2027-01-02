package br.com.godest.core.routing

import br.com.godest.core.geo.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingTest {

    @Test
    fun decodePolyline6_decodesValhallaShape() {
        // Polyline6 sintética equivalente ao início de uma rota real em São Paulo.
        val encoded = "tfk|k@xyf}wA}b@|e@w|Av|A"
        val points = decodePolyline6(encoded)

        assertEquals(3, points.size)
        assertEquals(-23.550075, points.first().latitude, 0.000_001)
        assertEquals(-46.632877, points.first().longitude, 0.000_001)
        assertEquals(-23.548, points.last().latitude, 0.000_001)
        assertEquals(-46.635, points.last().longitude, 0.000_001)
    }

    @Test
    fun translateManeuverInstruction_convertsKnownPatterns() {
        assertEquals(
            "Siga por Rua Irmã Simpliciana.",
            translateManeuverInstruction(
                "Drive north on Rua Irmã Simpliciana.",
                "Rua Irmã Simpliciana",
            ),
        )
        // "Start out" não entra no caminho acima porque começa com Drive;
        // o caso Start é exercido direto:
        assertEquals(
            "Siga por Avenida Paulista.",
            translateManeuverInstruction("Start out on Avenida Paulista.", "Avenida Paulista"),
        )
        assertEquals(
            "Vire à esquerda na Rua Venceslau Brás.",
            translateManeuverInstruction(
                "Turn left toward Prefeitura/Gabinete.",
                "Rua Venceslau Brás",
            ),
        )
        assertEquals(
            "Vire à direita na Praça da Sé.",
            translateManeuverInstruction("Turn right onto Praça da Sé.", "Praça da Sé"),
        )
        assertEquals(
            "Vire levemente à direita Parque Anhangabaú.",
            translateManeuverInstruction(
                "Bear right onto Parque Anhangabaú.",
                "Parque Anhangabaú",
            ),
        )
        assertEquals(
            "Você chegou ao destino.",
            translateManeuverInstruction("You have arrived at your destination.", null),
        )
        assertEquals(
            "Você chegou ao destino.",
            translateManeuverInstruction("You have reached your destination.", null),
        )
        assertEquals(
            "Seu destino está à direita.",
            translateManeuverInstruction("Your destination is on the right.", null),
        )
        assertEquals(
            "Seu destino está à esquerda.",
            translateManeuverInstruction("Your destination is on the left.", null),
        )
    }

    @Test
    fun advanceManeuverIndex_advancesNearNextManeuverPoint() {
        val points = listOf(
            GeoPoint(0.0, 0.0),
            GeoPoint(0.0, 0.001),
            GeoPoint(0.0, 0.002),
            GeoPoint(0.0, 0.003),
        )
        val maneuvers = listOf(
            Maneuver("Siga", null, 100.0, beginShapeIndex = 0),
            Maneuver("Vire", null, 100.0, beginShapeIndex = 2),
            Maneuver("Chegou", null, 0.0, beginShapeIndex = 3),
        )

        // Longe do segundo ponto: não avança.
        assertEquals(
            0,
            advanceManeuverIndex(0, maneuvers, points, GeoPoint(0.0, 0.0001)),
        )
        // Perto do ponto de índice 2 (a ~11 m dele): avança uma manobra.
        assertEquals(
            1,
            advanceManeuverIndex(0, maneuvers, points, GeoPoint(0.0, 0.0019)),
        )
        // Nunca passa da última manobra.
        assertEquals(
            2,
            advanceManeuverIndex(1, maneuvers, points, GeoPoint(0.0, 0.0029)),
        )
    }

    @Test
    fun advanceManeuverIndex_advancesAfterPassingCurvePoint() {
        // Curva fechada: ponto além da curva está a >35m em linha reta do
        // ponto da manobra, mas já passou dele ao longo da rota.
        val points = listOf(
            GeoPoint(0.0, 0.0),
            GeoPoint(0.0, 0.001),
            GeoPoint(0.001, 0.0015),
        )
        val maneuvers = listOf(
            Maneuver("Siga", null, 100.0, beginShapeIndex = 0),
            Maneuver("Vire", null, 100.0, beginShapeIndex = 1),
            Maneuver("Chegou", null, 0.0, beginShapeIndex = 2),
        )

        // Passou dos dois pontos seguintes ao longo da rota: avança até a última.
        assertEquals(
            2,
            advanceManeuverIndex(0, maneuvers, points, GeoPoint(0.001, 0.0015)),
        )
    }

    @Test
    fun isOffRoute_detectsDeviationFromRoute() {
        val points = listOf(
            GeoPoint(0.0, 0.0),
            GeoPoint(0.0, 0.001),
            GeoPoint(0.0, 0.002),
        )

        // Sobre a rota (a poucos metros do ponto do meio): não desviou.
        assertEquals(
            false,
            isOffRoute(points, GeoPoint(0.0001, 0.001)),
        )
        // Bem longe de qualquer ponto da rota: desviou.
        assertEquals(
            true,
            isOffRoute(points, GeoPoint(0.005, 0.001)),
        )
        assertEquals(true, isOffRoute(emptyList(), GeoPoint(0.0, 0.0)))
    }

    @Test
    fun hasArrived_detectsDestinationProximity() {
        val route = RouteData(
            points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 0.01)),
            distanceMeters = 1_100.0,
            durationSeconds = 120.0,
            maneuvers = listOf(Maneuver("Fim", null, 0.0, beginShapeIndex = 1)),
        )

        assertTrue(hasArrived(route, GeoPoint(0.0, 0.0099)))
    }
}
