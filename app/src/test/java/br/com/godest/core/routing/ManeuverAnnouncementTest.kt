package br.com.godest.core.routing

import org.junit.Assert.assertEquals
import org.junit.Test

class ManeuverAnnouncementTest {

    @Test
    fun maneuverAheadAnnouncement_spatialMeters() {
        assertEquals(
            "Em 300 metros, vire à esquerda na Rua X.",
            maneuverAheadAnnouncement("Vire à esquerda na Rua X.", 297.0),
        )
        assertEquals(
            "Em 100 metros, siga por Avenida Paulista.",
            maneuverAheadAnnouncement("Siga por Avenida Paulista.", 104.0),
        )
    }

    @Test
    fun maneuverAheadAnnouncement_kilometers() {
        assertEquals(
            "Em 1,2 quilômetros, entre na via Rodovia Anhanguera.",
            maneuverAheadAnnouncement("Entre na via Rodovia Anhanguera.", 1_240.0),
        )
    }
}
