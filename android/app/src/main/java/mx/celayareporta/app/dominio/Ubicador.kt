package mx.celayareporta.app.dominio

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class Punto(val lat: Double, val lng: Double, val precisionM: Double?)

/** Centro de Celaya (Jardín Principal): punto de partida del mapa si no hay GPS. */
val CENTRO_CELAYA = Punto(20.5222, -100.8122, null)

/** GPS: primero el proveedor de Google (rápido y preciso); si no hay, el del sistema. */
open class Ubicador(private val ctx: Context) {
    @SuppressLint("MissingPermission")
    open suspend fun actual(timeoutMs: Long = 12_000): Punto? {
        val fused = runCatching {
            withTimeoutOrNull(timeoutMs) {
                val cliente = LocationServices.getFusedLocationProviderClient(ctx)
                val cts = CancellationTokenSource()
                cliente.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
                    ?: cliente.lastLocation.await()
            }
        }.getOrNull()
        if (fused != null) return fused.aPunto()
        return runCatching {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
                ?.aPunto()
        }.getOrNull()
    }

    private fun Location.aPunto() = Punto(latitude, longitude, if (hasAccuracy()) accuracy.toDouble() else null)
}
