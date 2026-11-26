package mx.celayareporta.app.datos

import kotlinx.coroutines.delay
import mx.celayareporta.app.datos.red.Catalogos
import mx.celayareporta.app.datos.red.CercanoMapa
import mx.celayareporta.app.datos.red.ColoniaCandidata
import mx.celayareporta.app.datos.red.ColoniaSimple
import mx.celayareporta.app.datos.red.Encuesta
import mx.celayareporta.app.datos.red.EntradaClasificar
import mx.celayareporta.app.datos.red.Evento
import mx.celayareporta.app.datos.red.InfoIa
import mx.celayareporta.app.datos.red.NuevoReporte
import mx.celayareporta.app.datos.red.Propuesta
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.datos.red.ResultadoBusqueda
import mx.celayareporta.app.datos.red.UbicacionPropuesta
import mx.celayareporta.app.datos.red.UbicacionReporte
import mx.celayareporta.app.datos.red.Ubicado
import mx.celayareporta.app.dominio.Incidencias
import mx.celayareporta.app.dominio.ligaMaps
import java.time.Instant
import java.util.UUID

/**
 * Modo demostración: la app completa SIN servidor (para presentar sin internet y
 * para las capturas automáticas). Clasifica por palabras, como la IA simulada del
 * puente, y los reportes avanzan solos: Recibido → En proceso (1 min) → Resuelto (3 min).
 */
class RepositorioDemo(private val retraso: Long = 600) : Repositorio {
    override val esDemo = true
    private val reportes = linkedMapOf<String, Pair<Reporte, Long>>()
    private var folio = 49300

    val colonias = listOf(
        ColoniaSimple(2, "ZONA CENTRO"), ColoniaSimple(3, "ALAMEDA"), ColoniaSimple(47, "10 DE ABRIL"),
        ColoniaSimple(26, "CD. INDUSTRIAL CELAYA"), ColoniaSimple(103, "ARBOLEDAS"), ColoniaSimple(131, "ALAMOS"),
        ColoniaSimple(42, "ALFREDO V. BONFIL"), ColoniaSimple(65, "AMERICAS DEL BAJIO"), ColoniaSimple(216, "ALAMO COUNTRY CLUB"),
        ColoniaSimple(75, "1RA. FRACCION DE CRESPO"), ColoniaSimple(24, "AMPLIACION EMILIANO ZAPATA"), ColoniaSimple(152, "ARBOLEDA DEL PEDREGAL"),
    )

    private val reglas = listOf(
        Regex("fuga|sin agua|drenaje|coladera", RegexOption.IGNORE_CASE) to "agua_fuga_o_falta",
        Regex("incendio|fuego|herid|chispa|gas", RegexOption.IGNORE_CASE) to "emergencia",
        Regex("se fue la luz|transformador", RegexOption.IGNORE_CASE) to "sin_luz_domicilio",
        Regex("lámpara|lampara|luminaria|oscur", RegexOption.IGNORE_CASE) to "lampara_apagada",
        Regex("bache|hoyo|hundi", RegexOption.IGNORE_CASE) to "bache",
        Regex("árbol|arbol|rama", RegexOption.IGNORE_CASE) to "arbol_riesgo",
        Regex("no pas[oó].*(cami[oó]n|basura)", RegexOption.IGNORE_CASE) to "no_paso_camion",
        Regex("basura|escombro|cascajo", RegexOption.IGNORE_CASE) to "basura_via_publica",
        Regex("perro|gato|animal", RegexOption.IGNORE_CASE) to "animal_muerto",
    )

    override suspend fun clasificar(e: EntradaClasificar): Propuesta {
        delay(retraso)
        val id = reglas.firstOrNull { it.first.containsMatchIn(e.texto.orEmpty()) }?.second
        val inc = Incidencias.porId(id)
        val externo = inc != null && inc.canal != "siac"
        val tipo = when {
            externo -> "externo"
            inc != null -> "propuesta"
            else -> "pregunta"
        }
        val ub = ubicarLocal(e.lat, e.lng)
        return Propuesta(
            borradorId = "b_demo_${UUID.randomUUID()}",
            tipo = tipo,
            mensaje = when (tipo) {
                "propuesta" -> "Listo. Revisa y envía."
                "externo" -> when (inc?.canal) {
                    "jumapa" -> "Esto lo atiende JUMAPA (agua y drenaje). Te mostramos cómo reportarlo."
                    "cfe" -> "La luz de tu casa la atiende CFE. Te mostramos cómo reportarlo."
                    else -> "Si hay riesgo para alguien, llama al 911 ahora."
                }
                else -> "¿Cuál de estas es?"
            },
            incidencia = if (tipo == "pregunta") null else inc,
            alternativas = if (tipo == "pregunta") listOf("lampara_apagada", "bache", "basura_via_publica").mapNotNull { Incidencias.porId(it) } else emptyList(),
            confianza = if (inc != null) 0.94 else 0.5,
            urgencia = "media",
            prioridad = if (id == "arbol_riesgo") "alta" else "media",
            riesgos = if (id == "lampara_apagada") listOf("de_noche_sin_luz") else emptyList(),
            motivo = if (inc != null) "Poste con la lámpara apagada en una calle sin otra luz" else "No se distingue el problema",
            resumenCuadrilla = inc?.nombre ?: "Reporte ciudadano",
            guia = when (inc?.canal) { "jumapa" -> "jumapa"; "cfe" -> "cfe"; "emergencia" -> "911"; else -> null },
            alertaEmergencia = id == "emergencia",
            requiereConfirmacion = tipo != "propuesta",
            fotoAdjunta = e.foto != null,
            ubicacion = UbicacionPropuesta(e.lat, e.lng, e.precisionM, ub.calle, "S/N", ub.entre1, ub.entre2, ub.colonias, ligaMaps(e.lat, e.lng)),
            cercanos = emptyList(),
            ia = InfoIa("demo", "palabras-clave", retraso, degradada = false, simulada = true),
        )
    }

