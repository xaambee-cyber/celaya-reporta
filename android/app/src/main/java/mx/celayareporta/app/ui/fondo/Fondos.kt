package mx.celayareporta.app.ui.fondo

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.R
import mx.celayareporta.app.ui.componentes.Enfatizada
import mx.celayareporta.app.ui.intro.LogoCelaya
import mx.celayareporta.app.ui.intro.Rol
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta
import kotlin.math.hypot
import kotlin.math.max

/**
 * Las piezas del logo oficial como formas sueltas (misma geometría, solo se recolocan),
 * para usarlas en fondos, confeti y la paloma que acompaña el seguimiento.
 */
object FormasCelaya {
    class Forma(val trazo: Path, val ancho: Float, val alto: Float)

    private fun normalizar(d: String): Forma {
        val p = PathParser().parsePathString(d).toPath()
        val b = p.getBounds()
        p.translate(Offset(-b.left, -b.top))
        return Forma(p, b.width, b.height)
    }

    private fun trazo(rol: Rol) = LogoCelaya.piezas.first { it.rol == rol }.trazo

    val ave: Forma by lazy { normalizar(trazo(Rol.AVE)) }
    val rama: Forma by lazy { normalizar(trazo(Rol.RAMA)) }
    val piezasC: List<Forma> by lazy { LogoCelaya.piezas.filter { it.rol == Rol.SIMBOLO }.map { normalizar(it.trazo) } }

    /** Ave y rama juntas, en su posición del logo: la paloma que lleva la rama. */
    class Paloma(val ave: Path, val rama: Path, val caja: Rect)

    val paloma: Paloma by lazy {
        val a = PathParser().parsePathString(trazo(Rol.AVE)).toPath()
        val r = PathParser().parsePathString(trazo(Rol.RAMA)).toPath()
        val ba = a.getBounds()
        val br = r.getBounds()
        val caja = Rect(minOf(ba.left, br.left), minOf(ba.top, br.top), maxOf(ba.right, br.right), maxOf(ba.bottom, br.bottom))
        a.translate(Offset(-caja.left, -caja.top))
        r.translate(Offset(-caja.left, -caja.top))
        Paloma(a, r, Rect(0f, 0f, caja.width, caja.height))
    }
}

/** Dibuja [f] con [ancho] px, centrada en [centro] y girada [grados]. */
fun DrawScope.dibujarForma(f: FormasCelaya.Forma, centro: Offset, ancho: Float, color: Color, grados: Float = 0f, alpha: Float = 1f) {
    val k = ancho / f.ancho
    val alto = f.alto * k
    withTransform({
        translate(centro.x - ancho / 2f, centro.y - alto / 2f)
        rotate(grados, pivot = Offset(ancho / 2f, alto / 2f))
        scale(k, k, pivot = Offset.Zero)
    }) { drawPath(f.trazo, color, alpha = alpha) }
}

/** La paloma oficial (ave dorada + rama verde) con [ancho] px, centrada en [centro]. */
fun DrawScope.dibujarPaloma(
    centro: Offset,
    ancho: Float,
    grados: Float = 0f,
    colorAve: Color = Paleta.Dorado,
    colorRama: Color = Paleta.Olivo,
    alpha: Float = 1f,
    espejo: Boolean = false,
) {
    val p = FormasCelaya.paloma
    val k = ancho / p.caja.width
    val alto = p.caja.height * k
    withTransform({
        translate(centro.x - ancho / 2f, centro.y - alto / 2f)
        rotate(grados, pivot = Offset(ancho / 2f, alto / 2f))
        if (espejo) scale(-1f, 1f, pivot = Offset(ancho / 2f, alto / 2f))
        scale(k, k, pivot = Offset.Zero)
    }) {
        drawPath(p.ave, colorAve, alpha = alpha)
        drawPath(p.rama, colorRama, alpha = alpha)
    }
}

// ---------------------------------------------------------------- grano

