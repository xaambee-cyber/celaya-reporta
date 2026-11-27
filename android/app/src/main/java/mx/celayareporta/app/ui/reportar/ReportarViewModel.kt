package mx.celayareporta.app.ui.reportar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mx.celayareporta.app.Contenedor
import mx.celayareporta.app.datos.local.Pendiente
import mx.celayareporta.app.datos.recordar
import mx.celayareporta.app.datos.red.ColoniaSimple
import mx.celayareporta.app.datos.red.Contacto
import mx.celayareporta.app.datos.red.EntradaClasificar
import mx.celayareporta.app.datos.red.ErrorApi
import mx.celayareporta.app.datos.red.IncidenciaDto
import mx.celayareporta.app.datos.red.JsonApp
import mx.celayareporta.app.datos.red.NuevoReporte
import mx.celayareporta.app.datos.red.Propuesta
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.datos.red.SinConexion
import mx.celayareporta.app.dominio.CalidadFoto
import mx.celayareporta.app.dominio.Incidencias
import mx.celayareporta.app.dominio.Punto
import mx.celayareporta.app.dominio.ligaMaps
import mx.celayareporta.app.ia.FotoProcesada
import mx.celayareporta.app.trabajo.Programador
import mx.celayareporta.app.trabajo.guardarFotoLocal
import java.io.File
import java.time.Instant
import java.util.Base64
import java.util.UUID

/** Todo lo que el vecino puede ver y EDITAR en la tarjeta "Revisa y envía". */
data class Borrador(
    val foto: FotoProcesada? = null,
    val capturadaEn: String? = null,
    val texto: String = "",
    val punto: Punto? = null,
    val enElLugar: Boolean = true,
    val propuesta: Propuesta? = null,
    val incidencia: IncidenciaDto? = null,
    val calle: String = "",
    val numero: String = "S/N",
    val entre1: String = "",
    val entre2: String = "",
    val colonia: ColoniaSimple? = null,
    val coloniasSugeridas: List<ColoniaSimple> = emptyList(),
    val descripcion: String = "",
    val contacto: Contacto = Contacto(),
    val enviarContacto: Boolean = false,
    val calleEditada: Boolean = false,
    val idempotencia: String = UUID.randomUUID().toString(),
    val pendienteId: String? = null,
    /** Fotos ilegibles o dudosas no se adjuntan. */
    val usarFoto: Boolean = true,
) {
    val faltante: String?
        get() = when {
            incidencia == null -> "Elige qué problema es."
            incidencia.canal != "siac" -> "Este problema no lo recibe el sistema del municipio."
            !incidencia.disponible -> "El municipio aún no habilita este tipo de reporte."
            punto == null -> "Marca la ubicación en el mapa."
            colonia == null -> "Elige la colonia."
            calle.isBlank() -> "Escribe la calle."
            else -> null
        }
}

sealed interface Fase {
    data object Capturando : Fase
    data object ProcesandoFoto : Fase
    data object FotoLista : Fase
    data object Analizando : Fase
    data object Revisando : Fase
    data object Enviando : Fase
    data class Enviado(val reporte: Reporte) : Fase
    data object GuardadoSinSenal : Fase
    data class Error(val mensaje: String) : Fase
}

class ReportarViewModel(private val c: Contenedor) : ViewModel() {
    private val _b = MutableStateFlow(Borrador())
    val borrador: StateFlow<Borrador> = _b
    private val _fase = MutableStateFlow<Fase>(Fase.Capturando)
    val fase: StateFlow<Fase> = _fase
    private val _colonias = MutableStateFlow<List<ColoniaSimple>>(emptyList())
    val colonias: StateFlow<List<ColoniaSimple>> = _colonias
    private val _incidencias = MutableStateFlow(Incidencias.lista)
    val incidencias: StateFlow<List<IncidenciaDto>> = _incidencias
    private var gps: Job? = null
    /** El GPS terminó sin ubicación (sin permiso, GPS apagado o sin señal): se ofrece marcar en el mapa. */
    private val _ubicacionFallida = MutableStateFlow(false)
    val ubicacionFallida: StateFlow<Boolean> = _ubicacionFallida
    private var reubicar: Job? = null

    /** Empieza un reporte nuevo. */
    fun nuevo() {
        _b.value = Borrador()
        _fase.value = Fase.Capturando
        _ubicacionFallida.value = false
        viewModelScope.launch {
            val ct = c.contacto()
            _b.update { it.copy(contacto = ct, enviarContacto = !ct.vacio) }
        }
        cargarCatalogos()
    }

