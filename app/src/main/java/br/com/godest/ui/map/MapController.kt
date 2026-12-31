package br.com.godest.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import br.com.godest.core.geo.GeoPoint
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

/**
 * Liga o MapLibreMap ao estado da navegação. Estilos claro (Positron) e
 * escuro (dark) do OpenFreeMap: vetor, dados OpenStreetMap, sem chave.
 */
class MapController(context: Context) {

    private val density = context.resources.displayMetrics.density

    private var map: MapLibreMap? = null
    private var style: Style? = null

    private var routePoints: List<GeoPoint> = emptyList()
    private var destinationPoint: GeoPoint? = null
    private var locationPoint: GeoPoint? = null
    private var requestedStyleUrl: String = LIGHT_STYLE_URL
    private var accentColor: Int = Color.rgb(17, 17, 18)

    /** Troca o estilo claro/escuro do mapa base, mantendo rota e marcadores. */
    fun setDarkStyle(dark: Boolean) {
        val url = if (dark) DARK_STYLE_URL else LIGHT_STYLE_URL
        if (url == requestedStyleUrl) return
        requestedStyleUrl = url
        val currentMap = map ?: return
        currentMap.setStyle(Style.Builder().fromUri(url)) { loadedStyle ->
            style = loadedStyle
            setupLayers(loadedStyle)
            applyPendingData()
        }
    }

    fun attach(mapRef: MapLibreMap) {
        map = mapRef
        // Logo e atribuição ficam acima da barra de gestos do sistema e
        // longe da borda esquerda: a 12dp o botão (ⓘ) cai na zona do gesto
        // de voltar e o toque não chega ao mapa.
        val bottomMargin = (36 * density).toInt()
        val startMargin = (40 * density).toInt()
        mapRef.uiSettings.setAttributionMargins(startMargin, 0, 0, bottomMargin)
        mapRef.uiSettings.setLogoMargins(startMargin, 0, 0, bottomMargin)
        mapRef.setStyle(Style.Builder().fromUri(requestedStyleUrl)) { loadedStyle ->
            style = loadedStyle
            setupLayers(loadedStyle)
            applyPendingData()
        }
        moveCamera(DEFAULT_CENTER, zoom = DEFAULT_ZOOM, bearing = 0f, animate = false)
    }

    /** Cor de destaque do tema (a primária) para rota, destino e posição. */
    fun setAccentColor(argb: Int) {
        if (argb == accentColor) return
        accentColor = argb
        val loadedStyle = style ?: return
        loadedStyle.getLayer(ROUTE_LINE_LAYER_ID)
            ?.setProperties(PropertyFactory.lineColor(argb))
        loadedStyle.removeImage(DESTINATION_ICON_ID)
        loadedStyle.addImage(DESTINATION_ICON_ID, destinationBitmap(argb))
        loadedStyle.removeImage(LOCATION_ICON_ID)
        loadedStyle.addImage(LOCATION_ICON_ID, locationBitmap(argb))
    }

