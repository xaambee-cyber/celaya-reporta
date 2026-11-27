package mx.celayareporta.app.ui.guias

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.Encabezado
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.componentes.entrada
import mx.celayareporta.app.ui.componentes.presionable
import mx.celayareporta.app.ui.componentes.sombraCalida
import mx.celayareporta.app.ui.fondo.CapaPalomas
import mx.celayareporta.app.ui.fondo.Fondo
import mx.celayareporta.app.ui.fondo.FondoCelaya
import mx.celayareporta.app.ui.fondo.fondoGuinda
import mx.celayareporta.app.ui.fondo.grano
import mx.celayareporta.app.ui.fondo.luz
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta
import kotlin.math.PI
import kotlin.math.sin

fun iconoGuia(id: String): ImageVector = when (id) {
    "911" -> Icons.Filled.LocalFireDepartment
    "cfe" -> Icons.Filled.Bolt
    "jumapa" -> Icons.Filled.WaterDrop
    else -> Icons.AutoMirrored.Filled.MenuBook
}

/** Color propio de cada servicio (para que cada guía se reconozca de un vistazo). */
fun colorGuia(id: String): List<Color> = when (id) {
    "911" -> listOf(Color(0xFFD23B30), Paleta.Rojo, Color(0xFF7A1913))
    "cfe" -> listOf(Color(0xFF138A5A), Color(0xFF0B6B45), Color(0xFF07432C))
    "jumapa" -> listOf(Color(0xFF1C8BC9), Color(0xFF0E6BA3), Color(0xFF0A4670))
    else -> listOf(Paleta.Guinda500, Paleta.Guinda700, Paleta.Guinda900)
}

