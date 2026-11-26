package mx.celayareporta.app.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** false en las pruebas automáticas (el mapa real necesita librerías nativas). */
val LocalMapasActivos = staticCompositionLocalOf { true }

/** Estilo abierto y gratuito (datos © OpenStreetMap). */
const val ESTILO_MAPA = "https://tiles.openfreemap.org/styles/liberty"

/**
 * Mapa con un pin fijo al centro: el vecino mueve el mapa para ajustar el punto.
 * Al soltar, avisa la nueva posición. Con `interactivo = false` es solo una vista.
 */
@Composable
fun MapaPin(
    lat: Double,
    lng: Double,
    modifier: Modifier = Modifier,
    interactivo: Boolean = true,
    zoom: Double = 17.0,
    alMover: (Double, Double) -> Unit = { _, _ -> },
) {
    if (!LocalMapasActivos.current) {
        MapaFalso(modifier)
        return
    }
    val ctx = LocalContext.current
    val ciclo = LocalLifecycleOwner.current.lifecycle
    val callback = rememberUpdatedState(alMover)
    val vista = remember {
        MapView(ctx).apply { onCreate(null) }
    }
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> vista.onStart()
                Lifecycle.Event.ON_RESUME -> vista.onResume()
                Lifecycle.Event.ON_PAUSE -> vista.onPause()
                Lifecycle.Event.ON_STOP -> vista.onStop()
                else -> Unit
            }
        }
        ciclo.addObserver(obs)
        vista.onStart()
        vista.onResume()
        onDispose {
            ciclo.removeObserver(obs)
            vista.onPause()
            vista.onStop()
            vista.onDestroy()
        }
    }
    LaunchedEffect(vista) {
        vista.getMapAsync { m: MapLibreMap ->
            m.setStyle(Style.Builder().fromUri(ESTILO_MAPA))
            m.cameraPosition = CameraPosition.Builder().target(LatLng(lat, lng)).zoom(zoom).build()
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.uiSettings.isCompassEnabled = false
            m.uiSettings.setAllGesturesEnabled(interactivo)
            if (interactivo) {
                m.uiSettings.isRotateGesturesEnabled = false
                m.addOnCameraIdleListener {
                    val t = m.cameraPosition.target ?: return@addOnCameraIdleListener
                    callback.value(t.latitude, t.longitude)
                }
            }
        }
    }
    LaunchedEffect(lat, lng) {
        vista.getMapAsync { m ->
            val t = m.cameraPosition.target
            if (t == null || kotlin.math.abs(t.latitude - lat) > 1e-6 || kotlin.math.abs(t.longitude - lng) > 1e-6) {
                m.animateCamera(CameraUpdateFactory.newLatLng(LatLng(lat, lng)), 400)
            }
        }
    }
    Box(modifier.semantics { contentDescription = if (interactivo) "Mapa. Mueve el mapa para poner el pin justo donde está el problema." else "Mapa de la ubicación del reporte" }) {
        AndroidView(factory = { vista }, modifier = Modifier.fillMaxSize())
        Pin(Modifier.align(Alignment.Center))
    }
}

@Composable
private fun Pin(modifier: Modifier) {
    Icon(
        Icons.Filled.LocationOn,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(46.dp).offset(y = (-20).dp),
    )
}

/** Dibujo de calles para pruebas y vista previa. */
@Composable
private fun MapaFalso(modifier: Modifier) {
    val fondo = MaterialTheme.colorScheme.surfaceVariant
    val calle = MaterialTheme.colorScheme.surface
    Box(modifier.background(fondo)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawLine(calle, Offset(0f, h * 0.55f), Offset(w, h * 0.42f), strokeWidth = 22f)
            drawLine(calle, Offset(w * 0.3f, 0f), Offset(w * 0.38f, h), strokeWidth = 16f)
            drawLine(calle, Offset(w * 0.78f, 0f), Offset(w * 0.7f, h), strokeWidth = 16f)
        }
        Pin(Modifier.align(Alignment.Center))
        Text("© OpenStreetMap", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
    }
}
