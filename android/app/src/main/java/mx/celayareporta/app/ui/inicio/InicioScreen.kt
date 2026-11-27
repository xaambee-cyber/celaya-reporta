package mx.celayareporta.app.ui.inicio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.Enfatizada
import mx.celayareporta.app.ui.componentes.NumeroAnimado
import mx.celayareporta.app.ui.componentes.entrada
import mx.celayareporta.app.ui.componentes.presionable
import mx.celayareporta.app.ui.componentes.sombraCalida
import mx.celayareporta.app.ui.fondo.CapaCiudad
import mx.celayareporta.app.ui.fondo.Fondo
import mx.celayareporta.app.ui.fondo.FondoCelaya
import mx.celayareporta.app.ui.fondo.dibujarPaloma
import mx.celayareporta.app.ui.fondo.fondoGuinda
import mx.celayareporta.app.ui.fondo.grano
import mx.celayareporta.app.ui.fondo.luz
import mx.celayareporta.app.ui.fondo.rememberPulso
import mx.celayareporta.app.ui.guia.PasoGuia
import mx.celayareporta.app.ui.guia.objetivoGuia
import mx.celayareporta.app.ui.intro.LogoOficial
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

val PASOS_GUIA_INICIO = listOf(
    PasoGuia("reportar", "Reporta con una foto", "Toca aquí, apunta al problema y toma la foto. La app reconoce qué es y a quién le toca."),
    PasoGuia("texto", "¿Sin foto?", "Si ya no estás en el lugar o prefieres no tomar foto, escríbelo o díctalo con tu voz."),
    PasoGuia("mis", "Tus reportes", "Aquí ves tus folios y en qué va cada uno: Recibido, En proceso o Resuelto."),
    PasoGuia("cerca", "Cerca de ti", "Mira lo que ya reportaron tus vecinos y súmate en vez de repetirlo."),
    PasoGuia("guias", "Agua, luz y emergencias", "Fugas, luz de casa o una emergencia no los atiende el municipio. Aquí te decimos a quién llamar."),
    PasoGuia("ajustes", "Para todos", "Letra grande, leer en voz alta, alto contraste y modo oscuro. Puedes ver esta guía otra vez desde aquí."),
)

data class ResumenInicio(val abiertos: Int = 0, val resueltos: Int = 0, val sinSenal: Int = 0, val listos: Int = 0, val demo: Boolean = false)

private val ES_MX = Locale("es", "MX")

