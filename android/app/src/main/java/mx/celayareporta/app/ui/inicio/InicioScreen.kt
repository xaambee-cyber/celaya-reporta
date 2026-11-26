package mx.celayareporta.app.ui.inicio

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.FilaAccion
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.guia.PasoGuia
import mx.celayareporta.app.ui.guia.objetivoGuia
import androidx.compose.ui.draw.alpha
import mx.celayareporta.app.ui.intro.LogoOficial
import mx.celayareporta.app.ui.tema.Paleta

val PASOS_GUIA_INICIO = listOf(
    PasoGuia("reportar", "Reporta con una foto", "Toca aquí, apunta al problema y toma la foto. La app reconoce qué es y a quién le toca."),
    PasoGuia("texto", "¿Sin foto?", "Si ya no estás en el lugar o prefieres no tomar foto, escríbelo o díctalo con tu voz."),
    PasoGuia("mis", "Tus reportes", "Aquí ves tus folios y en qué va cada uno: Recibido, En proceso o Resuelto."),
    PasoGuia("cerca", "Cerca de ti", "Mira lo que ya reportaron tus vecinos y súmate en vez de repetirlo."),
    PasoGuia("guias", "Agua, luz y emergencias", "Fugas, luz de casa o una emergencia no los atiende el municipio. Aquí te decimos a quién llamar."),
    PasoGuia("ajustes", "Para todos", "Letra grande, leer en voz alta, alto contraste y modo oscuro. Puedes ver esta guía otra vez desde aquí."),
)

data class ResumenInicio(val abiertos: Int = 0, val resueltos: Int = 0, val sinSenal: Int = 0, val listos: Int = 0, val demo: Boolean = false)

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
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())) {
        // Barra con el logo oficial (siempre sobre blanco, también en modo oscuro).
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 8.dp, vertical = 6.dp)) {
                LogoOficial(Modifier.width(150.dp))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = alAyuda) { Icon(Icons.AutoMirrored.Filled.HelpOutline, "Ver la guía", tint = MaterialTheme.colorScheme.primary) }
            IconButton(onClick = alAjustes, modifier = Modifier.objetivoGuia("ajustes")) { Icon(Icons.Filled.Settings, "Ajustes y accesibilidad", tint = MaterialTheme.colorScheme.primary) }
        }
        // Tarjeta guinda con el llamado principal.
        Box(
            Modifier.padding(horizontal = 16.dp).padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp))
                .background(Brush.linearGradient(listOf(Paleta.Guinda500, Paleta.Guinda700, Paleta.Guinda900)))
                .padding(22.dp),
        ) {
            // Símbolo oficial en marca de agua.
            LogoOficial(Modifier.align(Alignment.TopEnd).width(96.dp).alpha(0.16f), soloSimbolo = true, monocromo = Color.White)
            Column {
                Text(if (resumen.demo) "CELAYA REPORTA · DEMOSTRACIÓN" else "CELAYA REPORTA", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE8CF9C))
                Spacer(Modifier.height(10.dp))
                Text("¿Viste algo que hay que arreglar?", style = MaterialTheme.typography.headlineLarge, color = Color.White, modifier = Modifier.semantics { heading() })
                Text("Una foto basta. Nosotros lo mandamos al área correcta.", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.88f), modifier = Modifier.padding(top = 6.dp))
            }
        }

        Column(Modifier.padding(horizontal = 16.dp).padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BotonPrincipal("Reportar con foto", alPulsar = alReportar, icono = Icons.Filled.CameraAlt, modifier = Modifier.objetivoGuia("reportar"))
            BotonSecundario("Escribir o dictar", alPulsar = alTexto, icono = Icons.Filled.Keyboard, modifier = Modifier.objetivoGuia("texto"))

            if (resumen.sinSenal + resumen.listos > 0) {
                Tarjeta(alPulsar = alMisReportes) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (resumen.listos > 0) "Tienes ${resumen.listos} reporte(s) listo(s) para revisar y enviar"
                            else "${resumen.sinSenal} reporte(s) esperando señal",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }

            Tarjeta(relleno = androidx.compose.foundation.layout.PaddingValues(6.dp), modifier = Modifier.objetivoGuia("mis")) {
                FilaAccion(
                    "Mis reportes",
                    alPulsar = alMisReportes,
                    icono = Icons.AutoMirrored.Filled.ListAlt,
                    subtitulo = when {
                        resumen.abiertos + resumen.resueltos == 0 -> "Aún no has reportado nada"
                        else -> "${resumen.abiertos} en curso · ${resumen.resueltos} resueltos"
                    },
                )
            }
            Tarjeta(relleno = androidx.compose.foundation.layout.PaddingValues(6.dp), modifier = Modifier.objetivoGuia("cerca")) {
                FilaAccion("Cerca de ti", alPulsar = alCerca, icono = Icons.Filled.NearMe, subtitulo = "Lo que ya reportaron tus vecinos")
            }
            Tarjeta(relleno = androidx.compose.foundation.layout.PaddingValues(6.dp), modifier = Modifier.objetivoGuia("guias")) {
                FilaAccion("Agua, luz y emergencias", alPulsar = alGuias, icono = Icons.Filled.SupportAgent, subtitulo = "JUMAPA · CFE · 911", colorIcono = Paleta.Rojo)
            }
            Text(
                "Tus reportes llegan al Sistema de Atención Ciudadana (SIAC) del municipio. Tus datos de contacto son opcionales y la IA nunca los ve.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp).navigationBarsPadding(),
            )
        }
    }
}
