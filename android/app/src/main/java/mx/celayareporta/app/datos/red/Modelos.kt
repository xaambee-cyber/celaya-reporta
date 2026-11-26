package mx.celayareporta.app.datos.red

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Mismo formato que el contrato del puente (contrato/openapi.yaml). */
val JsonApp = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
}

@Serializable
data class RespuestaRegistro(val dispositivoId: String, val token: String, val expira: String)

@Serializable
data class AltaDispositivo(val llavePublica: String, val plataforma: String = "android", val modelo: String? = null, val versionApp: String? = null)

@Serializable
data class IncidenciaDto(
    val id: String,
    val nombre: String,
    val grupo: String,
    val canal: String = "siac",
    val areaClave: Int? = null,
    val area: String? = null,
    val servicioClave: Int? = null,
    val servicio: String? = null,
    val plazoDias: Int? = null,
    val porConfirmar: Boolean = false,
    val disponible: Boolean = true,
)

@Serializable
data class ColoniaCandidata(val clave: Int, val nombre: String, val puntaje: Double = 0.0)

@Serializable
data class UbicacionPropuesta(
    val lat: Double,
    val lng: Double,
    val precisionM: Double? = null,
    val calle: String? = null,
    val numero: String? = null,
    val entre1: String? = null,
    val entre2: String? = null,
    val colonias: List<ColoniaCandidata> = emptyList(),
    val mapsUrl: String,
)

@Serializable
data class Cercano(val reporteId: String, val folio: String? = null, val distanciaM: Int, val estatus: Int? = null, val incidencia: String)

@Serializable
data class InfoIa(val proveedor: String, val modelo: String, val latenciaMs: Long = 0, val degradada: Boolean = false, val simulada: Boolean = false)

/** Lo que propone la IA. `tipo`: propuesta | pregunta | foto_ilegible | foto_dudosa | externo | no_incidencia */
@Serializable
data class Propuesta(
    val borradorId: String,
    val tipo: String,
    val mensaje: String,
    val incidencia: IncidenciaDto? = null,
    val alternativas: List<IncidenciaDto> = emptyList(),
    val confianza: Double = 0.0,
    val urgencia: String = "media",
    val prioridad: String = "media",
    val riesgos: List<String> = emptyList(),
    val motivo: String = "",
    val resumenCuadrilla: String = "",
    val guia: String? = null,
    val alertaEmergencia: Boolean = false,
    val requiereConfirmacion: Boolean = false,
    val fotoAdjunta: Boolean = false,
    val ubicacion: UbicacionPropuesta,
    val cercanos: List<Cercano> = emptyList(),
    val ia: InfoIa,
)

@Serializable
data class EntradaClasificar(
    val foto: String? = null,
    val texto: String? = null,
    val lat: Double,
    val lng: Double,
    val precisionM: Double? = null,
    val enElLugar: Boolean,
    val capturadaEn: String? = null,
    val diferida: Boolean? = null,
)

@Serializable
data class Contacto(val nombre: String? = null, val domicilio: String? = null, val telefono: String? = null, val correo: String? = null) {
    val vacio: Boolean get() = listOf(nombre, domicilio, telefono, correo).all { it.isNullOrBlank() }
}

@Serializable
data class NuevoReporte(
    val idempotencia: String,
    val borradorId: String? = null,
    val incidenciaId: String,
    val coloniaClave: Int,
    val calle: String,
    val numero: String? = null,
    val entre1: String? = null,
    val entre2: String? = null,
    val descripcion: String? = null,
    val lat: Double,
    val lng: Double,
    val precisionM: Double? = null,
    val enElLugar: Boolean,
    val contacto: Contacto? = null,
)

@Serializable
data class UbicacionReporte(
    val lat: Double,
    val lng: Double,
    val calle: String? = null,
    val numero: String? = null,
    val entre1: String? = null,
    val entre2: String? = null,
    val coloniaClave: Int? = null,
    val colonia: String? = null,
    val mapsUrl: String,
)

@Serializable
data class Evento(val origen: String, val estatus: Int? = null, val texto: String, val observaciones: String? = null, val fecha: String? = null)

@Serializable
data class Reporte(
    val id: String,
    val folio: String? = null,
    val estado: String,
    val estatus: Int? = null,
    val estatusTexto: String,
    val observaciones: String? = null,
    val incidencia: IncidenciaDto? = null,
    val prioridad: String = "media",
    val plazoDias: Int? = null,
    val venceEstimado: String? = null,
    val vencido: Boolean = false,
    val ubicacion: UbicacionReporte,
    val descripcion: String? = null,
    val confianzaIa: Double? = null,
    val soyDueno: Boolean = true,
    val vecinosSumados: Int = 0,
    val fotoUrl: String? = null,
    val paginaPublica: String? = null,
    val encuestaRespondida: Boolean = false,
    val creado: String? = null,
    val actualizado: String? = null,
    val eventos: List<Evento> = emptyList(),
)

@Serializable
data class ListaReportes(val reportes: List<Reporte>)

@Serializable
data class ColoniaSimple(val clave: Int, val nombre: String)

@Serializable
data class Catalogos(val version: String, val incidencias: List<IncidenciaDto>, val colonias: List<ColoniaSimple>)

@Serializable
data class Ubicado(
    val lat: Double,
    val lng: Double,
    val calle: String? = null,
    val numero: String? = null,
    val entre1: String? = null,
    val entre2: String? = null,
    val colonias: List<ColoniaCandidata> = emptyList(),
    val distanciaCalleM: Int? = null,
    val mapsUrl: String,
)

@Serializable
data class ResultadoBusqueda(val nombre: String, val tipo: String, val lat: Double, val lng: Double)

@Serializable
data class ListaBusqueda(val resultados: List<ResultadoBusqueda>)

@Serializable
data class CercanoMapa(
    val reporteId: String,
    val folio: String? = null,
    val incidencia: IncidenciaDto? = null,
    val estatus: Int? = null,
    val distanciaM: Int,
    val lat: Double,
    val lng: Double,
    val creado: String,
    val loSigo: Boolean = false,
)

@Serializable
data class ListaCercanos(val cercanos: List<CercanoMapa>)

@Serializable
data class Encuesta(val rapidez: String, val calidad: String, val atencion: String)

@Serializable
data class DetalleError(val codigo: String, val mensaje: String)

@Serializable
data class CuerpoError(val error: DetalleError)