fun llamar(ctx: Context, numero: String) {
    // ACTION_DIAL abre el marcador con el número: el vecino decide si llama (no se necesita permiso).
    runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$numero")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun abrir(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

/**
 * Fondo vivo de cada servicio: olas para JUMAPA, una chispa que corre por el cable para
 * CFE, ondas de alerta para el 911 y palomas para la guía de la app.
 */
@Composable
fun FondoGuia(id: String, modifier: Modifier = Modifier) {
    val acc = LocalAccesibilidad.current
    val t by if (acc.reducirMovimiento) remember { mutableFloatStateOf(0.3f) }
    else rememberInfiniteTransition(label = "guia").animateFloat(0f, 1f, infiniteRepeatable(tween(if (id == "911") 1800 else 4200, easing = LinearEasing)), label = "t")
    val colores = colorGuia(id)
    Box(modifier) {
        if (id == "app") {
            Box(Modifier.matchParentSize().fondoGuinda())
            CapaPalomas(Modifier.matchParentSize(), color = Paleta.Dorado.copy(alpha = 0.22f), densidad = 1.3f)
            return@Box
        }
        Box(Modifier.matchParentSize().drawWithCache {
            val degradado = Brush.linearGradient(colores, Offset.Zero, Offset(size.width, size.height))
            onDrawBehind {
                drawRect(degradado)
                luz(Offset(size.width * 0.9f, 0f), size.maxDimension * 0.7f, Color.White.copy(alpha = 0.16f))
                grano(Color.White, 0.06f)
            }
        })
        Canvas(Modifier.matchParentSize()) {
            when (id) {
                "jumapa" -> olas(t)
                "cfe" -> corriente(t)
                "911" -> alerta(t)
            }
        }
    }
}

private fun DrawScope.olas(t: Float) {
    for (k in 0..2) {
        val base = size.height * (0.62f + k * 0.13f)
        val amp = (7 - k * 1.5f).dp.toPx()
        val largo = size.width / (1.2f + k * 0.4f)
        val fase = (t + k * 0.33f) * 2 * PI.toFloat() * (if (k % 2 == 0) 1 else -1)
        val p = Path().apply {
            moveTo(0f, size.height)
            var x = 0f
            while (x <= size.width + 8f) {
                lineTo(x, base + sin(x / largo * 2 * PI.toFloat() + fase) * amp)
                x += 8f
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(p, Color.White, alpha = 0.10f + k * 0.04f)
    }
}

private fun DrawScope.corriente(t: Float) {
    // Dos cables entre postes y una chispa que corre por el de arriba.
    val y1 = size.height * 0.80f
    val y2 = size.height * 0.91f
    val caida = 16.dp.toPx()
    fun cable(y: Float) = Path().apply { moveTo(0f, y); quadraticTo(size.width / 2, y + caida, size.width, y) }
    val c1 = cable(y1)
    drawPath(c1, Color.White, alpha = 0.28f, style = Stroke(1.5.dp.toPx()))
    drawPath(cable(y2), Color.White, alpha = 0.18f, style = Stroke(1.5.dp.toPx()))
    val x = size.width * t
    val u = t
    val y = (1 - u) * (1 - u) * y1 + 2 * (1 - u) * u * (y1 + caida) + u * u * y1
    drawCircle(Color(0xFFFFF3B0), 10.dp.toPx(), Offset(x, y), alpha = 0.25f)
    drawCircle(Color(0xFFFFF3B0), 3.5.dp.toPx(), Offset(x, y))
    // Rayo grande y tenue a la derecha.
    val r = Path().apply {
        val ox = size.width * 0.78f
        val oy = size.height * 0.18f
        val k = size.height / 140f
        moveTo(ox + 18 * k, oy); lineTo(ox - 2 * k, oy + 46 * k); lineTo(ox + 14 * k, oy + 46 * k); lineTo(ox - 6 * k, oy + 96 * k); lineTo(ox + 34 * k, oy + 34 * k); lineTo(ox + 16 * k, oy + 34 * k); lineTo(ox + 30 * k, oy)
        close()
    }
    drawPath(r, Color.White, alpha = 0.12f + 0.06f * sin(t * 2 * PI.toFloat() * 3))
}

private fun DrawScope.alerta(t: Float) {
    val c = Offset(size.width * 0.86f, size.height * 0.3f)
    for (k in 0..2) {
        val f = (t + k / 3f) % 1f
        drawCircle(Color.White, size.height * (0.15f + f * 0.9f), c, alpha = (1f - f) * 0.22f, style = Stroke(2.dp.toPx()))
    }
}

@Composable
fun GuiasScreen(alVolver: () -> Unit, alAbrir: (String) -> Unit) {
    FondoCelaya(Fondo.SUAVE) {
        Column(Modifier.fillMaxSize()) {
            Encabezado("Guías y números útiles", alVolver)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text(
                        "Lo que no atiende el sistema del municipio, y cómo hacerlo.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp).entrada(0),
                    )
                }
                itemsIndexed(Guias.todas, key = { _, g -> g.id }) { i, g -> MosaicoGuia(g, Modifier.entrada(i + 1)) { alAbrir(g.id) } }
                item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
            }
        }
    }
}

@Composable
private fun MosaicoGuia(g: Guia, modifier: Modifier, alPulsar: () -> Unit) {
    val acc = LocalAccesibilidad.current
    val interaccion = remember { MutableInteractionSource() }
    val forma = RoundedCornerShape(26.dp)
    Box(
        modifier.fillMaxWidth().heightIn(min = if (acc.modoFacil) 150.dp else 128.dp).presionable(interaccion, 0.97f).sombraCalida(forma).clip(forma)
            .clickable(interaccion, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = alPulsar),
    ) {
        FondoGuia(g.id, Modifier.matchParentSize())
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Icon(iconoGuia(g.id), contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(g.titulo, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(g.principal?.texto ?: "Guía paso a paso", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.88f))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
        }
    }
}

@Composable
fun GuiaDetalle(id: String, alVolver: () -> Unit, alVerGuiaActiva: () -> Unit = {}) {
    val g = Guias.porId(id) ?: return
    val ctx = LocalContext.current
    val acc = LocalAccesibilidad.current
    val acento = colorGuia(g.id)[1]
    FondoCelaya(Fondo.SUAVE, tinte = acento) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
                    FondoGuia(g.id, Modifier.matchParentSize())
                    Column(Modifier.statusBarsPadding().padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 22.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = alVolver, modifier = Modifier.size(acc.toque)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Color.White) }
                            Spacer(Modifier.weight(1f))
                            if (acc.leerEnVoz) IconButton(onClick = { acc.decir(g.resumen + ". " + g.secciones.joinToString(". ") { s -> s.titulo + ". " + s.puntos.joinToString(". ") }) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, "Leer en voz alta", tint = Color.White)
                            }
                        }
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Box(Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)).entrada(0), contentAlignment = Alignment.Center) {
                                Icon(iconoGuia(g.id), contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                            Text(g.titulo, style = MaterialTheme.typography.headlineMedium, color = Color.White, modifier = Modifier.padding(top = 12.dp).semantics { heading() }.entrada(1))
                            Text(g.resumen, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.padding(top = 6.dp).entrada(2))
                            g.principal?.let { p ->
                                Spacer(Modifier.height(16.dp))
                                BotonPrincipal(p.texto, alPulsar = { llamar(ctx, p.numero) }, icono = Icons.Filled.Phone, colorFondo = Color.White, colorTexto = colorGuia(g.id)[2], destacado = true, modifier = Modifier.entrada(3))
                            }
                        }
                    }
                }
            }
            if (g.id == "app") item { BotonPrincipal("Ver la guía en la pantalla de inicio", alPulsar = alVerGuiaActiva, modifier = Modifier.padding(horizontal = 16.dp)) }
            itemsIndexed(g.secciones, key = { _, s -> s.titulo }) { i, s ->
                Tarjeta(modifier = Modifier.padding(horizontal = 16.dp).entrada(i + 4)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(width = 4.dp, height = 20.dp).clip(RoundedCornerShape(2.dp)).background(acento))
                        Spacer(Modifier.width(10.dp))
                        Text(s.titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    }
                    s.puntos.forEach { punto ->
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.padding(top = 9.dp).size(7.dp).clip(CircleShape).background(acento))
                            Spacer(Modifier.width(12.dp))
                            Text(punto, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    s.telefonos.forEach { t ->
                        Spacer(Modifier.height(10.dp))
                        BotonSecundario("${t.texto}: ${formatoTel(t.numero)}", alPulsar = { llamar(ctx, t.numero) }, icono = Icons.Filled.Phone)
                        t.nota?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
                    }
                    s.enlaces.forEach { e ->
                        Spacer(Modifier.height(10.dp))
                        BotonSecundario(e.texto, alPulsar = { abrir(ctx, e.url) }, icono = Icons.AutoMirrored.Filled.OpenInNew)
                    }
                }
            }
            if (g.fuente.isNotBlank()) item {
                Text("Fuente: ${g.fuente}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp).navigationBarsPadding())
            }
        }
    }
}

