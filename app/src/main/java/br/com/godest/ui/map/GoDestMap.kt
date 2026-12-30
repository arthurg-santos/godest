package br.com.godest.ui.map

import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView

@Composable
fun GoDestMap(
    controller: MapController,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapView by remember { mutableStateOf<MapView?>(null) }

    DisposableEffect(lifecycleOwner, mapView) {
        val currentMapView = mapView
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> currentMapView?.onStart()
                Lifecycle.Event.ON_RESUME -> currentMapView?.onResume()
                Lifecycle.Event.ON_PAUSE -> currentMapView?.onPause()
                Lifecycle.Event.ON_STOP -> currentMapView?.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentMapView?.onDestroy()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { factoryContext ->
            MapLibre.getInstance(factoryContext)
            MapView(factoryContext).also { createdMapView ->
                createdMapView.onCreate(null)
                createdMapView.getMapAsync { mapLibreMap ->
                    controller.attach(mapLibreMap)
                }
                createdMapView.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_DOWN) {
                        onUserInteraction()
                    }
                    false
                }
                mapView = createdMapView
            }
        },
    )
}
