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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.dominio.domicilio
import mx.celayareporta.app.dominio.textoPlazo
import mx.celayareporta.app.ia.FotoProcesada
import mx.celayareporta.app.ui.componentes.Aviso
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.TipoAviso
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Montserrat
import mx.celayareporta.app.ui.tema.Paleta

/** Mientras la IA piensa: la foto con una línea dorada que la "escanea". */
@Composable
fun Analizando(foto: FotoProcesada?) {
    val acc = LocalAccesibilidad.current
    var paso by remember { mutableIntStateOf(0) }
    val pasos = listOf("Viendo qué problema es…", "Buscando la calle y la colonia…", "Eligiendo el área del municipio…")
    LaunchedEffect(Unit) {
        while (true) {
            delay(1100)
            paso = (paso + 1) % pasos.size
        }
    }
    val inf = rememberInfiniteTransition(label = "escaneo")
    val y by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "y")
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Paleta.Guinda700, Paleta.Guinda900))).statusBarsPadding().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.fillMaxWidth(0.85f).aspectRatio(1f).clip(RoundedCornerShape(32.dp)).background(Color.White.copy(alpha = 0.08f))) {
            if (foto != null) Image(foto.vista.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                val yy = if (acc.reducirMovimiento) size.height / 2 else size.height * y
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Paleta.Dorado.copy(alpha = 0.35f)), startY = yy - 120f, endY = yy), topLeft = Offset(0f, yy - 120f), size = androidx.compose.ui.geometry.Size(size.width, 120f))
                drawLine(Paleta.Dorado, Offset(0f, yy), Offset(size.width, yy), strokeWidth = 6f)
            }
        }
        Spacer(Modifier.height(30.dp))
        Text("Analizando", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        Text(pasos[paso], color = Color(0xFFE2C68A), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/** El "sello" del folio: entra girando y rebota. Solo se muestra con folio real. */
@Composable
fun Enviado(r: Reporte, alSeguimiento: () -> Unit, alInicio: () -> Unit) {
    val ctx = LocalContext.current
    val acc = LocalAccesibilidad.current
    val haptica = LocalHapticFeedback.current
    val escala = remember { Animatable(if (acc.reducirMovimiento) 1f else 2.4f) }
    val giro = remember { Animatable(if (acc.reducirMovimiento) -8f else -32f) }
    LaunchedEffect(Unit) {
        if (!acc.reducirMovimiento) {
            escala.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
            giro.animateTo(-8f, spring(Spring.DampingRatioLowBouncy))
        }
        haptica.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val conFolio = r.folio != null
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(36.dp))
        Surface(
            Modifier.scale(escala.value).rotate(giro.value),
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            border = BorderStroke(5.dp, if (conFolio) Paleta.Guinda700 else Paleta.Dorado),
        ) {
            Column(Modifier.padding(horizontal = 30.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (conFolio) "RECIBIDO" else r.estatusTexto.uppercase(), fontFamily = Montserrat, fontWeight = FontWeight(800), fontSize = 20.sp, color = if (conFolio) Paleta.Guinda700 else Paleta.DoradoTexto, letterSpacing = 3.sp)
                if (conFolio) Text("Folio ${r.folio}", fontFamily = Montserrat, fontWeight = FontWeight(800), fontSize = 34.sp, color = Paleta.Guinda700)
            }
        }
        Spacer(Modifier.height(34.dp))
        Text(if (conFolio) "¡Listo! Tu reporte llegó al municipio" else "Tu reporte está guardado", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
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
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        if (!r.soyDueno) Aviso("Te sumaste a un reporte que ya existía. Te avisaremos igual que a quien lo envió.", TipoAviso.EXITO)
        else if (r.vecinosSumados > 0) Aviso("${r.vecinosSumados} vecino(s) más reportaron lo mismo: la cuadrilla atiende uno solo.", TipoAviso.INFO)
        Text(domicilio(r.ubicacion.calle, r.ubicacion.entre1, r.ubicacion.entre2, r.ubicacion.colonia), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
        BotonPrincipal("Ver seguimiento", alPulsar = alSeguimiento, icono = Icons.AutoMirrored.Filled.ListAlt)
        Spacer(Modifier.height(10.dp))
        BotonSecundario("Compartir", icono = Icons.Filled.Share, alPulsar = {
            val texto = "Reporté «${r.incidencia?.nombre ?: "un problema"}» al municipio de Celaya" + (r.folio?.let { " (folio $it)" } ?: "") + ". Ubicación: ${r.ubicacion.mapsUrl}"
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        Spacer(Modifier.height(10.dp))
        BotonSecundario("Volver al inicio", alPulsar = alInicio, icono = Icons.Filled.Home)
    }
}

@Composable
fun GuardadoSinSenal(alMisReportes: () -> Unit, alInicio: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(110.dp).clip(RoundedCornerShape(36.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(54.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("Sin señal, pero no se perdió", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text("Tu reporte quedó guardado en el teléfono. Cuando vuelva el internet lo analizamos y te avisamos para que lo revises y lo envíes.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
        BotonPrincipal("Ver mis reportes", alPulsar = alMisReportes, icono = Icons.AutoMirrored.Filled.ListAlt)
        Spacer(Modifier.height(10.dp))
        BotonSecundario("Volver al inicio", alPulsar = alInicio, icono = Icons.Filled.Home)
    }
}
