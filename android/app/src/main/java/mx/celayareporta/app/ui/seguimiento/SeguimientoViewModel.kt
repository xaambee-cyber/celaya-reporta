package mx.celayareporta.app.ui.seguimiento

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mx.celayareporta.app.Contenedor
import mx.celayareporta.app.datos.local.Pendiente
import mx.celayareporta.app.datos.recordar
import mx.celayareporta.app.datos.red.CercanoMapa
import mx.celayareporta.app.datos.red.Encuesta
import mx.celayareporta.app.datos.red.ErrorApi
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.datos.red.SinConexion
import mx.celayareporta.app.datos.reporte
import mx.celayareporta.app.dominio.CENTRO_CELAYA
import mx.celayareporta.app.ui.inicio.ResumenInicio

class SeguimientoViewModel(private val c: Contenedor) : ViewModel() {
    private val demoLista = MutableStateFlow<List<Reporte>>(emptyList())

    val reportes: StateFlow<List<Reporte>> =
        combine(c.base.reportes().observar(), demoLista, c.modoDemo) { locales, demo, esDemo ->
            if (esDemo) demo else locales.mapNotNull { runCatching { it.reporte() }.getOrNull() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val fotosLocales: StateFlow<Map<String, String>> =
        c.base.reportes().observar().map { l -> l.mapNotNull { r -> r.fotoLocal?.let { r.id to it } }.toMap() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val pendientes: StateFlow<List<Pendiente>> = c.base.pendientes().observar().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val resumen: StateFlow<ResumenInicio> = combine(reportes, pendientes, c.modoDemo) { r, p, demo ->
        ResumenInicio(
            abiertos = r.count { (it.estatus ?: 1) < 3 },
            resueltos = r.count { (it.estatus ?: 0) >= 3 },
            sinSenal = p.count { it.estado == "esperando_senal" },
            listos = p.count { it.estado == "listo_para_revisar" },
            demo = demo,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ResumenInicio())

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando
    private val _aviso = MutableStateFlow<String?>(null)
    val aviso: StateFlow<String?> = _aviso
    private val _detalle = MutableStateFlow<Reporte?>(null)
    val detalle: StateFlow<Reporte?> = _detalle
    private val _cercanos = MutableStateFlow<List<CercanoMapa>?>(null)
    val cercanos: StateFlow<List<CercanoMapa>?> = _cercanos

    fun refrescar() {
        viewModelScope.launch {
            _cargando.value = true
            try {
                val lista = c.repo.misReportes()
                if (c.repo.esDemo) demoLista.value = lista else lista.forEach { c.base.recordar(it) }
                _aviso.value = null
            } catch (e: SinConexion) {
                _aviso.value = "Sin conexión: te mostramos lo último que guardamos."
            } catch (e: ErrorApi) {
                _aviso.value = e.message
            } finally {
                _cargando.value = false
            }
        }
    }

    fun abrir(id: String) {
        viewModelScope.launch {
            _detalle.value = reportes.value.firstOrNull { it.id == id } ?: c.base.reportes().uno(id)?.reporte()
            try {
                val r = c.repo.reporte(id)
                if (!c.repo.esDemo) c.base.recordar(r)
                _detalle.value = r
                _aviso.value = null
            } catch (e: SinConexion) {
                _aviso.value = "Sin conexión: este es el último estado que guardamos."
            } catch (e: Exception) {
                if (_detalle.value == null) _aviso.value = (e as? ErrorApi)?.message ?: "No pudimos cargar el reporte."
            }
        }
    }

    fun responderEncuesta(id: String, e: Encuesta, listo: () -> Unit) {
        viewModelScope.launch {
            try {
                c.repo.encuesta(id, e)
                _detalle.value = _detalle.value?.copy(encuestaRespondida = true)
                listo()
            } catch (ex: Exception) {
                _aviso.value = (ex as? ErrorApi)?.message ?: "No se pudo enviar la encuesta. Intenta de nuevo."
            }
        }
    }

    fun buscarCercanos() {
        viewModelScope.launch {
            _cercanos.value = null
            val p = c.ubicador.actual() ?: CENTRO_CELAYA
            _cercanos.value = try {
                c.repo.cercanos(p.lat, p.lng)
            } catch (e: Exception) {
                _aviso.value = (e as? ErrorApi)?.message ?: "Sin conexión."
                emptyList()
            }
        }
    }

    fun sumarme(id: String) {
        viewModelScope.launch {
            try {
                val r = c.repo.seguir(id)
                if (!c.repo.esDemo) c.base.recordar(r)
                _cercanos.value = _cercanos.value?.map { if (it.reporteId == id) it.copy(loSigo = true) else it }
                _aviso.value = "Listo: te avisaremos de ese reporte."
            } catch (e: Exception) {
                _aviso.value = (e as? ErrorApi)?.message ?: "No se pudo. Intenta de nuevo."
            }
        }
    }

    fun descartarPendiente(id: String) {
        viewModelScope.launch { c.base.pendientes().borrar(id) }
    }

    fun limpiarAviso() {
        _aviso.value = null
    }
}
