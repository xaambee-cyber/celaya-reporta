package mx.celayareporta.app.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import mx.celayareporta.app.ui.tema.Montserrat
import mx.celayareporta.app.ui.tema.Paleta

/** Cuánto se ve de cada parte del logo (0 = nada, 1 = completo). */
@Immutable
data class AnimLogo(
    val ave: Float = 1f,
    val simbolo: Float = 1f,
    val rama: Float = 1f,
    val texto: Float = 1f,
    val lema: Float = 1f,
    val gobierno: Float = 1f,
) {
    companion object {
        val COMPLETO = AnimLogo()
    }
}

private class PiezaLista(val pieza: Pieza, val trazo: Path, val caja: Rect)

private val piezasListas: List<PiezaLista> by lazy {
    LogoCelaya.piezas.map { p ->
        val path = PathParser().parsePathString(p.trazo).toPath()
        PiezaLista(p, path, path.getBounds())
    }
}

/** Rebote al final (easeOutBack): las piezas llegan, se pasan un poco y se acomodan. */
private fun rebote(t: Float): Float {
    if (t <= 0f) return 0f
    if (t >= 1f) return 1f
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

private fun suave(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return 1f - (1f - x) * (1f - x) * (1f - x)
}

/**
 * El logo OFICIAL de Celaya, dibujado con sus trazos originales.
 * @param soloSimbolo ave + C + rama, sin texto (para espacios chicos).
 * @param monocromo un solo color (por ejemplo, blanco sobre guinda).
 */
@Composable
fun LogoOficial(modifier: Modifier = Modifier, anim: AnimLogo = AnimLogo.COMPLETO, soloSimbolo: Boolean = false, monocromo: Color? = null) {
    val ancho = if (soloSimbolo) LogoCelaya.ANCHO_SIMBOLO else LogoCelaya.ANCHO
    Canvas(
        modifier.aspectRatio(ancho / LogoCelaya.ALTO).semantics {
            contentDescription = "Logo del Gobierno Municipal de Celaya 2024–2027, es la esperanza"
        },
    ) {
        val k = size.width / ancho
        withTransform({ scale(k, k, pivot = Offset.Zero) }) {
            for (p in piezasListas) {
                if (soloSimbolo && p.pieza.rol in setOf(Rol.TEXTO_CELAYA, Rol.LEMA, Rol.GOBIERNO)) continue
                dibujarPieza(p, anim, monocromo)
            }
        }
    }
}

private fun DrawScope.dibujarPieza(p: PiezaLista, a: AnimLogo, monocromo: Color?) {
    val color = monocromo ?: p.pieza.color
    val c = p.caja
    when (p.pieza.rol) {
        // El ave dorada aparece como una pincelada de izquierda a derecha.
        Rol.AVE -> {
            val t = suave(a.ave)
            if (t <= 0f) return
            clipRect(c.left - 2, c.top - 2, c.left + (c.width + 4) * t, c.bottom + 2) { drawPath(p.trazo, color) }
        }
        // Las 5 piezas guinda de la C llegan escalonadas, con rebote.
        Rol.SIMBOLO -> {
            val i = piezasListas.filter { it.pieza.rol == Rol.SIMBOLO }.indexOf(p)
            val t = rebote((a.simbolo * 6f - i).coerceIn(0f, 1f))
            if (t <= 0f) return
            scale(t, t, pivot = c.center) { drawPath(p.trazo, color.copy(alpha = color.alpha * t.coerceIn(0f, 1f))) }
        }
        // La rama brota desde su base (abajo a la derecha) y se endereza.
        Rol.RAMA -> {
            val t = rebote(a.rama)
            if (t <= 0f) return
            val base = Offset(c.right, c.bottom)
            rotate(degrees = -28f * (1f - t), pivot = base) {
                scale(t, t, pivot = base) { drawPath(p.trazo, color) }
            }
        }
        // "Celaya" se escribe de izquierda a derecha.
        Rol.TEXTO_CELAYA -> {
            val t = suave(a.texto)
            if (t <= 0f) return
            clipRect(c.left - 2, c.top - 2, c.left + (c.width + 4) * t, c.bottom + 2) { drawPath(p.trazo, color) }
        }
        // "es la esperanza" sube y aparece.
        Rol.LEMA -> {
            val t = suave(a.lema)
            if (t <= 0f) return
            translate(top = 14f * (1f - t)) { drawPath(p.trazo, color.copy(alpha = color.alpha * t)) }
        }
        Rol.GOBIERNO -> {
            val t = suave(a.gobierno)
            if (t <= 0f) return
            drawPath(p.trazo, color.copy(alpha = color.alpha * t))
        }
    }
}

/**
 * Intro de ~2.6 s con el logo oficial animado por partes:
 *   0.0 pincelada dorada del ave → 0.5 llegan las piezas guinda → 1.0 brota la rama
 *   → 1.3 se escribe "Celaya" → 1.8 "es la esperanza" → 2.0 "Gobierno 2024–2027"
 *   → 2.2 nombre de la app. Un toque la salta. Respeta "reducir movimiento".
 */
@Composable
fun IntroLogo(reducirMovimiento: Boolean, alTerminar: () -> Unit) {
    val fin = rememberUpdatedState(alTerminar)
    val reloj = remember { Animatable(if (reducirMovimiento) 1f else 0f) }
    val total = 2600f

    LaunchedEffect(Unit) {
        if (reducirMovimiento) {
            delay(700)
        } else {
            reloj.animateTo(1f, tween(total.toInt(), easing = LinearEasing))
            delay(250)
        }
        fin.value()
    }

    val ms = reloj.value * total
    fun tramo(desde: Float, dura: Float) = ((ms - desde) / dura).coerceIn(0f, 1f)
    val anim = AnimLogo(
        ave = tramo(0f, 600f),
        simbolo = tramo(450f, 700f),
        rama = tramo(1000f, 450f),
        texto = tramo(1250f, 550f),
        lema = tramo(1750f, 400f),
        gobierno = tramo(1950f, 350f),
    )
    val nombre = FastOutSlowInEasing.transform(tramo(2150f, 400f))

    Box(
        Modifier.fillMaxSize().background(Color(0xFFFFFDF9))
            .clickable(remember { MutableInteractionSource() }, indication = null) { fin.value() }
            .semantics { contentDescription = "Celaya Reporta. Toca para continuar." },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
            LogoOficial(Modifier.fillMaxWidth(), anim)
            Spacer(Modifier.height(36.dp))
            Text(
                "Celaya Reporta",
                fontFamily = Montserrat,
                fontWeight = FontWeight(800),
                fontSize = 30.sp,
                color = Paleta.Guinda700,
                modifier = Modifier.alpha(nombre).padding(top = ((1f - nombre) * 10f).dp),
            )
            Text(
                "Reporte ciudadano inteligente",
                fontSize = 16.sp,
                color = Paleta.DoradoTexto,
                modifier = Modifier.alpha(nombre),
            )
        }
        Text(
            "Hackathon Celaya Innova 2026",
            color = Paleta.Gris.copy(alpha = nombre),
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp),
        )
    }
}