    fun cargarCatalogos() {
        viewModelScope.launch {
            runCatching { c.repo.catalogos() }.onSuccess { cat ->
                _colonias.value = cat.colonias
                if (cat.incidencias.isNotEmpty()) _incidencias.value = cat.incidencias
            }
        }
    }

    /** Pide el GPS en cuanto se abre la cámara o el modo texto (corre en paralelo). */
    fun buscarUbicacion() {
        if (gps?.isActive == true) return
        _ubicacionFallida.value = false
        gps = viewModelScope.launch {
            val p = c.ubicador.actual()
            if (p != null) {
                if (_b.value.enElLugar) _b.update { it.copy(punto = p) }
            } else if (_b.value.punto == null) {
                // Antes la pantalla se quedaba en "Buscando tu ubicación…" para siempre.
                _ubicacionFallida.value = true
            }
        }
    }

    fun ponerEnElLugar(si: Boolean) {
        _b.update { it.copy(enElLugar = si) }
        if (si) buscarUbicacion()
    }

    fun ponerPunto(lat: Double, lng: Double) {
        _b.update { it.copy(punto = Punto(lat, lng, it.punto?.precisionM)) }
    }

    fun ponerTexto(t: String) = _b.update { it.copy(texto = t.take(600)) }

    fun procesarFoto(bmp: Bitmap, rotacion: Int) {
        val proc = c.procesador ?: return
        _fase.value = Fase.ProcesandoFoto
        viewModelScope.launch {
            try {
                val f = proc.procesar(bmp, rotacion)
                _b.update { it.copy(foto = f, capturadaEn = Instant.now().toString(), usarFoto = true) }
                _fase.value = Fase.FotoLista
                c.lector?.let { if (!f.calidad.ok) decir(f.calidad.mensaje) }
            } catch (e: Exception) {
                _fase.value = Fase.Error("No pudimos procesar la foto. Intenta de nuevo.")
            }
        }
    }

    /** Para pruebas y demo: usar una foto ya procesada. */
    fun ponerFoto(f: FotoProcesada) {
        _b.update { it.copy(foto = f, capturadaEn = Instant.now().toString()) }
        _fase.value = Fase.FotoLista
    }

    fun otraFoto() {
        _b.update { it.copy(foto = null, capturadaEn = null) }
        _fase.value = Fase.Capturando
    }

    /** "Hacerlo a mano": sin foto (o con una que no se ve), directo a la tarjeta editable. */
    fun aMano() {
        _b.update { it.copy(usarFoto = false) }
        val p = _b.value.punto
        _fase.value = Fase.Revisando
        if (p != null) reubicarAhora(p.lat, p.lng)
    }

    private fun decir(t: String) {
        viewModelScope.launch { if (c.prefs.actual().leerEnVoz) c.lector?.decir(t) }
    }

    /** Manda foto/texto + ubicación al puente. Sin señal: se guarda y se analiza al volver. */
    fun analizar() {
        val b = _b.value
        val p = b.punto ?: run {
            _fase.value = Fase.Error("Aún no tenemos tu ubicación. Activa el GPS o marca el punto en el mapa.")
            return
        }
        _fase.value = Fase.Analizando
        viewModelScope.launch {
            val fotoB64 = if (b.usarFoto) b.foto?.jpeg?.let { Base64.getEncoder().encodeToString(it) } else null
            try {
                val prop = c.repo.clasificar(
                    EntradaClasificar(fotoB64, b.texto.ifBlank { null }, p.lat, p.lng, p.precisionM, b.enElLugar, if (fotoB64 != null) b.capturadaEn else null),
                )
                aplicarPropuesta(prop)
                _fase.value = Fase.Revisando
                decir(prop.mensaje + (prop.incidencia?.let { ". ${it.nombre}" } ?: ""))
            } catch (e: SinConexion) {
                guardarSinSenal()
            } catch (e: ErrorApi) {
                if (e.codigo == "foto_vieja") _b.update { it.copy(foto = null) }
                _fase.value = Fase.Error(e.message)
            } catch (e: Exception) {
                _fase.value = Fase.Error("Algo falló. Intenta de nuevo.")
            }
        }
    }

    private fun aplicarPropuesta(prop: Propuesta) {
        val u = prop.ubicacion
        val sugeridas = u.colonias.map { ColoniaSimple(it.clave, it.nombre) }
        _b.update {
            it.copy(
                propuesta = prop,
                incidencia = prop.incidencia?.takeIf { i -> i.canal == "siac" } ?: it.incidencia,
                calle = u.calle ?: it.calle,
                numero = u.numero ?: "S/N",
                entre1 = u.entre1 ?: "",
                entre2 = u.entre2 ?: "",
                colonia = sugeridas.firstOrNull() ?: it.colonia,
                coloniasSugeridas = sugeridas,
                descripcion = it.descripcion.ifBlank { it.texto },
                usarFoto = prop.fotoAdjunta,
                calleEditada = false,
            )
        }
    }

