package mx.celayareporta.app.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import mx.celayareporta.app.ui.fondo.dibujarPaloma
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta
import kotlin.math.PI
import kotlin.math.sin

/** Curvas de la app: casi todo entra con la "enfatizada" (arranca rápido y se posa suave). */
val Enfatizada = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
val Salida = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
val Estandar = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Recuerda qué elementos de una lista ya hicieron su entrada (no repetirla al volver a verlos). */
class Entradas {
    internal val vistos = HashSet<Any>()
}

@Composable
fun rememberEntradas(): Entradas = remember { Entradas() }

/**
 * Entrada escalonada: sube 24 dp y aparece. [indice] reparte el retraso (tope de 8 para
 * que una lista larga no tarde). Con "reducir movimiento" no hace nada.
 */
@Composable
fun Modifier.entrada(indice: Int = 0, entradas: Entradas? = null, clave: Any? = null, retraso: Int = 0, distancia: Dp = 24.dp): Modifier {
    val reducido = LocalAccesibilidad.current.reducirMovimiento
    val yaVisto = entradas != null && clave != null && clave in entradas.vistos
    if (reducido || yaVisto) return this
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(retraso + indice.coerceAtMost(8) * 55L)
        p.animateTo(1f, tween(520, easing = Enfatizada))
        if (entradas != null && clave != null) entradas.vistos += clave
    }
    return this.graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * distancia.toPx()
    }
}

/** Escala al presionar (resorte), para tarjetas y botones. */
@Composable
fun Modifier.presionable(interaccion: InteractionSource, escala: Float = 0.975f): Modifier {
    val reducido = LocalAccesibilidad.current.reducirMovimiento
    val presionado by interaccion.collectIsPressedAsState()
    val e by animateFloatAsState(
        if (presionado && !reducido) escala else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "presion",
    )
    return this.graphicsLayer { scaleX = e; scaleY = e }
}

/** Número que cuenta hasta su valor (rueda de dígitos al cambiar). */
@Composable
fun NumeroAnimado(valor: Int, estilo: TextStyle, color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    val reducido = LocalAccesibilidad.current.reducirMovimiento
    val inicio = remember { Animatable(if (reducido) valor.toFloat() else 0f) }
    LaunchedEffect(valor) { if (reducido) inicio.snapTo(valor.toFloat()) else inicio.animateTo(valor.toFloat(), tween(900, easing = Enfatizada)) }
    val n = inicio.value.toInt()
    AnimatedContent(
        targetState = n,
        transitionSpec = {
            if (reducido) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else (slideInVertically(tween(160)) { it / 2 } + fadeIn(tween(160))) togetherWith (slideOutVertically(tween(160)) { -it / 2 } + fadeOut(tween(120)))
        },
        modifier = modifier,
        label = "numero",
    ) { Text("$it", style = estilo, color = color) }
}

/** Brillo que recorre un elemento (esqueletos de carga y botones principales). */
@Composable
fun Modifier.brillo(color: Color = Color.White, intensidad: Float = 0.35f, ms: Int = 1500, pausa: Int = 0): Modifier {
    val reducido = LocalAccesibilidad.current.reducirMovimiento
    if (reducido) return this
    val t by rememberInfiniteTransition(label = "brillo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(ms + pausa, easing = LinearEasing)), label = "x",
    )
    return this.drawWithContent {
        drawContent()
        val avance = (t * (ms + pausa) / ms).coerceAtMost(1.2f)
        val ancho = size.width * 0.45f
        val x = -ancho + (size.width + ancho * 2) * avance
        drawRect(
            Brush.linearGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = intensidad), color.copy(alpha = 0f)), Offset(x - ancho / 2, 0f), Offset(x + ancho / 2, size.height * 0.4f)),
        )
    }
}

/** Tarjeta "fantasma" mientras carga una lista. */
@Composable
fun TarjetaFantasma(modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).graphicsLayer { alpha = 0.9f }) {
        Row(Modifier.fillMaxWidth().padding(18.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).brillo(intensidad = 0.5f).then(Modifier.fondoPlano(base)))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth(0.7f).height(16.dp).clip(RoundedCornerShape(8.dp)).fondoPlano(base).brillo(intensidad = 0.5f))
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth(0.9f).height(12.dp).clip(RoundedCornerShape(6.dp)).fondoPlano(base).brillo(intensidad = 0.5f))
                Spacer(Modifier.height(14.dp))
                Box(Modifier.width(96.dp).height(24.dp).clip(RoundedCornerShape(12.dp)).fondoPlano(base).brillo(intensidad = 0.5f))
            }
        }
    }
}

private fun Modifier.fondoPlano(c: Color) = this.drawWithContent { drawRect(c); drawContent() }

/**
 * Indicador de carga con la paloma oficial: planea (sube y baja), y debajo
 * tres puntos dorados que se encienden en ola. Reemplaza al círculo genérico.
 */
@Composable
fun PalomaCargando(texto: String? = null, modifier: Modifier = Modifier, tam: Dp = 76.dp, colorTexto: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val reducido = LocalAccesibilidad.current.reducirMovimiento
    val t by if (reducido) remember { androidx.compose.runtime.mutableFloatStateOf(0.25f) }
    else rememberInfiniteTransition(label = "paloma").animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "t")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(tam, tam * 0.8f)) {
            val ola = sin(t * 2 * PI).toFloat()
            dibujarPaloma(Offset(size.width / 2f, size.height * 0.45f + ola * size.height * 0.06f), size.width * 0.86f, grados = ola * 4f)
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                val fase = ((t - i * 0.18f) % 1f + 1f) % 1f
                val a = if (reducido) 0.6f else 0.25f + 0.75f * sin(fase * PI).toFloat().coerceAtLeast(0f)
                Box(Modifier.size(7.dp).graphicsLayer { alpha = a; scaleX = 0.7f + a * 0.3f; scaleY = 0.7f + a * 0.3f }.clip(RoundedCornerShape(50)).fondoPlano(Paleta.Dorado))
            }
        }
        if (texto != null) Text(texto, style = MaterialTheme.typography.bodyLarge, color = colorTexto, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
    }
}