    fun updateRoute(points: List<GeoPoint>) {
        routePoints = points
        style?.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)?.setGeoJson(lineStringGeoJson(points))
    }

    fun clearRoute() {
        routePoints = emptyList()
        style?.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)?.setGeoJson(emptyGeoJson())
    }

    fun setDestination(point: GeoPoint?) {
        destinationPoint = point
        style?.getSourceAs<GeoJsonSource>(DESTINATION_SOURCE_ID)?.setGeoJson(
            point?.let { pointGeoJson(it) } ?: emptyGeoJson(),
        )
    }

    fun setLocation(point: GeoPoint?) {
        locationPoint = point
        style?.getSourceAs<GeoJsonSource>(LOCATION_SOURCE_ID)?.setGeoJson(
            point?.let { pointGeoJson(it) } ?: emptyGeoJson(),
        )
    }

    fun moveCamera(
        point: GeoPoint,
        zoom: Double? = null,
        bearing: Float? = null,
        animate: Boolean = true,
    ) {
        val currentMap = map ?: return
        val builder = CameraPosition.Builder()
            .target(LatLng(point.latitude, point.longitude))
        if (zoom != null) builder.zoom(zoom)
        if (bearing != null) builder.bearing(bearing.toDouble())
        val update = CameraUpdateFactory.newCameraPosition(builder.build())
        if (animate) {
            currentMap.animateCamera(update, CAMERA_ANIMATION_MS)
        } else {
            currentMap.moveCamera(update)
        }
    }

    private fun applyPendingData() {
        updateRoute(routePoints)
        setDestination(destinationPoint)
        setLocation(locationPoint)
    }

    private fun setupLayers(loadedStyle: Style) {
        loadedStyle.addImage(DESTINATION_ICON_ID, destinationBitmap(accentColor))
        loadedStyle.addImage(LOCATION_ICON_ID, locationBitmap(accentColor))

        val routeSource = GeoJsonSource(ROUTE_SOURCE_ID, emptyGeoJson())
        loadedStyle.addSource(routeSource)
        loadedStyle.addLayer(
            LineLayer(ROUTE_CASING_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineColor(Color.WHITE),
                PropertyFactory.lineWidth(9f),
            ),
        )
        loadedStyle.addLayer(
            LineLayer(ROUTE_LINE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineColor(accentColor),
                PropertyFactory.lineWidth(5f),
            ),
        )

        loadedStyle.addSource(GeoJsonSource(DESTINATION_SOURCE_ID, emptyGeoJson()))
        loadedStyle.addLayer(
            SymbolLayer(DESTINATION_LAYER_ID, DESTINATION_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(DESTINATION_ICON_ID),
                PropertyFactory.iconSize(1f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )

        loadedStyle.addSource(GeoJsonSource(LOCATION_SOURCE_ID, emptyGeoJson()))
        loadedStyle.addLayer(
            SymbolLayer(LOCATION_LAYER_ID, LOCATION_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(LOCATION_ICON_ID),
                PropertyFactory.iconSize(1f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    private fun emptyGeoJson(): String =
        JSONObject()
            .put("type", "FeatureCollection")
            .put("features", JSONArray())
            .toString()

    private fun pointGeoJson(point: GeoPoint): String {
        val coordinates = JSONArray().put(point.longitude).put(point.latitude)
        val geometry = JSONObject().put("type", "Point").put("coordinates", coordinates)
        val feature = JSONObject().put("type", "Feature").put("geometry", geometry)
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", JSONArray().put(feature))
            .toString()
    }

    private fun lineStringGeoJson(points: List<GeoPoint>): String {
        if (points.size < 2) return emptyGeoJson()
        val coordinates = JSONArray()
        points.forEach { point ->
            coordinates.put(JSONArray().put(point.longitude).put(point.latitude))
        }
        val geometry = JSONObject().put("type", "LineString").put("coordinates", coordinates)
        val feature = JSONObject().put("type", "Feature").put("geometry", geometry)
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", JSONArray().put(feature))
            .toString()
    }

    private fun destinationBitmap(color: Int): Bitmap {
        val width = 72
        val height = 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val pinPath = Path().apply {
            moveTo(width / 2f, height.toFloat())
            lineTo(width * 0.12f, height * 0.48f)
            cubicTo(
                width * 0.05f, height * 0.38f,
                width * 0.08f, height * 0.10f,
                width * 0.27f, height * 0.05f,
            )
            lineTo(width * 0.73f, height * 0.05f)
            cubicTo(
                width * 0.92f, height * 0.10f,
                width * 0.95f, height * 0.38f,
                width * 0.88f, height * 0.48f,
            )
            close()
        }
        // Contorno branco para o pino continuar visível nos dois estilos.
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawPath(pinPath, outlinePaint)
        canvas.drawPath(pinPath, pinPaint)
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE }
        canvas.drawCircle(width / 2f, height * 0.28f, width * 0.16f, centerPaint)
        return bitmap
    }

    private fun locationBitmap(color: Int): Bitmap {
        val size = 72
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            setShadowLayer(6f, 0f, 2f, Color.argb(80, 0, 0, 0))
        }
        canvas.drawCircle(size / 2f, size / 2f, size * 0.34f, ringPaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawCircle(size / 2f, size / 2f, size * 0.20f, dotPaint)
        return bitmap
    }

    private companion object {
        const val LIGHT_STYLE_URL = "https://tiles.openfreemap.org/styles/positron"
        const val DARK_STYLE_URL = "https://tiles.openfreemap.org/styles/dark"
        const val ROUTE_SOURCE_ID = "route-source"
        const val ROUTE_CASING_LAYER_ID = "route-casing-layer"
        const val ROUTE_LINE_LAYER_ID = "route-line-layer"
        const val DESTINATION_SOURCE_ID = "destination-source"
        const val DESTINATION_LAYER_ID = "destination-layer"
        const val DESTINATION_ICON_ID = "destination-icon"
        const val LOCATION_SOURCE_ID = "location-source"
        const val LOCATION_LAYER_ID = "location-layer"
        const val LOCATION_ICON_ID = "location-icon"
        const val CAMERA_ANIMATION_MS = 800

        val DEFAULT_CENTER = GeoPoint(-23.5505, -46.6333)
        const val DEFAULT_ZOOM = 12.0
    }
}