    private suspend fun guardarSinSenal() {
        val b = _b.value
        val p = b.punto ?: return
        val id = "p_" + UUID.randomUUID().toString().take(12)
        val ruta = b.foto?.takeIf { b.usarFoto }?.let { guardarFotoLocal(c.ctx, id, it.jpeg) }
        c.base.pendientes().guardar(
            Pendiente(id, ruta, b.texto.ifBlank { null }, p.lat, p.lng, p.precisionM, b.enElLugar, b.capturadaEn, System.currentTimeMillis(), "esperando_senal"),
        )
        Programador.revisarPendientes(c.ctx)
        _fase.value = Fase.GuardadoSinSenal
        decir("Sin señal. Tu reporte quedó guardado y lo analizamos cuando vuelva el internet.")
    }

    /** Abre un reporte que se guardó sin señal y ya fue analizado. */
    fun cargarPendiente(id: String) {
        viewModelScope.launch {
            val p = c.base.pendientes().uno(id) ?: return@launch
            val prop = p.propuestaJson?.let { runCatching { JsonApp.decodeFromString(Propuesta.serializer(), it) }.getOrNull() }
            val foto = p.fotoRuta?.let { File(it) }?.takeIf { it.exists() }?.let { f ->
                val bytes = f.readBytes()
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { FotoProcesada(bytes, it, 0, 0, CalidadFoto.Resultado(CalidadFoto.Problema.NINGUNO, 128.0, 100.0)) }
            }
            val ct = c.contacto()
            _b.value = Borrador(foto = foto, capturadaEn = p.capturadaEn, texto = p.texto.orEmpty(), punto = Punto(p.lat, p.lng, p.precisionM), enElLugar = p.enElLugar, pendienteId = p.id, contacto = ct, enviarContacto = !ct.vacio)
            if (prop != null) aplicarPropuesta(prop)
            cargarCatalogos()
            _fase.value = if (prop != null) Fase.Revisando else Fase.Error("Este reporte aún espera señal para analizarse.")
        }
    }

    // ── Edición de la tarjeta
    fun elegirIncidencia(i: IncidenciaDto) = _b.update { it.copy(incidencia = i) }
    fun ponerCalle(v: String) = _b.update { it.copy(calle = v.take(120), calleEditada = true) }
    fun ponerNumero(v: String) = _b.update { it.copy(numero = v.take(20)) }
    fun ponerEntre1(v: String) = _b.update { it.copy(entre1 = v.take(120), calleEditada = true) }
    fun ponerEntre2(v: String) = _b.update { it.copy(entre2 = v.take(120), calleEditada = true) }
    fun elegirColonia(cl: ColoniaSimple) = _b.update { it.copy(colonia = cl) }
    fun ponerDescripcion(v: String) = _b.update { it.copy(descripcion = v.take(600)) }
    fun ponerEnviarContacto(v: Boolean) = _b.update { it.copy(enviarContacto = v) }
    fun ponerContacto(ct: Contacto) = _b.update { it.copy(contacto = ct) }

    /** Al mover el pin, se vuelven a calcular calle, entre calles y colonia (si no las editó a mano). */
    fun moverPin(lat: Double, lng: Double) {
        val actual = _b.value.punto
        if (actual != null && kotlin.math.abs(actual.lat - lat) < 1e-6 && kotlin.math.abs(actual.lng - lng) < 1e-6) return
        _b.update { it.copy(punto = Punto(lat, lng, null), enElLugar = if (actual == null) it.enElLugar else false) }
        reubicar?.cancel()
        reubicar = viewModelScope.launch {
            delay(450)
            reubicarAhora(lat, lng)
        }
    }

    private fun reubicarAhora(lat: Double, lng: Double) {
        viewModelScope.launch {
            val u = runCatching { c.repo.ubicar(lat, lng) }.getOrNull() ?: return@launch
            val sugeridas = u.colonias.map { ColoniaSimple(it.clave, it.nombre) }
            _b.update {
                if (it.calleEditada) it.copy(coloniasSugeridas = sugeridas.ifEmpty { it.coloniasSugeridas })
                else it.copy(
                    calle = u.calle ?: it.calle,
                    entre1 = u.entre1 ?: "",
                    entre2 = u.entre2 ?: "",
                    colonia = sugeridas.firstOrNull() ?: it.colonia,
                    coloniasSugeridas = sugeridas,
                )
            }
        }
    }

