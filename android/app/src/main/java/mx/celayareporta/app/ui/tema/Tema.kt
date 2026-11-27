package mx.celayareporta.app.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.celayareporta.app.R

/**
 * Identidad "Celaya es la esperanza". Los tres colores del logo oficial (guinda #A02241,
 * dorado #C69D57, verde #007435) más el guinda oscuro #611232 de la página del hackathon.
 */
object Paleta {
    val Guinda900 = Color(0xFF4A0D24)
    val Guinda700 = Color(0xFF611232)
    val Guinda500 = Color(0xFFA02241)
    val Guinda100 = Color(0xFFF6DCE4)
    val Dorado = Color(0xFFC69D57)
    val DoradoTexto = Color(0xFF85642A)
    val DoradoClaro = Color(0xFFF3E7CF)
    val Olivo = Color(0xFF007435)
    val OlivoClaro = Color(0xFFD3EBDD)
    val Pizarra = Color(0xFF5B6B8C)
    val PizarraClaro = Color(0xFFDDE3EF)
    val Crema = Color(0xFFFBF7F1)
    val Tinta = Color(0xFF1E1A1B)
    val Gris = Color(0xFF6F6A6C)
    val Rojo = Color(0xFFB3261E)
    val RojoClaro = Color(0xFFF9DEDC)
}

private val claro = lightColorScheme(
    primary = Paleta.Guinda700, onPrimary = Color.White,
    primaryContainer = Paleta.Guinda100, onPrimaryContainer = Paleta.Guinda900,
    secondary = Paleta.DoradoTexto, onSecondary = Color.White,
    secondaryContainer = Paleta.DoradoClaro, onSecondaryContainer = Color(0xFF4A3810),
    tertiary = Paleta.Olivo, onTertiary = Color.White,
    tertiaryContainer = Paleta.OlivoClaro, onTertiaryContainer = Color(0xFF1F3612),
    background = Paleta.Crema, onBackground = Paleta.Tinta,
    surface = Color.White, onSurface = Paleta.Tinta,
    surfaceVariant = Color(0xFFF1EAE0), onSurfaceVariant = Color(0xFF5E5759),
    surfaceContainerLow = Color(0xFFF7F1E8), surfaceContainer = Color(0xFFF3ECE2), surfaceContainerHigh = Color(0xFFEDE5DA),
    outline = Color(0xFFD9CFC2), outlineVariant = Color(0xFFE8DFD2),
    error = Paleta.Rojo, onError = Color.White, errorContainer = Paleta.RojoClaro, onErrorContainer = Color(0xFF410E0B),
)

private val oscuro = darkColorScheme(
    primary = Color(0xFFF0A9BD), onPrimary = Paleta.Guinda900,
    primaryContainer = Color(0xFF5C1530), onPrimaryContainer = Color(0xFFFFD9E3),
    secondary = Color(0xFFE2C68A), onSecondary = Color(0xFF3D2E05),
    secondaryContainer = Color(0xFF574416), onSecondaryContainer = Color(0xFFF7E3B8),
    tertiary = Color(0xFFA9D38E), onTertiary = Color(0xFF173106),
    tertiaryContainer = Color(0xFF2F4F1E), onTertiaryContainer = Color(0xFFC6EFAA),
    background = Color(0xFF1A1214), onBackground = Color(0xFFF1E6E8),
    surface = Color(0xFF231A1C), onSurface = Color(0xFFF1E6E8),
    surfaceVariant = Color(0xFF3A2E31), onSurfaceVariant = Color(0xFFD7C5C9),
    surfaceContainerLow = Color(0xFF211819), surfaceContainer = Color(0xFF2A2023), surfaceContainerHigh = Color(0xFF34292C),
    outline = Color(0xFF5A4B4F), outlineVariant = Color(0xFF44383B),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410), errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
)

/** Alto contraste: negro sobre blanco, bordes gruesos, sin grises tenues. */
private val contrasteClaro = claro.copy(
    primary = Paleta.Guinda900, primaryContainer = Color(0xFFFFE3EC), onPrimaryContainer = Color.Black,
    secondary = Color(0xFF5E4410), background = Color.White, surface = Color.White,
    onSurface = Color.Black, onBackground = Color.Black, onSurfaceVariant = Color.Black,
    surfaceVariant = Color(0xFFF2F2F2), outline = Color.Black, outlineVariant = Color(0xFF444444),
)
private val contrasteOscuro = oscuro.copy(
    primary = Color(0xFFFFD6E2), background = Color.Black, surface = Color.Black,
    onSurface = Color.White, onBackground = Color.White, onSurfaceVariant = Color.White,
    surfaceVariant = Color(0xFF1C1C1C), outline = Color.White, outlineVariant = Color(0xFFBBBBBB),
)

