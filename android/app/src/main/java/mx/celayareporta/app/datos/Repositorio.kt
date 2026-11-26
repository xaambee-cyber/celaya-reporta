package mx.celayareporta.app.datos

import android.content.Context
import mx.celayareporta.app.datos.local.BaseLocal
import mx.celayareporta.app.datos.local.ReporteLocal
import mx.celayareporta.app.datos.red.ApiCliente
import mx.celayareporta.app.datos.red.Catalogos
import mx.celayareporta.app.datos.red.CercanoMapa
import mx.celayareporta.app.datos.red.Encuesta
import mx.celayareporta.app.datos.red.EntradaClasificar
import mx.celayareporta.app.datos.red.JsonApp
import mx.celayareporta.app.datos.red.ListaBusqueda
import mx.celayareporta.app.datos.red.ListaCercanos
import mx.celayareporta.app.datos.red.ListaReportes
import mx.celayareporta.app.datos.red.NuevoReporte
import mx.celayareporta.app.datos.red.Propuesta
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.datos.red.ResultadoBusqueda
import mx.celayareporta.app.datos.red.Ubicado
import java.io.File
import java.net.URLEncoder

/** Todo lo que la app le pide al puente. Hay una versión real y una de demostración. */
interface Repositorio {
    val esDemo: Boolean
    suspend fun clasificar(e: EntradaClasificar): Propuesta
    suspend fun enviar(r: NuevoReporte): Reporte
    suspend fun misReportes(): List<Reporte>
    suspend fun reporte(id: String): Reporte
    suspend fun seguir(id: String): Reporte
    suspend fun encuesta(id: String, e: Encuesta)
    suspend fun catalogos(): Catalogos
    suspend fun ubicar(lat: Double, lng: Double): Ubicado
    suspend fun buscar(q: String): List<ResultadoBusqueda>
    suspend fun cercanos(lat: Double, lng: Double): List<CercanoMapa>
    suspend fun borrarMisDatos()
}

class RepositorioRemoto(private val api: ApiCliente, private val ctx: Context) : Repositorio {
    override val esDemo = false
    private val archivoCatalogos = File(ctx.filesDir, "catalogos.json")
    @Volatile private var catalogosMemoria: Catalogos? = null

    override suspend fun clasificar(e: EntradaClasificar): Propuesta =
        api.post("/v1/clasificar", e, EntradaClasificar.serializer(), Propuesta.serializer())

    override suspend fun enviar(r: NuevoReporte): Reporte =
        api.post("/v1/reportes", r, NuevoReporte.serializer(), Reporte.serializer())

    override suspend fun misReportes(): List<Reporte> = api.get("/v1/reportes", ListaReportes.serializer()).reportes

    override suspend fun reporte(id: String): Reporte = api.get("/v1/reportes/${enc(id)}", Reporte.serializer())

    override suspend fun seguir(id: String): Reporte = api.postVacio("/v1/reportes/${enc(id)}/seguir", Reporte.serializer())

    override suspend fun encuesta(id: String, e: Encuesta) {
        api.post("/v1/reportes/${enc(id)}/encuesta", e, Encuesta.serializer(), kotlinx.serialization.json.JsonObject.serializer())
    }

    /** Catálogos: memoria → servidor → copia guardada (para elegir colonia sin internet). */
    override suspend fun catalogos(): Catalogos {
        catalogosMemoria?.let { return it }
        return try {
            api.get("/v1/catalogos", Catalogos.serializer()).also {
                catalogosMemoria = it
                archivoCatalogos.writeText(JsonApp.encodeToString(Catalogos.serializer(), it))
            }
        } catch (e: Exception) {
            if (archivoCatalogos.exists()) JsonApp.decodeFromString(Catalogos.serializer(), archivoCatalogos.readText()).also { catalogosMemoria = it }
            else throw e
        }
    }

    override suspend fun ubicar(lat: Double, lng: Double): Ubicado = api.get("/v1/geo/ubicar?lat=$lat&lng=$lng", Ubicado.serializer())

    override suspend fun buscar(q: String): List<ResultadoBusqueda> = api.get("/v1/geo/buscar?q=${enc(q)}", ListaBusqueda.serializer()).resultados

    override suspend fun cercanos(lat: Double, lng: Double): List<CercanoMapa> = api.get("/v1/cercanos?lat=$lat&lng=$lng", ListaCercanos.serializer()).cercanos

    override suspend fun borrarMisDatos() {
        api.delete("/v1/dispositivos/yo")
        api.olvidarSesion()
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

/** Guarda en el teléfono la última versión de cada reporte para verlo sin internet. */
suspend fun BaseLocal.recordar(r: Reporte, fotoLocal: String? = null) {
    val previo = reportes().uno(r.id)
    reportes().guardar(
        ReporteLocal(
            id = r.id,
            json = JsonApp.encodeToString(Reporte.serializer(), r),
            estatus = r.estatus,
            eventos = r.eventos.size,
            actualizado = System.currentTimeMillis(),
            fotoLocal = fotoLocal ?: previo?.fotoLocal,
        ),
    )
}

fun ReporteLocal.reporte(): Reporte = JsonApp.decodeFromString(Reporte.serializer(), json)