    fun mapsUrl(): String? = _b.value.punto?.let { ligaMaps(it.lat, it.lng) }

    /** Enviar al municipio. Solo se dice "enviado" cuando hay folio (o el puente lo tiene en cola). */
    fun enviar() {
        val b = _b.value
        if (b.faltante != null) {
            _fase.value = Fase.Error(b.faltante!!)
            return
        }
        val p = b.punto!!
        val inc = b.incidencia!!
        _fase.value = Fase.Enviando
        viewModelScope.launch {
            if (b.enviarContacto) c.guardarContacto(b.contacto)
            try {
                val r = c.repo.enviar(
                    NuevoReporte(
                        idempotencia = b.idempotencia,
                        borradorId = b.propuesta?.borradorId?.takeIf { !c.repo.esDemo || it.startsWith("b_demo") },
                        incidenciaId = inc.id,
                        coloniaClave = b.colonia!!.clave,
                        calle = b.calle.trim(),
                        numero = b.numero.trim().ifBlank { "S/N" },
                        entre1 = b.entre1.trim().ifBlank { null },
                        entre2 = b.entre2.trim().ifBlank { null },
                        descripcion = b.descripcion.trim().ifBlank { null },
                        lat = p.lat,
                        lng = p.lng,
                        precisionM = p.precisionM,
                        enElLugar = b.enElLugar,
                        contacto = if (b.enviarContacto && !b.contacto.vacio) b.contacto else null,
                    ),
                )
                val fotoLocal = b.foto?.takeIf { b.usarFoto }?.let { guardarFotoLocal(c.ctx, r.id, it.jpeg) }
                if (!c.repo.esDemo) c.base.recordar(r, fotoLocal)
                b.pendienteId?.let { c.base.pendientes().borrar(it) }
                _fase.value = Fase.Enviado(r)
                decir(if (r.folio != null) "Listo. Tu folio es ${r.folio.toCharArray().joinToString(" ")}." else r.estatusTexto)
            } catch (e: SinConexion) {
                // La propuesta ya existe: se guarda lista para enviar cuando haya señal.
                val id = b.pendienteId ?: ("p_" + UUID.randomUUID().toString().take(12))
                val ruta = b.foto?.takeIf { b.usarFoto }?.let { guardarFotoLocal(c.ctx, id, it.jpeg) }
                c.base.pendientes().guardar(
                    Pendiente(id, ruta, b.texto.ifBlank { null }, p.lat, p.lng, p.precisionM, b.enElLugar, b.capturadaEn, System.currentTimeMillis(), "listo_para_revisar", b.propuesta?.let { JsonApp.encodeToString(Propuesta.serializer(), it) }),
                )
                _b.update { it.copy(pendienteId = id) }
                _fase.value = Fase.Error("Sin conexión. Tu reporte quedó guardado en Mis reportes; envíalo cuando tengas señal.")
            } catch (e: ErrorApi) {
                _fase.value = Fase.Error(e.message)
            } catch (e: Exception) {
                _fase.value = Fase.Error("Algo falló al enviar. Intenta de nuevo.")
            }
        }
    }

    /** "Ya hay un reporte igual aquí": sumarse en vez de crear otro. */
    fun sumarme(reporteId: String) {
        _fase.value = Fase.Enviando
        viewModelScope.launch {
            try {
                val r = c.repo.seguir(reporteId)
                if (!c.repo.esDemo) c.base.recordar(r)
                b().pendienteId?.let { c.base.pendientes().borrar(it) }
                _fase.value = Fase.Enviado(r)
            } catch (e: Exception) {
                _fase.value = Fase.Error((e as? ErrorApi)?.message ?: "No se pudo sumar. Intenta de nuevo.")
            }
        }
    }

    private fun b() = _b.value

    /** Después de un error, volver a la pantalla correcta. */
    fun cerrarError() {
        _fase.value = when {
            _b.value.propuesta != null || _b.value.incidencia != null -> Fase.Revisando
            _b.value.foto != null -> Fase.FotoLista
            else -> Fase.Capturando
        }
    }

    fun irARevisar() {
        _fase.value = Fase.Revisando
    }

    /** "Atrás" desde la revisión: a la foto tomada (cámara) o al texto (modo sin foto). */
    fun volverAtras(esTexto: Boolean) {
        _fase.value = if (!esTexto && _b.value.foto != null) Fase.FotoLista else Fase.Capturando
    }
}