/** Ruido fino (motas con transparencia al azar): le quita lo "plano" a los fondos. */
private val granoBitmap: ImageBitmap by lazy {
    val n = 112
    val rnd = java.util.Random(26_11_2026)
    val px = IntArray(n * n) { (rnd.nextInt(255) shl 24) or 0xFFFFFF }
    android.graphics.Bitmap.createBitmap(px, n, n, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}
private val granoBrush: ShaderBrush by lazy { ShaderBrush(ImageShader(granoBitmap, TileMode.Repeated, TileMode.Repeated)) }

fun DrawScope.grano(color: Color, alpha: Float) {
    drawRect(granoBrush, alpha = alpha, colorFilter = ColorFilter.tint(color, BlendMode.SrcIn))
}

/** Una "luz" difusa: degradado radial que se desvanece. */
fun DrawScope.luz(centro: Offset, radio: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), centro, radio), radio, centro)
}

// ---------------------------------------------------------------- fondos de pantalla

enum class Fondo {
    /** Crema con luz dorada y una trama de palomas que viaja muy despacio (inicio, ajustes). */
    PALOMAS,

    /** Las calles reales del centro de Celaya, que se revelan desde el Jardín (reportes, cerca). */
    CIUDAD,

    /** Solo luz y grano (pantallas de trabajo: revisar, escribir, guías). */
    SUAVE,
}

/** Base común: color de fondo + dos luces + grano. Con alto contraste queda liso. */
@Composable
fun Modifier.fondoSuave(tinte: Color? = null): Modifier {
    val acc = LocalAccesibilidad.current
    val fondo = MaterialTheme.colorScheme.background
    if (acc.altoContraste) return this.drawWithCache { onDrawBehind { drawRect(fondo) } }
    val oscuro = acc.oscuro
    return this.drawWithCache {
        val r = size.maxDimension
        onDrawBehind {
            drawRect(fondo)
            luz(Offset(size.width * 0.05f, -size.height * 0.02f), r * 0.75f, Paleta.Dorado.copy(alpha = if (oscuro) 0.10f else 0.22f))
            luz(Offset(size.width * 1.05f, size.height * 0.98f), r * 0.7f, Paleta.Guinda500.copy(alpha = if (oscuro) 0.20f else 0.09f))
            if (tinte != null) luz(Offset(size.width * 0.85f, size.height * 0.05f), r * 0.55f, tinte.copy(alpha = if (oscuro) 0.16f else 0.18f))
            grano(if (oscuro) Color.White else Color.Black, if (oscuro) 0.05f else 0.045f)
        }
    }
}

@Composable
fun FondoCelaya(fondo: Fondo, modifier: Modifier = Modifier, tinte: Color? = null, contenido: @Composable BoxScope.() -> Unit) {
    val acc = LocalAccesibilidad.current
    Box(modifier.fillMaxSize().fondoSuave(tinte)) {
        if (!acc.altoContraste) when (fondo) {
            Fondo.PALOMAS -> CapaPalomas(Modifier.matchParentSize())
            Fondo.CIUDAD -> CapaCiudad(Modifier.matchParentSize())
            Fondo.SUAVE -> Unit
        }
        contenido()
    }
}

@Composable
private fun derivaInfinita(ms: Int, activa: Boolean): State<Float> {
    if (!activa) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label = "deriva").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)), label = "t")
}

/**
 * Trama de palomas y ramas en diagonal. Se dibuja UNA vez y solo se mueve la capa
 * (graphicsLayer), así que la deriva no cuesta redibujar cada cuadro.
 */
@Composable
fun CapaPalomas(modifier: Modifier = Modifier, color: Color? = null, densidad: Float = 1f) {
    val acc = LocalAccesibilidad.current
    val t by derivaInfinita(70_000, !acc.reducirMovimiento)
    val tono = color ?: if (acc.oscuro) Paleta.Dorado.copy(alpha = 0.07f) else Paleta.DoradoTexto.copy(alpha = 0.085f)
    val tonoRama = if (acc.oscuro) Paleta.OlivoClaro.copy(alpha = 0.05f) else Paleta.Olivo.copy(alpha = 0.06f)
    Canvas(
        modifier.graphicsLayer {
            val celdaW = 136.dp.toPx() / densidad
            val celdaH = 116.dp.toPx() / densidad
            translationX = -t * celdaW
            translationY = -t * celdaH * 2f
        },
    ) {
        val celdaW = 136.dp.toPx() / densidad
        val celdaH = 116.dp.toPx() / densidad
        val filas = (size.height / celdaH).toInt() + 4
        val cols = (size.width / celdaW).toInt() + 3
        for (f in -1..filas) for (c in -1..cols) {
            val x = c * celdaW + if (f % 2 == 0) 0f else celdaW / 2f
            val y = f * celdaH
            if ((f * 7 + c * 3) % 5 == 0) {
                dibujarForma(FormasCelaya.rama, Offset(x, y), 16.dp.toPx(), tonoRama, grados = 24f)
            } else {
                dibujarPaloma(Offset(x, y), 34.dp.toPx(), grados = -10f, colorAve = tono, colorRama = tono)
            }
        }
    }
}

