package mx.celayareporta.app.ui.guia

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import mx.celayareporta.app.ui.componentes.sombraCalida
import mx.celayareporta.app.ui.fondo.fondoGuinda
import mx.celayareporta.app.ui.fondo.luz
import mx.celayareporta.app.ui.fondo.dibujarPaloma
import mx.celayareporta.app.ui.fondo.dibujarForma
import mx.celayareporta.app.datos.Ajustes
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.tema.LocalAccesibilidad

private data class Pagina(val icono: ImageVector, val titulo: String, val texto: String)

private val paginas = listOf(
    Pagina(Icons.Filled.CameraAlt, "Reporta con una foto", "¿Ves una lámpara apagada, un bache o basura en la calle? Toma una foto ahí mismo. No necesitas saber a qué oficina le toca."),
    Pagina(Icons.Filled.AutoAwesome, "La app llena el reporte", "Una inteligencia artificial reconoce el problema y lo manda al área correcta del municipio. Tu ubicación pone la calle y la colonia. Tú solo revisas y envías."),
    Pagina(Icons.Filled.NotificationsActive, "Sigue tu reporte", "Recibes un folio y te avisamos cuando tu reporte va en proceso y cuando se resuelve, con lo que escribió la cuadrilla."),
)

/** Bienvenida de 4 pasos. La última pantalla deja activar la accesibilidad de inmediato. */
@Composable
fun Bienvenida(ajustes: Ajustes, alCambiar: (Ajustes) -> Unit, alTerminar: () -> Unit) {
    val total = paginas.size + 1
    val estado = rememberPagerState { total }
    val alcance = rememberCoroutineScope()
    val acc = LocalAccesibilidad.current
    LaunchedEffect(estado.currentPage) {
        paginas.getOrNull(estado.currentPage)?.let { acc.decir("${it.titulo}. ${it.texto}") }
            ?: acc.decir("Hecha para todos. Puedes activar el modo fácil, leer en voz alta o alto contraste.")
    }
    mx.celayareporta.app.ui.fondo.FondoCelaya(mx.celayareporta.app.ui.fondo.Fondo.PALOMAS) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color.White).padding(6.dp)) {
                mx.celayareporta.app.ui.intro.LogoOficial(Modifier.width(118.dp))
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = alTerminar) { Text("Saltar") }
        }
        HorizontalPager(estado, Modifier.weight(1f)) { i ->
            val p = paginas.getOrNull(i)
            // Paralaje: la ilustración se desliza más que el texto.
            val desfase = { (estado.currentPage - i) + estado.currentPageOffsetFraction }
            if (p != null) PaginaInfo(p, i, desfase) else PaginaAccesibilidad(ajustes, alCambiar)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
            repeat(total) { i ->
                // El punto activo se estira con el dedo, no salta.
                val cerca = (1f - kotlin.math.abs((estado.currentPage + estado.currentPageOffsetFraction) - i)).coerceIn(0f, 1f)
                Box(
                    Modifier.padding(4.dp).height(8.dp).width(8.dp + 20.dp * cerca).clip(CircleShape)
                        .background(androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.primary, cerca)),
                )
            }
        }
        BotonPrincipal(
            texto = if (estado.currentPage < total - 1) "Siguiente" else "Empezar",
            alPulsar = { if (estado.currentPage < total - 1) alcance.launch { estado.animateScrollToPage(estado.currentPage + 1) } else alTerminar() },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            destacado = estado.currentPage == total - 1,
        )
    }
    }
}

@Composable
private fun PaginaInfo(p: Pagina, indice: Int, desfase: () -> Float) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Ilustracion(p.icono, indice, Modifier.graphicsLayer {
            translationX = desfase() * size.width * 0.45f
            val e = 1f - kotlin.math.abs(desfase()).coerceIn(0f, 1f) * 0.25f
            scaleX = e; scaleY = e
        })
        Spacer(Modifier.height(32.dp))
        Text(p.titulo, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        Text(p.texto, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PaginaAccesibilidad(a: Ajustes, alCambiar: (Ajustes) -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(84.dp).clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.primaryContainer).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Accessibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("Hecha para todos", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { heading() })
        Text("Actívalo ahora o después en Ajustes.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp))
        Interruptor(Icons.Filled.TextIncrease, "Modo fácil", "Letra y botones más grandes", a.modoFacil) { alCambiar(a.copy(modoFacil = it)) }
        Interruptor(Icons.AutoMirrored.Filled.VolumeUp, "Leer en voz alta", "La app te lee lo importante", a.leerEnVoz) { alCambiar(a.copy(leerEnVoz = it)) }
        Interruptor(Icons.Filled.Contrast, "Alto contraste", "Colores más fuertes para ver mejor", a.altoContraste) { alCambiar(a.copy(altoContraste = it)) }
    }
}

@Composable
fun Interruptor(icono: ImageVector, titulo: String, sub: String, valor: Boolean, alCambiar: (Boolean) -> Unit) {
    val acc = LocalAccesibilidad.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).toggleable(valor, role = Role.Switch, onValueChange = alCambiar).padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (acc.modoFacil) 32.dp else 26.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = valor, onCheckedChange = null)
    }
}

/**
 * Círculo guinda con el ícono y, alrededor, piezas del logo oficial en órbita
 * (palomas, la C y hojas de la rama, según la página).
 */
@Composable
private fun Ilustracion(icono: ImageVector, indice: Int, modifier: Modifier) {
    val acc = LocalAccesibilidad.current
    val t by if (acc.reducirMovimiento) androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.1f) }
    else androidx.compose.animation.core.rememberInfiniteTransition(label = "orbita").animateFloat(
        0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(14_000, easing = androidx.compose.animation.core.LinearEasing)), label = "t",
    )
    val orbita = MaterialTheme.colorScheme.outline
    Box(modifier.size(250.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val c = center
            luz(c, size.minDimension * 0.55f, mx.celayareporta.app.ui.tema.Paleta.Dorado.copy(alpha = 0.25f))
            val r = size.minDimension * 0.44f
            drawCircle(orbita, r, c, alpha = 0.7f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx()), t * 200f)))
            repeat(3) { k ->
                val a = (t + k / 3f) * 2f * Math.PI.toFloat() * if (indice % 2 == 0) 1f else -1f
                val pos = androidx.compose.ui.geometry.Offset(c.x + kotlin.math.cos(a) * r, c.y + kotlin.math.sin(a) * r)
                val formas = mx.celayareporta.app.ui.fondo.FormasCelaya
                when ((indice + k) % 3) {
                    0 -> dibujarPaloma(pos, 46.dp.toPx(), grados = -8f)
                    1 -> dibujarForma(formas.piezasC[k % formas.piezasC.size], pos, 30.dp.toPx(), mx.celayareporta.app.ui.tema.Paleta.Guinda500, grados = a * 20f)
                    else -> dibujarForma(formas.rama, pos, 22.dp.toPx(), mx.celayareporta.app.ui.tema.Paleta.Olivo, grados = a * 25f)
                }
            }
        }
        Box(
            Modifier.size(150.dp).sombraCalida(CircleShape, 8.dp).clip(CircleShape).fondoGuinda(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icono, contentDescription = null, tint = Color.White, modifier = Modifier.size(68.dp))
        }
    }
}

