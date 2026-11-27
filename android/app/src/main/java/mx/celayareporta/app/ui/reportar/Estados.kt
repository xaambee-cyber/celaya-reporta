package mx.celayareporta.app.ui.reportar

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.dominio.domicilio
import mx.celayareporta.app.dominio.textoPlazo
import mx.celayareporta.app.ia.FotoProcesada
import mx.celayareporta.app.ui.componentes.Aviso
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.Enfatizada
import mx.celayareporta.app.ui.componentes.TipoAviso
import mx.celayareporta.app.ui.componentes.entrada
import mx.celayareporta.app.ui.fondo.FormasCelaya
import mx.celayareporta.app.ui.fondo.dibujarForma
import mx.celayareporta.app.ui.fondo.dibujarPaloma
import mx.celayareporta.app.ui.fondo.fondoGuinda
import mx.celayareporta.app.ui.fondo.fondoSuave
import mx.celayareporta.app.ui.fondo.luz
import mx.celayareporta.app.ui.fondo.rememberPulso
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Montserrat
import mx.celayareporta.app.ui.tema.Paleta
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PASOS_ANALISIS = listOf("Viendo qué problema es", "Buscando la calle y la colonia", "Eligiendo el área del municipio")

/**
 * Mientras la IA piensa: la foto enmarcada con esquinas que respiran, una línea dorada
 * que la escanea, puntos que "detectan" y una lista de pasos que se va palomeando.
 */
