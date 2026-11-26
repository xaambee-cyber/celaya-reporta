package mx.celayareporta.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.flow.MutableStateFlow
import mx.celayareporta.app.trabajo.Avisos
import mx.celayareporta.app.ui.AppCelaya

class MainActivity : ComponentActivity() {
    /** A dónde ir si la app se abrió desde un aviso. */
    private val destino = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        leerAviso(intent)
        val c = (application as CelayaReportaApp).contenedor
        setContent { AppCelaya(c, destino) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leerAviso(intent)
    }

    private fun leerAviso(i: Intent?) {
        i?.getStringExtra(Avisos.EXTRA_REPORTE)?.let { destino.value = "reporte/$it" }
        i?.getStringExtra(Avisos.EXTRA_PENDIENTE)?.let { destino.value = "pendiente/$it" }
    }
}