// ---------------------------------------------------------------- calles del centro

/** Calles del centro de Celaya (OpenStreetMap), 1000 × 1750 unidades, Jardín al centro. */
object MapaCentro {
    const val ANCHO = 1000f
    const val ALTO = 1750f
    @Volatile private var cache: Path? = null

    fun trazo(ctx: Context): Path = cache ?: synchronized(this) {
        cache ?: PathParser().parsePathString(ctx.resources.openRawResource(R.raw.centro_celaya).bufferedReader().use { it.readText() }).toPath().also { cache = it }
    }
}

@Composable
fun CapaCiudad(modifier: Modifier = Modifier, revelar: Boolean = true, color: Color? = null, centroY: Float = 0.42f) {
    val acc = LocalAccesibilidad.current
    val ctx = LocalContext.current
    val trazo = remember { MapaCentro.trazo(ctx) }
    val revela = remember { Animatable(if (revelar && !acc.reducirMovimiento) 0f else 1f) }
    LaunchedEffect(Unit) { revela.animateTo(1f, tween(1600, easing = Enfatizada)) }
    val linea = color ?: if (acc.oscuro) Color.White.copy(alpha = 0.075f) else Paleta.Guinda700.copy(alpha = 0.085f)
    val anillo = if (acc.oscuro) Paleta.Dorado.copy(alpha = 0.22f) else Paleta.Dorado.copy(alpha = 0.45f)
    Canvas(modifier) {
        val k = max(size.width / MapaCentro.ANCHO, size.height / MapaCentro.ALTO) * 1.05f
        val jardin = Offset(size.width / 2f, size.height * centroY)
        val ox = jardin.x - MapaCentro.ANCHO / 2f * k
        val oy = jardin.y - MapaCentro.ALTO / 2f * k
        val radio = hypot(size.width, size.height) * revela.value
        val circulo = Path().apply { addOval(Rect(jardin, radio)) }
        clipPath(circulo) {
            withTransform({
                translate(ox, oy)
                scale(k, k, pivot = Offset.Zero)
            }) {
                drawPath(trazo, linea, style = Stroke(width = 1.1.dp.toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        // El Jardín Principal: tres anillos dorados.
        for (i in 1..3) drawCircle(anillo, radius = (5 + i * 9).dp.toPx() * revela.value, center = jardin, alpha = 0.55f / i, style = Stroke(1.dp.toPx()))
        drawCircle(anillo, radius = 3.dp.toPx(), center = jardin)
    }
}

// ---------------------------------------------------------------- guinda (tarjetas héroe)

/** Degradado guinda con luz dorada, arcos concéntricos y grano. Para tarjetas héroe. */
fun Modifier.fondoGuinda(arcos: Boolean = true): Modifier = this.drawWithCache {
    val degradado = Brush.linearGradient(listOf(Paleta.Guinda500, Paleta.Guinda700, Paleta.Guinda900), Offset.Zero, Offset(size.width, size.height))
    val r = size.maxDimension
    onDrawBehind {
        drawRect(degradado)
        luz(Offset(size.width * 0.12f, size.height * 0.05f), r * 0.6f, Paleta.Dorado.copy(alpha = 0.26f))
        if (arcos) {
            val c = Offset(size.width * 1.02f, size.height * 1.05f)
            for (i in 1..7) drawCircle(Paleta.Dorado, radius = r * 0.13f * i, center = c, alpha = 0.16f - i * 0.016f, style = Stroke(1.dp.toPx()))
        }
        grano(Color.White, 0.06f)
    }
}

/** Onda que pulsa sin fin (anillos que crecen y se desvanecen). */
@Composable
fun rememberPulso(ms: Int = 2400): State<Float> {
    val acc = LocalAccesibilidad.current
    if (acc.reducirMovimiento) return remember { mutableFloatStateOf(0.35f) }
    return rememberInfiniteTransition(label = "pulso").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "p")
}
