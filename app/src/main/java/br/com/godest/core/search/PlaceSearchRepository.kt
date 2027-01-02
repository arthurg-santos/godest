package br.com.godest.core.search

import br.com.godest.core.geo.GeoPoint
import br.com.godest.core.geo.distanceMeters
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class PlaceResult(
    val name: String,
    val address: String,
    val point: GeoPoint,
)

/** Ordena resultados pela distância a partir de [origin], mais perto primeiro. */
fun sortByDistance(results: List<PlaceResult>, origin: GeoPoint): List<PlaceResult> =
    results.sortedBy { result -> distanceMeters(origin, result.point) }

/**
 * Remove resultados idênticos mantendo a primeira ocorrência. O Nominatim
 * devolve duplicatas com as mesmas coordenadas para alguns lugares (por
 * exemplo, cidade e seu limite administrativo em "Schroeder").
 */
fun dedupeResults(results: List<PlaceResult>): List<PlaceResult> = results.distinct()

/**
 * Busca de endereços no Nominatim (OpenStreetMap).
 *
 * Serviço público pensado para uso leve em desenvolvimento. Para volume
 * maior de uso, o correto é apontar [baseUrl] para uma instância própria.
 */
class PlaceSearchRepository(
    private val baseUrl: String = DEFAULT_BASE_URL,
) {

    suspend fun search(query: String, near: GeoPoint? = null): List<PlaceResult> =
        withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(query, Charsets.UTF_8.name())
        val url = buildString {
            append("$baseUrl/search?q=$encodedQuery&format=jsonv2&limit=20&accept-language=pt-BR")
            if (near != null) {
                // Viés de proximidade no servidor: caixa de ±2° ao redor da
                // posição atual. Sem isso, o Nominatim ordena só pela
                // importância global e um lugar na Itália vem antes do
                // supermercado do bairro vizinho.
                val viewbox = String.format(
                    Locale.US,
                    "%.6f,%.6f,%.6f,%.6f",
                    near.longitude - VIEWBOX_HALF_WIDTH_DEGREES,
                    near.latitude + VIEWBOX_HALF_WIDTH_DEGREES,
                    near.longitude + VIEWBOX_HALF_WIDTH_DEGREES,
                    near.latitude - VIEWBOX_HALF_WIDTH_DEGREES,
                )
                append("&viewbox=").append(viewbox)
            }
        }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val responseCode = connection.responseCode
            val body = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (responseCode !in 200..299) {
                throw IllegalStateException("Nominatim respondeu HTTP $responseCode")
            }
            val results = dedupeResults(parseResults(JSONArray(body)))
            if (near != null) sortByDistance(results, near) else results
        } finally {
            connection.disconnect()
        }
    }

    private fun parseResults(results: JSONArray): List<PlaceResult> =
        (0 until results.length()).mapNotNull { index ->
            val item = results.optJSONObject(index) ?: return@mapNotNull null
            val latitude = item.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
            val longitude = item.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
            val displayName = item.optString("display_name")
            PlaceResult(
                name = displayName.substringBefore(",").ifBlank { displayName },
                address = displayName,
                point = GeoPoint(latitude, longitude),
            )
        }

    private companion object {
        const val DEFAULT_BASE_URL = "https://nominatim.openstreetmap.org"
        const val USER_AGENT = "GoDest/1.0 (Android; arthurg.santos@proton.me)"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
        const val VIEWBOX_HALF_WIDTH_DEGREES = 2.0
    }
}