@Composable
fun Analizando(foto: FotoProcesada?) {
    val acc = LocalAccesibilidad.current
    var paso by remember { mutableIntStateOf(if (acc.reducirMovimiento) 1 else 0) }
    LaunchedEffect(Unit) {
        if (acc.reducirMovimiento) return@LaunchedEffect
        while (paso < PASOS_ANALISIS.lastIndex) {
            delay(1300)
            paso++
        }
    }
    val inf = rememberInfiniteTransition(label = "escaneo")
    val y by if (acc.reducirMovimiento) remember { mutableFloatStateOf(0.5f) }
    else inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = Enfatizada), RepeatMode.Reverse), label = "y")
    val respira by if (acc.reducirMovimiento) remember { mutableFloatStateOf(0f) }
    else inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse), label = "r")
    val reloj by if (acc.reducirMovimiento) remember { mutableFloatStateOf(0.4f) }
    else inf.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "c")
    val pulso by rememberPulso(2600)

    Box(Modifier.fillMaxSize().fondoGuinda(arcos = false)) {
        // Ondas de "radar" detrás de la foto.
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.36f)
            for (k in 0..2) {
                val f = (pulso + k / 3f) % 1f
                drawCircle(Paleta.Dorado, size.width * (0.35f + f * 0.55f), c, alpha = (1f - f) * 0.22f, style = Stroke(1.5.dp.toPx()))
            }
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.fillMaxWidth(0.84f).aspectRatio(1f)) {
                Box(Modifier.fillMaxSize().padding(10.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = 0.08f))) {
                    if (foto != null) {
                        Image(foto.vista.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Canvas(Modifier.fillMaxSize()) {
                            dibujarPaloma(Offset(size.width / 2, size.height / 2 + sin(reloj * 2 * PI).toFloat() * 8.dp.toPx()), size.width * 0.62f, colorAve = Paleta.Dorado, colorRama = Color(0xFF8FD3A8))
                        }
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val yy = size.height * y
                        drawRect(
                            Brush.verticalGradient(listOf(Color.Transparent, Paleta.Dorado.copy(alpha = 0.38f)), startY = yy - 140f, endY = yy),
                            topLeft = Offset(0f, yy - 140f), size = Size(size.width, 140f),
                        )
                        drawLine(Paleta.Dorado, Offset(0f, yy), Offset(size.width, yy), strokeWidth = 3.dp.toPx())
                        drawLine(Color.White, Offset(0f, yy), Offset(size.width, yy), strokeWidth = 1.dp.toPx(), alpha = 0.8f)
                        // Puntos que "detectan": aparecen y se apagan en distintos lugares.
                        val rnd = java.util.Random(11)
                        repeat(7) { i ->
                            val px = 0.12f + rnd.nextFloat() * 0.76f
                            val py = 0.12f + rnd.nextFloat() * 0.76f
                            val fase = ((reloj - i / 7f) % 1f + 1f) % 1f
                            val a = if (fase < 0.25f) fase / 0.25f else ((0.6f - fase) / 0.35f).coerceIn(0f, 1f)
                            if (a > 0f) {
                                val c = Offset(size.width * px, size.height * py)
                                drawCircle(Paleta.Dorado, 4.dp.toPx(), c, alpha = a)
                                drawCircle(Paleta.Dorado, 4.dp.toPx() + 10.dp.toPx() * a, c, alpha = a * 0.5f, style = Stroke(1.dp.toPx()))
                            }
                        }
                    }
                }
                // Esquinas del visor que respiran.
                Canvas(Modifier.fillMaxSize()) {
                    val m = respira * 5.dp.toPx()
                    val l = 30.dp.toPx()
                    val g = 3.5.dp.toPx()
                    val esquinas = listOf(Offset(m, m) to Offset(1f, 1f), Offset(size.width - m, m) to Offset(-1f, 1f), Offset(m, size.height - m) to Offset(1f, -1f), Offset(size.width - m, size.height - m) to Offset(-1f, -1f))
                    esquinas.forEach { (o, d) ->
                        val p = Path().apply { moveTo(o.x, o.y + d.y * l); lineTo(o.x, o.y); lineTo(o.x + d.x * l, o.y) }
                        drawPath(p, Color.White, style = Stroke(g, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(if (foto != null) "Analizando tu foto" else "Analizando tu reporte", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PASOS_ANALISIS.forEachIndexed { i, texto ->
                    PasoAnalisis(texto, hecho = i < paso, activo = i == paso, giro = reloj)
                }
            }
        }
    }
}

@Composable
private fun PasoAnalisis(texto: String, hecho: Boolean, activo: Boolean, giro: Float) {
    val trazo = remember { Animatable(0f) }
    LaunchedEffect(hecho) { if (hecho) trazo.animateTo(1f, tween(420, easing = Enfatizada)) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.graphicsLayer { alpha = if (hecho || activo) 1f else 0.5f }) {
        Canvas(Modifier.size(24.dp)) {
            val r = size.minDimension / 2
            when {
                hecho -> {
                    drawCircle(Paleta.Dorado, r)
                    palomitaTrazo(center, r * 0.55f, trazo.value, Paleta.Guinda900)
                }
                activo -> {
                    drawCircle(Color.White, r - 1.dp.toPx(), alpha = 0.2f, style = Stroke(2.dp.toPx()))
                    drawArc(Paleta.Dorado, giro * 1080f, 100f, false, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round), topLeft = Offset(1.dp.toPx(), 1.dp.toPx()), size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()))
                }
                else -> drawCircle(Color.White, r - 1.dp.toPx(), alpha = 0.35f, style = Stroke(1.5.dp.toPx()))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(texto, color = if (hecho) Color(0xFFE8CF9C) else Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

private fun DrawScope.palomitaTrazo(c: Offset, r: Float, avance: Float, color: Color) {
    if (avance <= 0f) return
    val path = Path().apply {
        moveTo(c.x - r * 0.75f, c.y + r * 0.02f)
        lineTo(c.x - r * 0.18f, c.y + r * 0.6f)
        lineTo(c.x + r * 0.85f, c.y - r * 0.55f)
    }
    val medida = PathMeasure().apply { setPath(path, false) }
    val parcial = Path()
    medida.getSegment(0f, medida.length * avance, parcial, true)
    drawPath(parcial, color, style = Stroke(r * 0.42f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Una pieza de confeti: sale disparada del sello y cae con gravedad, girando. */
private class Confeti(val x0: Float, val vx: Float, val vy: Float, val giro: Float, val tipo: Int, val color: Color, val tam: Float)

private val confetis: List<Confeti> by lazy {
    val rnd = java.util.Random(13)
    val colores = listOf(Color.White, Paleta.Dorado, Color(0xFFE8CF9C), Color(0xFF8FD3A8), Paleta.Guinda100)
    List(34) {
        val angulo = (-90f + (rnd.nextFloat() - 0.5f) * 150f) * (PI / 180f).toFloat()
        val v = 0.55f + rnd.nextFloat() * 0.75f
        Confeti(
            x0 = (rnd.nextFloat() - 0.5f) * 0.1f,
            vx = cos(angulo) * v,
            vy = sin(angulo) * v * 1.25f,
            giro = (rnd.nextFloat() - 0.5f) * 900f,
            tipo = rnd.nextInt(4),
            color = colores[rnd.nextInt(colores.size)],
            tam = 0.7f + rnd.nextFloat() * 0.7f,
        )
    }
}

/**
 * Reporte recibido: la paloma oficial cruza el cielo guinda llevándose el reporte, sale
 * confeti hecho con piezas del logo y el folio aparece en un sello con dígitos que ruedan.
 */
@Composable
fun Enviado(r: Reporte, alSeguimiento: () -> Unit, alInicio: () -> Unit) {
    val ctx = LocalContext.current
    val acc = LocalAccesibilidad.current
    val haptica = LocalHapticFeedback.current
    val conFolio = r.folio != null
    val quieto = acc.reducirMovimiento
    val vuelo = remember { Animatable(if (quieto) 1f else 0f) }
    val fiesta = remember { Animatable(if (quieto) 1f else 0f) }
    val sello = remember { Animatable(if (quieto) 1f else 0f) }
    val giro = remember { Animatable(if (quieto) -6f else -28f) }
    LaunchedEffect(Unit) {
        if (quieto) {
            haptica.performHapticFeedback(HapticFeedbackType.LongPress)
            return@LaunchedEffect
        }
        launch { vuelo.animateTo(1f, tween(2200, easing = Enfatizada)) }
        delay(350)
        launch { sello.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        launch { giro.animateTo(-6f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)) }
        delay(250)
        haptica.performHapticFeedback(HapticFeedbackType.LongPress)
        if (conFolio) {
            delay(1100)
            fiesta.animateTo(1f, tween(2600, easing = LinearEasing))
        }
    }

    Box(Modifier.fillMaxSize().fondoSuave()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            // Cielo guinda con la paloma
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp)).fondoGuinda()
                    .statusBarsPadding().padding(top = 24.dp, bottom = 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val v = vuelo.value
                    // Vuelo en curva (Bézier): entra por abajo a la izquierda, sube y se posa junto al sello.
                    val a0 = Offset(-size.width * 0.12f, size.height * 0.95f)
                    val c0 = Offset(size.width * 0.42f, -size.height * 0.45f)
                    val fin = Offset(size.width * 0.88f, size.height * 0.74f)
                    fun punto(t: Float): Offset {
                        val u = 1f - t
                        return Offset(u * u * a0.x + 2 * u * t * c0.x + t * t * fin.x, u * u * a0.y + 2 * u * t * c0.y + t * t * fin.y)
                    }
                    if (!quieto) {
                        val apagado = ((1f - v) / 0.25f).coerceIn(0f, 1f)
                        for (k in 1..14) {
                            val t = v - k * 0.028f
                            if (t > 0f) drawCircle(Paleta.Dorado, (3.2f - k * 0.18f).dp.toPx(), punto(t), alpha = (1f - k / 14f) * 0.8f * apagado)
                        }
                    }
                    val p = if (quieto) fin else punto(v)
                    luz(p, 56.dp.toPx(), Paleta.Dorado.copy(alpha = 0.3f))
                    dibujarPaloma(p, 64.dp.toPx(), grados = -10f + (1f - v) * -20f)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 24.dp)) {
                    Text(
                        if (conFolio) "RECIBIDO POR EL MUNICIPIO" else r.estatusTexto.uppercase(),
                        style = MaterialTheme.typography.labelMedium, color = Color(0xFFE8CF9C), letterSpacing = 2.sp,
                        modifier = Modifier.padding(top = 36.dp, bottom = 16.dp),
                    )
                    Box(
                        Modifier.graphicsLayer {
                            scaleX = 0.4f + 0.6f * sello.value; scaleY = scaleX
                            alpha = sello.value.coerceIn(0f, 1f)
                            rotationZ = giro.value
                        }.clip(RoundedCornerShape(26.dp)).background(Color.White).padding(5.dp)
                            .clip(RoundedCornerShape(22.dp)).background(Color.White)
                            .semantics(mergeDescendants = true) { contentDescription = if (conFolio) "Folio ${r.folio}" else r.estatusTexto },
                    ) {
                        Column(
                            Modifier.padding(horizontal = 30.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(if (conFolio) "FOLIO" else "ESTADO", fontFamily = Montserrat, fontWeight = FontWeight(800), fontSize = 13.sp, letterSpacing = 4.sp, color = if (conFolio) Paleta.Guinda500 else Paleta.DoradoTexto)
                            if (conFolio) FolioRodante(r.folio!!, TextStyle(fontFamily = Montserrat, fontWeight = FontWeight(800), fontSize = 40.sp, lineHeight = 46.sp, color = Paleta.Guinda700))
                            else Text(r.estatusTexto, fontFamily = Montserrat, fontWeight = FontWeight(800), fontSize = 24.sp, color = Paleta.DoradoTexto)
                        }
                    }
                }
            }

            Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (conFolio) "¡Listo! Tu reporte llegó" else "Tu reporte está guardado",
                    style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 26.dp).entrada(0, retraso = 500),
                )
                Text(
                    when {
                        conFolio -> "${r.incidencia?.area ?: "El área correspondiente"} lo recibió. ${textoPlazo(r.plazoDias)}. Te avisaremos cuando cambie."
                        r.estado == "verificando" -> "Se perdió la conexión justo al enviarlo. Estamos confirmando con el municipio si llegó; no lo reenviamos para no duplicarlo."
                        r.estado == "esperando_clave" -> "Este tipo de reporte aún no está habilitado en el sistema del municipio. Lo enviaremos en cuanto lo habiliten."
                        else -> "Lo estamos enviando. En cuanto el municipio dé folio, te avisamos."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 14.dp).entrada(1, retraso = 500),
                )
                if (!r.soyDueno) Aviso("Te sumaste a un reporte que ya existía. Te avisaremos igual que a quien lo envió.", TipoAviso.EXITO, modifier = Modifier.entrada(2, retraso = 500))
                else if (r.vecinosSumados > 0) Aviso("${r.vecinosSumados} vecino(s) más reportaron lo mismo: la cuadrilla atiende uno solo.", TipoAviso.INFO, modifier = Modifier.entrada(2, retraso = 500))
                Text(
                    domicilio(r.ubicacion.calle, r.ubicacion.entre1, r.ubicacion.entre2, r.ubicacion.colonia),
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp).entrada(3, retraso = 500),
                )
                BotonPrincipal("Ver seguimiento", alPulsar = alSeguimiento, icono = Icons.AutoMirrored.Filled.ListAlt, destacado = true, modifier = Modifier.entrada(4, retraso = 500))
                Spacer(Modifier.height(10.dp))
                BotonSecundario("Compartir", icono = Icons.Filled.Share, modifier = Modifier.entrada(5, retraso = 500), alPulsar = {
                    val texto = "Reporté «${r.incidencia?.nombre ?: "un problema"}» al municipio de Celaya" + (r.folio?.let { " (folio $it)" } ?: "") + ". Ubicación: ${r.ubicacion.mapsUrl}"
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                })
                Spacer(Modifier.height(10.dp))
                BotonSecundario("Volver al inicio", alPulsar = alInicio, icono = Icons.Filled.Home, modifier = Modifier.entrada(6, retraso = 500))
                Spacer(Modifier.height(20.dp))
            }
        }
        // Confeti por encima de todo (no recibe toques).
        if (conFolio && !quieto) Canvas(Modifier.fillMaxSize()) {
            val t = fiesta.value
            if (t <= 0f || t >= 1f) return@Canvas
            val origen = Offset(size.width / 2, size.height * 0.13f)
            val escala = size.height * 0.9f
            val g = 1.9f
            confetis.forEach { c ->
                val x = origen.x + (c.x0 + c.vx * t) * escala * 0.7f
                val y = origen.y + (c.vy * t + 0.5f * g * t * t) * escala * 0.55f
                val a = (1f - ((t - 0.7f) / 0.3f).coerceIn(0f, 1f))
                val tam = 11.dp.toPx() * c.tam
                rotate(c.giro * t, Offset(x, y)) {
                    when (c.tipo) {
                        0 -> dibujarForma(FormasCelaya.rama, Offset(x, y), tam, Color(0xFF8FD3A8), alpha = a)
                        1 -> dibujarForma(FormasCelaya.piezasC[(c.tam * 10).toInt() % FormasCelaya.piezasC.size], Offset(x, y), tam * 1.2f, c.color, alpha = a)
                        2 -> drawCircle(c.color, tam * 0.32f, Offset(x, y), alpha = a)
                        else -> drawRect(c.color, Offset(x - tam / 2, y - tam / 6), Size(tam, tam / 3), alpha = a)
                    }
                }
            }
        }
    }
}