@Composable
fun InicioScreen(
    resumen: ResumenInicio,
    alReportar: () -> Unit,
    alTexto: () -> Unit,
    alMisReportes: () -> Unit,
    alCerca: () -> Unit,
    alGuias: () -> Unit,
    alAjustes: () -> Unit,
    alAyuda: () -> Unit,
) {
    FondoCelaya(Fondo.PALOMAS) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
            // Logo oficial (siempre sobre blanco, también en modo oscuro).
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.entrada(0).sombraCalida(RoundedCornerShape(16.dp), 2.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 10.dp, vertical = 7.dp)) {
                    LogoOficial(Modifier.width(142.dp))
                }
                Spacer(Modifier.weight(1f))
                BotonRedondo(Icons.AutoMirrored.Filled.HelpOutline, "Ver la guía", alAyuda)
                Spacer(Modifier.width(6.dp))
                BotonRedondo(Icons.Filled.Settings, "Ajustes y accesibilidad", alAjustes, Modifier.objetivoGuia("ajustes"))
            }

            Saludo(Modifier.padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 12.dp).entrada(1))

            Heroe(resumen.demo, alReportar, alTexto, Modifier.padding(horizontal = 16.dp).entrada(2))

            Column(Modifier.padding(horizontal = 16.dp).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (resumen.sinSenal + resumen.listos > 0) AvisoPendientes(resumen, alMisReportes, Modifier.entrada(3))
                TusReportes(resumen, alMisReportes, Modifier.objetivoGuia("mis").entrada(4))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    MosaicoCerca(alCerca, Modifier.weight(1f).objetivoGuia("cerca").entrada(5))
                    MosaicoEmergencias(alGuias, Modifier.weight(1f).objetivoGuia("guias").entrada(6))
                }
                Row(Modifier.padding(horizontal = 4.dp, vertical = 6.dp).navigationBarsPadding().entrada(7), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp).size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Tus reportes llegan al Sistema de Atención Ciudadana (SIAC) del municipio. Tus datos de contacto son opcionales y la IA nunca los ve.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun BotonRedondo(icono: ImageVector, descripcion: String, alPulsar: () -> Unit, modifier: Modifier = Modifier) {
    val acc = LocalAccesibilidad.current
    Surface(
        onClick = alPulsar,
        modifier = modifier.size(acc.toque),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (acc.altoContraste) 1f else 0.85f),
        border = BorderStroke(acc.borde, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icono, descripcion, tint = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
private fun Saludo(modifier: Modifier) {
    val ahora = remember { LocalDateTime.now() }
    val saludo = when (ahora.hour) {
        in 5..11 -> "Buenos días"
        in 12..18 -> "Buenas tardes"
        else -> "Buenas noches"
    }
    val fecha = remember { ahora.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES_MX)).replaceFirstChar { it.uppercase() } }
    Column(modifier) {
        Text(saludo, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(Paleta.Dorado))
            Spacer(Modifier.width(8.dp))
            Text("$fecha · Celaya, Gto.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Tarjeta guinda: la paloma oficial llega volando y se queda planeando. */
@Composable
private fun Heroe(demo: Boolean, alReportar: () -> Unit, alTexto: () -> Unit, modifier: Modifier) {
    val acc = LocalAccesibilidad.current
    val llegada = remember { Animatable(if (acc.reducirMovimiento) 1f else 0f) }
    LaunchedEffect(Unit) { llegada.animateTo(1f, tween(1400, delayMillis = 250, easing = Enfatizada)) }
    val vuelo by if (acc.reducirMovimiento) remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    else rememberInfiniteTransition(label = "vuelo").animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "t")

    Box(modifier.fillMaxWidth().sombraCalida(RoundedCornerShape(32.dp), 6.dp).clip(RoundedCornerShape(32.dp)).fondoGuinda()) {
        Canvas(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 6.dp).size(150.dp, 96.dp)) {
            val l = llegada.value
            val ola = sin(vuelo * 2 * PI).toFloat()
            val centro = Offset(
                size.width * 0.52f + (1f - l) * size.width * 0.7f,
                size.height * 0.5f - (1f - l) * size.height * 0.5f + ola * 5.dp.toPx(),
            )
            // Estela dorada detrás de la paloma.
            luz(centro, size.width * 0.55f, Paleta.Dorado.copy(alpha = 0.28f * l))
            dibujarPaloma(centro, size.width * 0.82f, grados = -6f + ola * 3f + (1f - l) * 18f, alpha = l)
        }
        Column(Modifier.padding(22.dp)) {
            Text(if (demo) "CELAYA REPORTA · DEMOSTRACIÓN" else "CELAYA REPORTA", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE8CF9C))
            Spacer(Modifier.height(70.dp))
            Text("¿Viste algo que hay que arreglar?", style = MaterialTheme.typography.displaySmall, color = Color.White, modifier = Modifier.semantics { heading() })
            Text("Una foto basta. Nosotros lo mandamos al área correcta.", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.86f), modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(20.dp))
            BotonPrincipal(
                "Reportar con foto",
                alPulsar = alReportar,
                icono = Icons.Filled.CameraAlt,
                colorFondo = Color.White,
                colorTexto = Paleta.Guinda700,
                destacado = true,
                modifier = Modifier.objetivoGuia("reportar"),
            )
            Spacer(Modifier.height(10.dp))
            val interaccion = remember { MutableInteractionSource() }
            Row(
                Modifier.objetivoGuia("texto").fillMaxWidth().heightIn(min = acc.toque + 4.dp).presionable(interaccion)
                    .clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.12f))
                    .clickable(interaccion, indication = androidx.compose.material3.ripple(color = Color.White), role = Role.Button, onClick = alTexto)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Keyboard, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Escribir o dictar", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

@Composable
private fun AvisoPendientes(r: ResumenInicio, alPulsar: () -> Unit, modifier: Modifier) {
    val pulso by rememberPulso(1600)
    Tarjeta(alPulsar, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSizeCompat()) { drawCircle(Paleta.Dorado, size.minDimension / 2 * (0.7f + pulso * 0.3f), alpha = (1f - pulso) * 0.35f) }
                Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                if (r.listos > 0) "Tienes ${r.listos} ${if (r.listos == 1) "reporte listo" else "reportes listos"} para revisar y enviar"
                else "${r.sinSenal} ${if (r.sinSenal == 1) "reporte espera" else "reportes esperan"} señal",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Resumen de "Mis reportes" con números que cuentan al entrar. */
@Composable
private fun TusReportes(r: ResumenInicio, alPulsar: () -> Unit, modifier: Modifier) {
    Tarjeta(alPulsar, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mis reportes", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text("Ver todos", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        if (r.abiertos + r.resueltos + r.sinSenal + r.listos == 0) {
            Text("Aún no has reportado nada. Tu primer reporte aparecerá aquí.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Contador(r.abiertos, "En curso", Paleta.Dorado, Modifier.weight(1f))
                Divisor()
                Contador(r.resueltos, "Resueltos", Paleta.Olivo, Modifier.weight(1f))
                Divisor()
                Contador(r.sinSenal + r.listos, "Por enviar", Paleta.Pizarra, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Contador(n: Int, etiqueta: String, color: Color, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        NumeroAnimado(n, MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight(800)), color = MaterialTheme.colorScheme.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Divisor() {
    Box(Modifier.padding(vertical = 6.dp).width(1.dp).height(52.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** Mosaico con las calles reales del centro y un "radar" en el pin. */
@Composable
private fun MosaicoCerca(alPulsar: () -> Unit, modifier: Modifier) {
    val pulso by rememberPulso(2000)
    Mosaico(alPulsar, modifier, MaterialTheme.colorScheme.surface) {
        CapaCiudad(Modifier.matchParentSizeCompat(), revelar = false, centroY = 0.38f, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
        Canvas(Modifier.align(Alignment.TopEnd).padding(14.dp).size(46.dp)) {
            for (k in 0..1) {
                val f = (pulso + k * 0.5f) % 1f
                drawCircle(Paleta.Guinda500, size.minDimension / 2 * f, alpha = (1f - f) * 0.4f)
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(14.dp).size(46.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(Paleta.Guinda700), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text("Cerca de ti", style = MaterialTheme.typography.titleMedium)
            Text("Lo que reportaron tus vecinos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MosaicoEmergencias(alPulsar: () -> Unit, modifier: Modifier) {
    val pulso by rememberPulso(1400)
    Mosaico(alPulsar, modifier, Paleta.Rojo) {
        Box(Modifier.matchParentSizeCompat().drawWithCache {
            val r = size.maxDimension
            onDrawBehind {
                drawRect(Brush.linearGradient(listOf(Color(0xFFC8352C), Paleta.Rojo, Color(0xFF7E1A15)), Offset.Zero, Offset(size.width, size.height)))
                luz(Offset(size.width, 0f), r * 0.8f, Color(0xFFFFB199).copy(alpha = 0.35f))
                grano(Color.White, 0.06f)
            }
        })
        // Línea de pulso (electrocardiograma) que recorre el mosaico.
        Canvas(Modifier.matchParentSizeCompat()) {
            val y = size.height * 0.36f
            val w = size.width
            val puntos = listOf(
                Offset(0f, y), Offset(w * 0.32f, y), Offset(w * 0.4f, y - 22.dp.toPx()), Offset(w * 0.48f, y + 18.dp.toPx()),
                Offset(w * 0.55f, y - 8.dp.toPx()), Offset(w * 0.6f, y), Offset(w, y),
            )
            val p = androidx.compose.ui.graphics.Path().apply { moveTo(puntos[0].x, puntos[0].y); puntos.drop(1).forEach { lineTo(it.x, it.y) } }
            drawPath(p, Color.White.copy(alpha = 0.22f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
            // El punto viaja sobre la misma línea.
            val x = w * pulso
            val i = puntos.indexOfFirst { it.x >= x }.coerceAtLeast(1)
            val a = puntos[i - 1]
            val b = puntos[i]
            val punto = Offset(x, a.y + (b.y - a.y) * ((x - a.x) / (b.x - a.x).coerceAtLeast(1f)))
            drawCircle(Color.White, 12.dp.toPx(), punto, alpha = 0.18f)
            drawCircle(Color.White, 3.5.dp.toPx(), punto, alpha = 0.95f)
        }
        Box(Modifier.align(Alignment.TopStart).padding(14.dp).size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Phone, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text("Agua, luz y emergencias", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text("JUMAPA · CFE · 911", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun Mosaico(alPulsar: () -> Unit, modifier: Modifier, color: Color, contenido: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val acc = LocalAccesibilidad.current
    val interaccion = remember { MutableInteractionSource() }
    val forma = RoundedCornerShape(26.dp)
    Box(
        modifier.presionable(interaccion, 0.96f).height(if (acc.modoFacil) 196.dp else 168.dp).sombraCalida(forma).clip(forma).background(color)
            .clickable(interaccion, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = alPulsar),
        content = contenido,
    )
}

@Composable
private fun Tarjeta(alPulsar: () -> Unit, modifier: Modifier, contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    mx.celayareporta.app.ui.componentes.Tarjeta(modifier = modifier, alPulsar = alPulsar, contenido = contenido)
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxSize()
