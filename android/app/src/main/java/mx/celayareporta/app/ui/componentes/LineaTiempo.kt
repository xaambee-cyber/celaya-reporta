package mx.celayareporta.app.ui.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.datos.red.Evento
import mx.celayareporta.app.dominio.fechaLegible
import mx.celayareporta.app.ui.tema.Paleta

private data class Paso(val titulo: String, val estatus: Int)

/**
 * Seguimiento: los 3 pasos fijos (Recibido → En proceso → Resuelto) y debajo el
 * historial real con lo que escribió la cuadrilla.
 */
@Composable
fun LineaTiempo(estatus: Int?, eventos: List<Evento>, modifier: Modifier = Modifier) {
    val pasos = if (estatus == 4) listOf(Paso("Recibido", 1), Paso("No procede", 4)) else listOf(Paso("Recibido", 1), Paso("En proceso", 2), Paso("Resuelto", 3))
    val actual = estatus ?: 0
    Column(modifier.fillMaxWidth()) {
        pasos.forEachIndexed { i, p ->
            val hecho = actual >= p.estatus || (estatus == 4 && p.estatus == 4)
            val evento = eventos.lastOrNull { it.estatus == p.estatus }
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) {}) {
                Box(Modifier.width(28.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    val color = colorPaso(p.estatus)
                    if (i < pasos.lastIndex) {
                        val linea = if (actual > p.estatus) color else MaterialTheme.colorScheme.outlineVariant
                        Canvas(Modifier.width(3.dp).height(64.dp).padding(top = 22.dp)) {
                            drawLine(linea, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), strokeWidth = size.width)
                        }
                    }
                    Box(
                        Modifier.padding(top = 2.dp).size(20.dp).clip(CircleShape)
                            .background(if (hecho) color else Color.Transparent)
                            .border(2.dp, if (hecho) color else MaterialTheme.colorScheme.outline, CircleShape),
                    )
                }
                Column(Modifier.padding(start = 12.dp, bottom = 12.dp)) {
                    Text(p.titulo, style = MaterialTheme.typography.titleMedium, color = if (hecho) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    when {
                        evento != null -> Text(fechaLegible(evento.fecha), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        !hecho -> Text("Pendiente", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    evento?.observaciones?.takeIf { it.isNotBlank() }?.let {
                        Spacer(Modifier.size(6.dp))
                        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text("“$it”", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun colorPaso(estatus: Int): Color = when (estatus) {
    1 -> Paleta.Pizarra
    2 -> Paleta.Dorado
    3 -> Paleta.Olivo
    else -> Paleta.Gris
}

/** Historial completo (incluye los eventos de la app: enviado, vecinos sumados…). */
@Composable
fun Historial(eventos: List<Evento>) {
    Column(Modifier.fillMaxWidth()) {
        eventos.asReversed().forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Box(Modifier.padding(top = 7.dp).size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(e.texto, style = MaterialTheme.typography.bodyMedium)
                    Text(fechaLegible(e.fecha), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