@OptIn(ExperimentalTextApi::class)
private fun montserrat(peso: Int) = Font(R.font.montserrat_var, FontWeight(peso), variationSettings = FontVariation.Settings(FontVariation.weight(peso)))

@OptIn(ExperimentalTextApi::class)
val Montserrat = FontFamily(montserrat(500), montserrat(600), montserrat(700), montserrat(800))

private fun tipografia(escala: Float): Typography {
    fun t(tam: Int, alto: Int, peso: FontWeight, familia: FontFamily = Montserrat, espacio: Float = 0f) =
        TextStyle(fontFamily = familia, fontSize = (tam * escala).sp, lineHeight = (alto * escala).sp, fontWeight = peso, letterSpacing = espacio.sp)
    return Typography(
        displayLarge = t(44, 50, FontWeight(800), espacio = -0.8f),
        displayMedium = t(36, 42, FontWeight(800), espacio = -0.6f),
        displaySmall = t(30, 36, FontWeight(800), espacio = -0.4f),
        headlineLarge = t(28, 34, FontWeight(800), espacio = -0.3f),
        headlineMedium = t(24, 30, FontWeight(700), espacio = -0.2f),
        headlineSmall = t(21, 27, FontWeight(700)),
        titleLarge = t(19, 25, FontWeight(700)),
        titleMedium = t(17, 23, FontWeight(700)),
        titleSmall = t(15, 21, FontWeight(700)),
        bodyLarge = t(17, 25, FontWeight.Normal, FontFamily.Default),
        bodyMedium = t(15, 22, FontWeight.Normal, FontFamily.Default),
        bodySmall = t(13, 19, FontWeight.Normal, FontFamily.Default),
        labelLarge = t(16, 20, FontWeight(700)),
        labelMedium = t(13, 17, FontWeight(600), espacio = 0.4f),
        labelSmall = t(12, 16, FontWeight(600), espacio = 0.6f),
    )
}

/** Ajustes de accesibilidad disponibles en toda la app. */
@Immutable
data class Accesibilidad(
    val modoFacil: Boolean = false,
    val altoContraste: Boolean = false,
    val reducirMovimiento: Boolean = false,
    val leerEnVoz: Boolean = false,
    val oscuro: Boolean = false,
    val decir: (String) -> Unit = {},
) {
    /** Alto mínimo de un botón principal. */
    val botonAlto: Dp get() = if (modoFacil) 76.dp else 62.dp
    val toque: Dp get() = if (modoFacil) 56.dp else 48.dp
    val borde: Dp get() = if (altoContraste) 2.dp else 1.dp
}

val LocalAccesibilidad = staticCompositionLocalOf { Accesibilidad() }

/** Colores de estatus (nunca solo color: siempre van con texto e ícono). */
object ColoresEstatus {
    @Composable fun fondo(estatus: Int?, estado: String = ""): Color = when {
        estado in setOf("fallido") -> MaterialTheme.colorScheme.errorContainer
        estatus == 1 -> if (LocalAccesibilidad.current.oscuro) Color(0xFF2E3850) else Paleta.PizarraClaro
        estatus == 2 -> MaterialTheme.colorScheme.secondaryContainer
        estatus == 3 -> MaterialTheme.colorScheme.tertiaryContainer
        estatus == 4 -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    @Composable fun texto(estatus: Int?, estado: String = ""): Color = when {
        estado in setOf("fallido") -> MaterialTheme.colorScheme.onErrorContainer
        estatus == 1 -> if (LocalAccesibilidad.current.oscuro) Color(0xFFD5DEF5) else Color(0xFF2B3753)
        estatus == 2 -> MaterialTheme.colorScheme.onSecondaryContainer
        estatus == 3 -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun CelayaTema(
    modoFacil: Boolean = false,
    altoContraste: Boolean = false,
    reducirMovimiento: Boolean = false,
    leerEnVoz: Boolean = false,
    tema: String = "sistema",
    decir: (String) -> Unit = {},
    contenido: @Composable () -> Unit,
) {
    val oscuroSistema = isSystemInDarkTheme()
    val esOscuro = when (tema) {
        "oscuro" -> true
        "claro" -> false
        else -> oscuroSistema
    }
    val colores: ColorScheme = when {
        altoContraste && esOscuro -> contrasteOscuro
        altoContraste -> contrasteClaro
        esOscuro -> oscuro
        else -> claro
    }
    val acc = Accesibilidad(modoFacil, altoContraste, reducirMovimiento, leerEnVoz, esOscuro, decir)
    CompositionLocalProvider(LocalAccesibilidad provides acc) {
        MaterialTheme(
            colorScheme = colores,
            typography = tipografia(if (modoFacil) 1.18f else 1f),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp),
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(18.dp),
                large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(32.dp),
            ),
        ) {
            // Texto sobre el fondo (fuera de tarjetas): claro en modo oscuro, nunca negro sobre negro.
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides colores.onBackground, content = contenido)
        }
    }
}
