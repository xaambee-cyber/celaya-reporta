package mx.celayareporta.app.ui.guia

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import kotlin.math.roundToInt

/** Guía ACTIVA dentro de la app: oscurece la pantalla y señala cada botón con una explicación. */
class GuiaEstado {
    val objetivos = mutableStateMapOf<String, Rect>()
}

val LocalGuia = staticCompositionLocalOf<GuiaEstado?> { null }

/** Marca un elemento para que la guía lo pueda señalar. */
fun Modifier.objetivoGuia(id: String): Modifier = composed {
    val g = LocalGuia.current
    if (g == null) this else this.onGloballyPositioned { g.objetivos[id] = it.boundsInRoot() }
}

data class PasoGuia(val id: String, val titulo: String, val texto: String)

@Composable
fun CapaGuia(pasos: List<PasoGuia>, estado: GuiaEstado, alTerminar: () -> Unit) {
    var i by remember { mutableIntStateOf(0) }
    val paso = pasos.getOrNull(i)
    val acc = LocalAccesibilidad.current
    LaunchedEffect(i) { paso?.let { acc.decir("${it.titulo}. ${it.texto}") } }
    if (paso == null) {
        LaunchedEffect(Unit) { alTerminar() }
        return
    }
    val objetivo = estado.objetivos[paso.id]
    val aparicion by animateFloatAsState(1f, tween(if (acc.reducirMovimiento) 0 else 300), label = "guia")
    val siguiente: () -> Unit = {
        if (i < pasos.lastIndex) i++ else alTerminar()
    }
    val margen = with(LocalDensity.current) { 10.dp.toPx() }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, indication = null) { siguiente() },
    ) {
        val altoPx = with(LocalDensity.current) { maxHeight.toPx() }
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(Color.Black.copy(alpha = 0.74f * aparicion))
            if (objetivo != null) {
                val r = objetivo.inflate(margen)
                drawRoundRect(Color.Transparent, topLeft = r.topLeft, size = r.size, cornerRadius = CornerRadius(28f, 28f), blendMode = BlendMode.Clear)
                drawRoundRect(Color(0xFFE2C68A), topLeft = r.topLeft, size = r.size, cornerRadius = CornerRadius(28f, 28f), style = Stroke(width = 5f))
            }
        }
        val arriba = objetivo != null && objetivo.center.y > altoPx * 0.55f
        val y = when {
            objetivo == null -> (altoPx * 0.35f)
            arriba -> objetivo.top - margen - with(LocalDensity.current) { 210.dp.toPx() }
            else -> objetivo.bottom + margen * 2
        }.coerceAtLeast(with(LocalDensity.current) { 40.dp.toPx() })
        Surface(
            modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().offset { IntOffset(0, y.roundToInt()) }
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Paso ${i + 1} de ${pasos.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.size(4.dp))
                Text(paso.titulo, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.size(6.dp))
                Text(paso.texto, style = MaterialTheme.typography.bodyLarge)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = alTerminar) { Text("Saltar guía") }
                    TextButton(onClick = siguiente) { Text(if (i < pasos.lastIndex) "Siguiente" else "¡Entendido!") }
                }
            }
        }
    }
}
