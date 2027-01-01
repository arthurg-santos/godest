package br.com.godest.core.routing

import br.com.godest.core.geo.GeoPoint
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class Maneuver(
    val instruction: String,
    val streetName: String?,
    val lengthMeters: Double,
    val beginShapeIndex: Int,
)

data class RouteData(
    val points: List<GeoPoint>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val maneuvers: List<Maneuver>,
)

/** Decodifica polyline codificada do Valhalla (precisão 6, padrão da API). */
fun decodePolyline6(encoded: String): List<GeoPoint> {
    val points = mutableListOf<GeoPoint>()
    var latitude = 0L
    var longitude = 0L
    var index = 0
    while (index < encoded.length) {
        var shift = 0
        var value = 0L
        while (true) {
            val byte = encoded[index++].code - 63
            value = value or ((byte and 0x1F).toLong() shl shift)
            shift += 5
            if (byte < 0x20) break
        }
        latitude += if (value and 1L != 0L) (value shr 1).inv() else value shr 1

        shift = 0
        value = 0L
        while (true) {
            val byte = encoded[index++].code - 63
            value = value or ((byte and 0x1F).toLong() shl shift)
            shift += 5
            if (byte < 0x20) break
        }
        longitude += if (value and 1L != 0L) (value shr 1).inv() else value shr 1

        points += GeoPoint(latitude / 1_000_000.0, longitude / 1_000_000.0)
    }
    return points
}

/**
 * Converte a instrução em inglês do Valhalla para português brasileiro,
 * usando o nome da rua retornado pela própria manobra. Instruções fora
 * dos padrões conhecidos são mantidas como vêm do servidor.
 */
fun translateManeuverInstruction(instruction: String, streetName: String?): String {
    val street = streetName?.takeIf { it.isNotBlank() }
    fun withStreet(prefix: String): String =
        if (street != null) "$prefix $street." else "$prefix."

    return when {
        instruction.startsWith("Start out on") || instruction.startsWith("Start on") ->
            withStreet("Siga por")
        else -> translateFallback(instruction, street)
    }
}

private fun translateFallback(instruction: String, street: String?): String {
    // "Vire à esquerda na Rua X"; nomes sem artigo claro ficam sem preposição.
    val streetPart = street?.let { name ->
        val feminineRoads = listOf("Rua ", "Avenida ", "Praça ", "Rodovia ", "Alameda ", "Travessa ", "Estrada ")
        if (feminineRoads.any { name.startsWith(it) }) " na $name" else " $name"
    }.orEmpty()
    return when {
        instruction.contains("destination", ignoreCase = true) -> when {
            instruction.contains("on the right", ignoreCase = true) ->
                "Seu destino está à direita."
            instruction.contains("on the left", ignoreCase = true) ->
                "Seu destino está à esquerda."
            else -> "Você chegou ao destino."
        }
        instruction.contains("You have arrived") ->
            "Você chegou ao destino."
        instruction.contains("U-turn") ->
            "Faça o retorno$streetPart."
        instruction.startsWith("Exit") && instruction.contains("Roundabout") ->
            "Saia da rotatória$streetPart."
        instruction.contains("Bear left") ->
            "Vire levemente à esquerda$streetPart."
        instruction.contains("Turn slight left") ->
            "Vire levemente à esquerda$streetPart."
        instruction.contains("Turn slight right") || instruction.contains("Bear right") ->
            "Vire levemente à direita$streetPart."
        instruction.contains("Turn sharp left") ->
            "Vire à esquerda bem fechada$streetPart."
        instruction.contains("Turn sharp right") ->
            "Vire à direita bem fechada$streetPart."
        instruction.contains("Turn left") ->
            "Vire à esquerda$streetPart."
        instruction.contains("Turn right") ->
            "Vire à direita$streetPart."
        instruction.contains("Roundabout") ->
            "Entre na rotatória."
        instruction.contains("Merge") ->
            "Entre na via."
        instruction.contains("Fork") ->
            "Siga pela bifurcação$streetPart."
        instruction.contains("Continue") || instruction.contains("Drive") || instruction.contains("Go") ->
            if (street != null) "Siga por $street." else "Siga em frente."
        else -> instruction
    }
}

/**
 * Roteamento automotivo no Valhalla.
 *
 * O padrão é a instância pública de demonstração da OSM Deutschland, sem
 * chave. Para uso contínuo, aponte [baseUrl] para um servidor Valhalla
 * próprio; o contrato da API é o mesmo.
 */
class ValhallaRoutingRepository(
    private val baseUrl: String = DEFAULT_BASE_URL,
) {

    suspend fun route(origin: GeoPoint, destination: GeoPoint): RouteData =
        withContext(Dispatchers.IO) {
            val requestBody = JSONObject()
                .put(
                    "locations",
                    org.json.JSONArray()
                        .put(JSONObject().put("lat", origin.latitude).put("lon", origin.longitude))
                        .put(
                            JSONObject()
                                .put("lat", destination.latitude)
                                .put("lon", destination.longitude),
                        ),
                )
                .put("costing", "auto")
                .put("directions_options", JSONObject().put("units", "kilometers"))
                .put("shape", JSONObject().put("shape_format", "polyline6"))
                .toString()

            val connection = (URL("$baseUrl/route").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_SECONDS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                connection.outputStream.use { it.write(requestBody.toByteArray(Charsets.UTF_8)) }
                val responseCode = connection.responseCode
                val body = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                if (responseCode !in 200..299) {
                    throw IllegalStateException("Valhalla respondeu HTTP $responseCode")
                }
                parseRoute(JSONObject(body))
            } finally {
                connection.disconnect()
            }
        }

    private fun parseRoute(response: JSONObject): RouteData {
        val trip = response.getJSONObject("trip")
        val summary = trip.getJSONObject("summary")
        val leg = trip.getJSONArray("legs").getJSONObject(0)
        val points = decodePolyline6(leg.optString("shape"))
        val maneuversArray = leg.optJSONArray("maneuvers") ?: org.json.JSONArray()
        val maneuvers = (0 until maneuversArray.length()).mapNotNull { index ->
            val item = maneuversArray.optJSONObject(index) ?: return@mapNotNull null
            val streetNames = item.optJSONArray("street_names")
            val streetName = if (streetNames != null && streetNames.length() > 0) {
                streetNames.optString(0).takeIf { it.isNotBlank() }
            } else {
                null
            }
            Maneuver(
                instruction = translateManeuverInstruction(
                    item.optString("instruction"),
                    streetName,
                ),
                streetName = streetName,
                lengthMeters = item.optDouble("length", 0.0) * 1_000.0,
                beginShapeIndex = item.optInt("begin_shape_index", 0),
            )
        }
        return RouteData(
            points = points,
            distanceMeters = summary.optDouble("length", 0.0) * 1_000.0,
            durationSeconds = summary.optDouble("time", 0.0),
            maneuvers = maneuvers,
        )
    }

    private companion object {
        const val DEFAULT_BASE_URL = "https://valhalla1.openstreetmap.de"
        const val USER_AGENT = "GoDest/1.0 (Android; arthurg.santos@proton.me)"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_SECONDS = 30_000
    }
}
