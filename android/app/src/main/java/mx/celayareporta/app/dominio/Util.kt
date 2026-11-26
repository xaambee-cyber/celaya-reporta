package mx.celayareporta.app.dominio

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

val ZONA_CELAYA: ZoneId = ZoneId.of("America/Mexico_City")
private val ES_MX = Locale.forLanguageTag("es-MX")

/** Liga que abre el punto exacto en Google Maps (o en cualquier mapa del teléfono). */
fun ligaMaps(lat: Double, lng: Double): String =
    "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f".format(Locale.US, lat, lng)

fun distanciaM(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6_371_000.0
    val rad = Math.PI / 180
    val dLat = (lat2 - lat1) * rad
    val dLng = (lng2 - lng1) * rad
    val a = sin(dLat / 2).let { it * it } + cos(lat1 * rad) * cos(lat2 * rad) * sin(dLng / 2).let { it * it }
    return 2 * r * asin(min(1.0, sqrt(a)))
}

/** Teléfono mexicano a 10 dígitos; "" si no sirve. */
fun telefono10(s: String?): String {
    val d = s.orEmpty().filter { it.isDigit() }
    return when {
        d.length == 10 -> d
        d.length == 12 && d.startsWith("52") -> d.substring(2)
        d.length == 13 && d.startsWith("521") -> d.substring(3)
        else -> ""
    }
}

fun fechaLegible(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return runCatching {
        DateTimeFormatter.ofPattern("d 'de' MMM · HH:mm", ES_MX).format(Instant.parse(iso).atZone(ZONA_CELAYA))
    }.getOrDefault("")
}

fun haceCuanto(iso: String?, ahora: Instant = Instant.now()): String {
    if (iso.isNullOrBlank()) return ""
    val t = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
    val min = ChronoUnit.MINUTES.between(t, ahora)
    return when {
        min < 1 -> "hace un momento"
        min < 60 -> "hace $min min"
        min < 60 * 24 -> "hace ${min / 60} h"
        min < 60 * 24 * 2 -> "ayer"
        else -> "hace ${min / (60 * 24)} días"
    }
}

/** "día 2 de ~5" para la barra del plazo. */
data class AvancePlazo(val dia: Int, val de: Int, val fraccion: Float, val vencido: Boolean)

fun avancePlazo(creadoIso: String?, plazoDias: Int?, ahora: Instant = Instant.now()): AvancePlazo? {
    if (creadoIso == null || plazoDias == null || plazoDias <= 0) return null
    val t = runCatching { Instant.parse(creadoIso) }.getOrNull() ?: return null
    val dias = ChronoUnit.HOURS.between(t, ahora) / 24.0
    val dia = (dias.toInt() + 1).coerceAtLeast(1)
    return AvancePlazo(dia, plazoDias, (dias / plazoDias).toFloat().coerceIn(0f, 1f), dias > plazoDias)
}

fun textoPlazo(dias: Int?): String = when {
    dias == null -> "Plazo por confirmar"
    dias == 1 -> "Se atiende en ~1 día"
    else -> "Se atiende en ~$dias días"
}

/** Domicilio corto: "Calle X, entre A y B, Col. C". */
fun domicilio(calle: String?, entre1: String?, entre2: String?, colonia: String?): String =
    listOfNotNull(
        calle?.takeIf { it.isNotBlank() },
        when {
            !entre1.isNullOrBlank() && !entre2.isNullOrBlank() -> "entre $entre1 y $entre2"
            !entre1.isNullOrBlank() -> "esq. $entre1"
            else -> null
        },
        colonia?.takeIf { it.isNotBlank() }?.let { "Col. ${it.lowercase(ES_MX).split(" ").joinToString(" ") { w -> w.replaceFirstChar { c -> c.titlecase(ES_MX) } }}" },
    ).joinToString(", ")
