package mx.celayareporta.app

import android.app.Application
import org.maplibre.android.MapLibre
import mx.celayareporta.app.trabajo.Avisos
import mx.celayareporta.app.trabajo.Programador

class CelayaReportaApp : Application() {
    lateinit var contenedor: Contenedor
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = Contenedor.crear(this)
        // Mapas: MapLibre con teselas abiertas (OpenFreeMap / OpenStreetMap). Sin llave ni cobro.
        MapLibre.getInstance(this)
        Avisos.crearCanal(this)
        Programador.arrancar(this)
    }
}