/** Tarjeta corta para la pantalla de revisión cuando el problema no es del municipio. */
@Composable
fun GuiaRapida(id: String, alVerGuia: () -> Unit) {
    val g = Guias.porId(id) ?: return
    val ctx = LocalContext.current
    val forma = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().sombraCalida(forma).clip(forma)) {
        FondoGuia(g.id, Modifier.matchParentSize())
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    Icon(iconoGuia(g.id), contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(g.titulo, style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Text(g.resumen, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.padding(top = 10.dp, bottom = 14.dp))
            g.principal?.let { p ->
                BotonPrincipal(p.texto, alPulsar = { llamar(ctx, p.numero) }, icono = Icons.Filled.Phone, colorFondo = Color.White, colorTexto = colorGuia(g.id)[2], destacado = true)
                Spacer(Modifier.size(10.dp))
            }
            val interaccion = remember { MutableInteractionSource() }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).presionable(interaccion).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.14f))
                    .clickable(interaccion, indication = androidx.compose.material3.ripple(color = Color.White), role = Role.Button, onClick = alVerGuia)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Ver la guía completa", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

fun formatoTel(n: String): String = when (n.length) {
    10 -> "${n.substring(0, 3)} ${n.substring(3, 6)} ${n.substring(6)}"
    else -> n
}