/** Folio con dígitos que ruedan como un odómetro, cada uno con su pequeño retraso. */
@Composable
private fun FolioRodante(folio: String, estilo: TextStyle) {
    val reducido = LocalAccesibilidad.current.reducirMovimiento
    val alto = with(LocalDensity.current) { estilo.lineHeight.toDp() }
    val altoPx = with(LocalDensity.current) { alto.toPx() }
    Row {
        folio.forEachIndexed { i, ch ->
            val d = ch.digitToIntOrNull()
            if (d == null) {
                Text(ch.toString(), style = estilo)
            } else {
                val destino = (20 + d).toFloat()
                val v = remember { Animatable(if (reducido) destino else 0f) }
                LaunchedEffect(Unit) { v.animateTo(destino, tween(900 + i * 120, delayMillis = 400, easing = Enfatizada)) }
                Box(Modifier.height(alto).clipToBounds()) {
                    Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).graphicsLayer { translationY = -(v.value % 10f) * altoPx }) {
                        for (k in 0..10) Text("${k % 10}", style = estilo, modifier = Modifier.height(alto))
                    }
                }
            }
        }
    }
}

@Composable
fun GuardadoSinSenal(alMisReportes: () -> Unit, alInicio: () -> Unit) {
    val acc = LocalAccesibilidad.current
    val giro by if (acc.reducirMovimiento) remember { mutableFloatStateOf(0f) }
    else rememberInfiniteTransition(label = "orbita").animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "g")
    val dorado = MaterialTheme.colorScheme.secondary
    Column(
        Modifier.fillMaxSize().fondoSuave().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(150.dp).entrada(0), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                rotate(giro) {
                    drawCircle(dorado, size.minDimension / 2 - 2.dp.toPx(), alpha = 0.6f, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 7.dp.toPx()))))
                    drawCircle(dorado, 5.dp.toPx(), Offset(size.width / 2, 2.dp.toPx()))
                }
            }
            Box(Modifier.size(106.dp).clip(RoundedCornerShape(36.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.CloudOff, contentDescription = null, tint = dorado, modifier = Modifier.size(52.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Sin señal, pero no se perdió", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.entrada(1))
        Text(
            "Tu reporte quedó guardado en el teléfono. Cuando vuelva el internet lo analizamos y te avisamos para que lo revises y lo envíes.",
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp).entrada(2),
        )
        BotonPrincipal("Ver mis reportes", alPulsar = alMisReportes, icono = Icons.AutoMirrored.Filled.ListAlt, modifier = Modifier.entrada(3))
        Spacer(Modifier.height(10.dp))
        BotonSecundario("Volver al inicio", alPulsar = alInicio, icono = Icons.Filled.Home, modifier = Modifier.entrada(4))
    }
}