    override suspend fun enviar(r: NuevoReporte): Reporte {
        delay(retraso)
        val inc = Incidencias.porId(r.incidenciaId)
        val ahora = Instant.now().toString()
        val f = (folio++).toString()
        val rep = Reporte(
            id = "r_demo_${UUID.randomUUID()}",
            folio = f,
            estado = "enviado",
            estatus = 1,
            estatusTexto = "Recibido",
            incidencia = inc,
            prioridad = "media",
            plazoDias = inc?.plazoDias,
            ubicacion = UbicacionReporte(r.lat, r.lng, r.calle, r.numero, r.entre1, r.entre2, r.coloniaClave, colonias.firstOrNull { it.clave == r.coloniaClave }?.nombre, ligaMaps(r.lat, r.lng)),
            descripcion = r.descripcion,
            creado = ahora,
            actualizado = ahora,
            eventos = listOf(Evento("app", null, "Enviado desde la app", fecha = ahora), Evento("siac", 1, "Recibido por el municipio · folio $f", fecha = ahora)),
        )
        reportes[rep.id] = rep to System.currentTimeMillis()
        return rep
    }

    private fun avanzar(id: String): Reporte {
        val (r, t) = reportes[id] ?: error("no existe")
        val edad = System.currentTimeMillis() - t
        val eventos = r.eventos.toMutableList()
        var estatus = 1
        if (edad > 60_000) {
            estatus = 2
            eventos += Evento("siac", 2, "En proceso", "CUADRILLA ASIGNADA", Instant.ofEpochMilli(t + 60_000).toString())
        }
        if (edad > 180_000) {
            estatus = 3
            eventos += Evento("siac", 3, "Resuelto", "SE ATENDIÓ EL REPORTE", Instant.ofEpochMilli(t + 180_000).toString())
        }
        return r.copy(estatus = estatus, estatusTexto = listOf("", "Recibido", "En proceso", "Resuelto")[estatus], eventos = eventos, observaciones = eventos.lastOrNull()?.observaciones)
    }

    override suspend fun misReportes(): List<Reporte> = reportes.keys.reversed().map { avanzar(it) }
    override suspend fun reporte(id: String): Reporte = avanzar(id)
    override suspend fun seguir(id: String): Reporte = avanzar(id).copy(vecinosSumados = 1)
    override suspend fun encuesta(id: String, e: Encuesta) {
        reportes[id]?.let { (r, t) -> reportes[id] = r.copy(encuestaRespondida = true) to t }
    }

    override suspend fun catalogos(): Catalogos = Catalogos("demo", Incidencias.lista, colonias)

    private fun ubicarLocal(lat: Double, lng: Double) = Ubicado(
        lat, lng, "Portal Independencia", "S/N", "Calle Hidalgo", "Calle Manuel Doblado",
        listOf(ColoniaCandidata(2, "ZONA CENTRO", 0.93), ColoniaCandidata(3, "ALAMEDA", 0.79), ColoniaCandidata(47, "10 DE ABRIL", 0.6)),
        6, ligaMaps(lat, lng),
    )

    override suspend fun ubicar(lat: Double, lng: Double): Ubicado = ubicarLocal(lat, lng)

    override suspend fun buscar(q: String): List<ResultadoBusqueda> =
        listOf(ResultadoBusqueda("Avenida Irrigación", "calle", 20.5405, -100.8165), ResultadoBusqueda("Eje Manuel J. Clouthier", "calle", 20.5301, -100.7902))
            .filter { it.nombre.contains(q, ignoreCase = true) }

    override suspend fun cercanos(lat: Double, lng: Double): List<CercanoMapa> = listOf(
        CercanoMapa("r_demo_vecino", "49288", Incidencias.porId("bache"), 2, 120, lat + 0.001, lng, Instant.now().minusSeconds(86_400).toString()),
        CercanoMapa("r_demo_vecino2", "49291", Incidencias.porId("lampara_apagada"), 1, 260, lat, lng + 0.002, Instant.now().minusSeconds(7_200).toString()),
    )

    override suspend fun borrarMisDatos() {
        reportes.clear()
    }

    /** Para las capturas: un reporte ya avanzado. */
    fun sembrar(r: Reporte, haceMs: Long) {
        reportes[r.id] = r to (System.currentTimeMillis() - haceMs)
    }
}
