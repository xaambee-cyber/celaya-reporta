package mx.celayareporta.app.ui.componentes

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import mx.celayareporta.app.ui.tema.ColoresEstatus
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta

@Composable
fun Encabezado(
    titulo: String,
    alVolver: (() -> Unit)? = null,
    subtitulo: String? = null,
    acciones: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alVolver != null) {
            IconButton(onClick = alVolver, modifier = Modifier.size(LocalAccesibilidad.current.toque)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
        } else Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        acciones()
    }
}

/** Botón principal: guinda, grande, con "resorte" al presionarlo y vibración suave. */
@Composable
fun BotonPrincipal(
    texto: String,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    cargando: Boolean = false,
    colorFondo: Color = MaterialTheme.colorScheme.primary,
    colorTexto: Color = MaterialTheme.colorScheme.onPrimary,
    destacado: Boolean = false,
) {
    val acc = LocalAccesibilidad.current
    val haptica = LocalHapticFeedback.current
    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()
    val escala by animateFloatAsState(
        if (presionado && !acc.reducirMovimiento) 0.96f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "escala",
    )
    val activo = habilitado && !cargando
    Surface(
        modifier = modifier.fillMaxWidth().heightIn(min = acc.botonAlto).scale(escala)
            .clip(RoundedCornerShape(20.dp))
            .let { if (destacado && activo) it.brillo(intensidad = 0.22f, ms = 1300, pausa = 2600) else it }
            .clickable(interaccion, indication = androidx.compose.material3.ripple(), enabled = activo, role = Role.Button) {
                haptica.performHapticFeedback(HapticFeedbackType.LongPress)
                alPulsar()
            },
        shape = RoundedCornerShape(20.dp),
        color = if (activo) colorFondo else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (activo) colorTexto else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (acc.altoContraste) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (cargando) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
            } else if (icono != null) {
                Icon(icono, contentDescription = null, modifier = Modifier.size(if (acc.modoFacil) 28.dp else 24.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(texto, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun BotonSecundario(texto: String, alPulsar: () -> Unit, modifier: Modifier = Modifier, icono: ImageVector? = null, habilitado: Boolean = true) {
    val acc = LocalAccesibilidad.current
    Surface(
        modifier = modifier.fillMaxWidth().heightIn(min = acc.toque + 4.dp).clip(RoundedCornerShape(18.dp))
            .clickable(enabled = habilitado, role = Role.Button, onClick = alPulsar),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(if (acc.altoContraste) 2.dp else 1.5.dp, if (habilitado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (icono != null) {
                Icon(icono, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(texto, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, alPulsar: (() -> Unit)? = null, relleno: PaddingValues = PaddingValues(18.dp), contenido: @Composable ColumnScope.() -> Unit) {
    val acc = LocalAccesibilidad.current
    val forma = RoundedCornerShape(24.dp)
    val interaccion = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier.fillMaxWidth()
            .let { if (alPulsar != null) it.presionable(interaccion) else it }
            .sombraCalida(forma)
            .clip(forma)
            .let { if (alPulsar != null) it.clickable(interaccion, indication = androidx.compose.material3.ripple(), onClick = alPulsar) else it },
        shape = forma,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(acc.borde, if (acc.altoContraste) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(relleno), content = contenido)
    }
}

/** Texto chico en mayúsculas para rotular secciones ("QUÉ", "DÓNDE"…). */
@Composable
fun Rotulo(texto: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(texto.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, modifier = modifier)
}

@Composable
fun ChipEstatus(texto: String, estatus: Int?, estado: String = "", modifier: Modifier = Modifier) {
    val fondo by androidx.compose.animation.animateColorAsState(ColoresEstatus.fondo(estatus, estado), tween(400), label = "fondo")
    val frente by androidx.compose.animation.animateColorAsState(ColoresEstatus.texto(estatus, estado), tween(400), label = "frente")
    val vivo = estado != "fallido" && (estatus == 1 || estatus == 2)
    val pulso by mx.celayareporta.app.ui.fondo.rememberPulso(1800)
    Row(
        modifier.clip(RoundedCornerShape(99.dp)).background(fondo).padding(start = 10.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
            .semantics { contentDescription = "Estado: $texto" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(10.dp)) {
            val r = size.minDimension / 2
            if (vivo) drawCircle(frente, radius = r * (0.6f + pulso * 1.1f), alpha = (1f - pulso) * 0.45f)
            drawCircle(frente, radius = r * 0.6f)
        }
        Spacer(Modifier.width(6.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium, color = frente, fontWeight = FontWeight.Bold)
    }
}

enum class TipoAviso { INFO, ALERTA, ERROR, EXITO }

@Composable
fun Aviso(texto: String, tipo: TipoAviso = TipoAviso.INFO, titulo: String? = null, modifier: Modifier = Modifier, accion: (@Composable () -> Unit)? = null) {
    val (fondo, frente, icono) = when (tipo) {
        TipoAviso.INFO -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Filled.Info)
        TipoAviso.ALERTA -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Filled.Warning)
        TipoAviso.ERROR -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Icons.Filled.Warning)
        TipoAviso.EXITO -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Filled.CheckCircle)
    }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = fondo, contentColor = frente) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(icono, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    if (titulo != null) Text(titulo, style = MaterialTheme.typography.titleSmall)
                    Text(texto, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (accion != null) {
                Spacer(Modifier.size(12.dp))
                accion()
            }
        }
    }
}

/** Fila de lista con ícono, título, subtítulo y flecha. */
@Composable
fun FilaAccion(titulo: String, alPulsar: () -> Unit, icono: ImageVector? = null, subtitulo: String? = null, colorIcono: Color = MaterialTheme.colorScheme.primary, final: (@Composable () -> Unit)? = null) {
    val acc = LocalAccesibilidad.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = acc.toque + 12.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = alPulsar)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(colorIcono.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(icono, contentDescription = null, tint = colorIcono)
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (final != null) final() else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun BarraPlazo(dia: Int, de: Int, fraccion: Float, vencido: Boolean) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Plazo estimado", style = MaterialTheme.typography.titleSmall)
            Text(if (vencido) "Superó el plazo de ~$de días" else "día $dia de ~$de", style = MaterialTheme.typography.bodySmall, color = if (vencido) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(8.dp))
        val reducido = LocalAccesibilidad.current.reducirMovimiento
        val avance = remember { androidx.compose.animation.core.Animatable(if (reducido) fraccion else 0f) }
        LaunchedEffect(fraccion) { avance.animateTo(fraccion, tween(1100, delayMillis = 250, easing = Enfatizada)) }
        val pista = MaterialTheme.colorScheme.surfaceVariant
        val colores = if (vencido) listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error) else listOf(Paleta.Dorado, Paleta.DoradoTexto)
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
            drawRoundRect(pista, cornerRadius = r)
            val w = size.width * avance.value.coerceIn(0f, 1f)
            if (w > 0f) drawRoundRect(Brush.horizontalGradient(colores, 0f, w.coerceAtLeast(1f)), size = androidx.compose.ui.geometry.Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
        }
    }
}

@Composable
fun Cargando(texto: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PalomaCargando(texto)
    }
}

/** Sombra corta y cálida (guinda) que separa la tarjeta del fondo con trama. */
@Composable
fun Modifier.sombraCalida(forma: androidx.compose.ui.graphics.Shape, alto: androidx.compose.ui.unit.Dp = 3.dp): Modifier {
    val acc = LocalAccesibilidad.current
    if (acc.altoContraste || acc.oscuro) return this
    return this.shadow(alto, forma, clip = false, ambientColor = Paleta.Guinda700.copy(alpha = 0.10f), spotColor = Paleta.Guinda700.copy(alpha = 0.16f))
}
