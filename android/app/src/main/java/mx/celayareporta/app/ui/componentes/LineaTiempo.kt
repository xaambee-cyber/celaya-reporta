package mx.celayareporta.app.ui.componentes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.datos.red.Evento
import mx.celayareporta.app.dominio.fechaLegible
import mx.celayareporta.app.ui.fondo.dibujarPaloma
import mx.celayareporta.app.ui.fondo.rememberPulso
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta
import kotlin.math.floor

private data class Paso(val titulo: String, val estatus: Int)

/**
 * Seguimiento con la paloma oficial: baja por la línea hasta el paso en el que va tu
 * reporte (Recibido → En proceso → Resuelto), encendiendo cada paso al pasar, y ahí se
 * queda. Debajo de cada paso, lo que escribió la cuadrilla.
 */
@Composable
fun LineaTiempo(estatus: Int?, eventos: List<Evento>, modifier: Modifier = Modifier) {
    val acc = LocalAccesibilidad.current
    val pasos = if (estatus == 4) listOf(Paso("Recibido", 1), Paso("No procede", 4)) else listOf(Paso("Recibido", 1), Paso("En proceso", 2), Paso("Resuelto", 3))
    val actual = estatus ?: 0
    val indiceActual = pasos.indexOfLast { actual >= it.estatus || (estatus == 4 && it.estatus == 4) }.coerceAtLeast(0)
    val terminado = estatus == 3 || estatus == 4

    val prog = remember { Animatable(if (acc.reducirMovimiento) indiceActual.toFloat() else 0f) }
    LaunchedEffect(indiceActual) {
        prog.animateTo(indiceActual.toFloat(), tween(450 + 650 * indiceActual, delayMillis = 300, easing = Enfatizada))
    }
    val pulso by rememberPulso(2200)
    val centros = remember { mutableStateMapOf<Int, Float>() }
    val desfasePunto = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.toPx() }

    val pista = MaterialTheme.colorScheme.outlineVariant
    val vacio = MaterialTheme.colorScheme.outline
    val superficie = MaterialTheme.colorScheme.surface
    val colores = pasos.map { colorPaso(it.estatus) }

    Column(
        modifier.fillMaxWidth().drawBehind {
            if (centros.size < pasos.size) return@drawBehind
            val x = 22.dp.toPx()
            val ys = pasos.indices.map { centros[it]!! }
            val p = prog.value
            val yPaloma = yEn(ys, p)
            // Pista y avance
            drawLine(pista, Offset(x, ys.first()), Offset(x, ys.last()), 3.dp.toPx(), StrokeCap.Round)
            if (yPaloma > ys.first()) {
                drawLine(
                    Brush.verticalGradient(colores.take(indiceActual + 1).let { if (it.size < 2) it + it else it }, ys.first(), ys[indiceActual].coerceAtLeast(ys.first() + 1f)),
                    Offset(x, ys.first()), Offset(x, yPaloma), 4.dp.toPx(), StrokeCap.Round,
                )
            }
            // Puntos: se encienden al pasar la paloma y dibujan su palomita.
            pasos.indices.forEach { i ->
                val c = Offset(x, ys[i])
                val enc = ((p - i + 0.35f) / 0.35f).coerceIn(0f, 1f)
                val r = 10.dp.toPx()
                if (enc <= 0f) {
                    drawCircle(superficie, r, c)
                    drawCircle(vacio, r, c, style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                } else {
                    drawCircle(superficie, r, c)
                    drawCircle(colores[i], r * (0.6f + 0.4f * enc), c, alpha = enc)
                    val trazo = ((p - i - 0.05f) / 0.45f).coerceIn(0f, 1f)
                    if (i < indiceActual || (terminado && i == indiceActual)) palomita(c, r * 0.55f, trazo)
                }
            }
            // La paloma, sobre su círculo del color del paso en el que va.
            val i0 = floor(p).toInt().coerceIn(0, pasos.lastIndex)
            val i1 = (i0 + 1).coerceAtMost(pasos.lastIndex)
            val color = lerp(colores[i0], colores[i1], p - i0)
            val centro = Offset(x, yPaloma)
            val rp = 17.dp.toPx()
            if (!terminado) {
                drawCircle(color, rp * (1f + pulso * 0.9f), centro, alpha = (1f - pulso) * 0.35f)
            }
            drawCircle(color, rp, centro)
            drawCircle(Color.White, rp, centro, alpha = 0.18f, style = Stroke(2.dp.toPx()))
            dibujarPaloma(centro + Offset(0f, 1.dp.toPx()), rp * 1.45f, colorAve = Color.White, colorRama = Color.White)
        },
    ) {
        pasos.forEachIndexed { i, paso ->
            val evento = eventos.lastOrNull { it.estatus == paso.estatus }
            val hecho = i <= indiceActual
            Row(
                Modifier.fillMaxWidth().heightIn(min = if (i == pasos.lastIndex) 52.dp else 74.dp)
                    .onGloballyPositioned { centros[i] = it.positionInParent().y + desfasePunto }
                    .semantics(mergeDescendants = true) {},
            ) {
                Spacer(Modifier.size(width = 52.dp, height = 1.dp))
                Column(
                    Modifier.padding(top = 4.dp, bottom = 14.dp).graphicsLayer {
                        alpha = if (hecho) 0.45f + 0.55f * ((prog.value - i + 0.6f) / 0.6f).coerceIn(0f, 1f) else 1f
                    },
                ) {
                    Text(
                        paso.titulo + if (i == indiceActual && !terminado) "  ·  aquí va" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (hecho) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    when {
                        evento != null -> Text(fechaLegible(evento.fecha), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        !hecho -> Text("Pendiente", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    evento?.observaciones?.takeIf { it.isNotBlank() }?.let {
                        Spacer(Modifier.size(8.dp))
                        Box(
                            Modifier.graphicsLayer {
                                val a = ((prog.value - i + 0.3f) / 0.3f).coerceIn(0f, 1f)
                                alpha = a
                                translationY = (1f - a) * 10.dp.toPx()
                            }.clip(RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp))
                                .background(colorPaso(paso.estatus).copy(alpha = 0.14f)).padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text("“$it”", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        }
                    }
                }
            }
        }
    }
}

private fun yEn(ys: List<Float>, p: Float): Float {
    val i0 = floor(p).toInt().coerceIn(0, ys.lastIndex)
    val i1 = (i0 + 1).coerceAtMost(ys.lastIndex)
    return ys[i0] + (ys[i1] - ys[i0]) * (p - i0)
}

/** Palomita (check) que se dibuja de izquierda a derecha según [avance]. */
private fun DrawScope.palomita(c: Offset, r: Float, avance: Float) {
    if (avance <= 0f) return
    val path = Path().apply {
        moveTo(c.x - r * 0.75f, c.y + r * 0.02f)
        lineTo(c.x - r * 0.18f, c.y + r * 0.6f)
        lineTo(c.x + r * 0.85f, c.y - r * 0.55f)
    }
    val medida = PathMeasure().apply { setPath(path, false) }
    val parcial = Path()
    medida.getSegment(0f, medida.length * avance, parcial, true)
    drawPath(parcial, Color.White, style = Stroke(r * 0.42f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
fun colorPaso(estatus: Int): Color = when (estatus) {
    1 -> Paleta.Pizarra
    2 -> Paleta.Dorado
    3 -> Paleta.Olivo
    else -> Paleta.Gris
}

/** Historial completo (incluye los eventos de la app: enviado, vecinos sumados…). */
@Composable
fun Historial(eventos: List<Evento>) {
    val entradas = rememberEntradas()
    Column(Modifier.fillMaxWidth()) {
        eventos.asReversed().forEachIndexed { i, e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).entrada(i, entradas, e.fecha + e.texto, retraso = 400)) {
                Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(e.estatus?.let { colorPaso(it) } ?: Paleta.Guinda500))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(e.texto, style = MaterialTheme.typography.bodyMedium)
                    Text(fechaLegible(e.fecha), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
