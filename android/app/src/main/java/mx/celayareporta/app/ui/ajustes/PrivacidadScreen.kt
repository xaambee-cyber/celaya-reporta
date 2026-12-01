package mx.celayareporta.app.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.componentes.Encabezado
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.componentes.entrada
import mx.celayareporta.app.ui.fondo.fondoSuave

/**
 * Aviso de privacidad DENTRO de la app (funciona sin internet). El mismo texto vive en
 * iOS (PrivacidadView.swift) y en la página /privacidad del puente: si cambias uno,
 * cambia los tres. Es una PROPUESTA para que el municipio la revise y la adopte.
 */
object AvisoPrivacidad {
    const val VERSION = "1.0 · diciembre de 2026"

    data class Seccion(val icono: ImageVector, val titulo: String, val parrafos: List<String>)

    const val RESUMEN = "Usamos lo mínimo para que tu reporte llegue a quien lo arregla. Tus datos de contacto son opcionales, viajan cifrados y se borran en cuanto hay folio."

    val secciones = listOf(
        Seccion(Icons.Filled.AccountBalance, "Quién es el responsable", listOf(
            "El Municipio de Celaya, Guanajuato, a través de la dependencia que opere el Sistema de Atención Ciudadana (SIAC), es responsable del tratamiento de los datos que se registran con esta app.",
        )),
        Seccion(Icons.Filled.Inventory2, "Qué datos usamos", listOf(
            "La foto del problema. Antes de salir del teléfono se difuminan los rostros y las placas.",
            "La ubicación del problema y la descripción que escribes o dictas.",
            "Solo si tú lo decides: nombre, domicilio, teléfono y correo.",
            "Un identificador técnico del teléfono para que solo tú veas tus reportes. No pedimos CURP, INE ni ningún documento.",
        )),
        Seccion(Icons.Filled.TrackChanges, "Para qué", listOf(
            "Registrar tu reporte en el SIAC y enviarlo a la dependencia que corresponde.",
            "Que la cuadrilla llegue al punto exacto y vea la foto.",
            "Avisarte cómo va tu reporte y preguntarte, al final, cómo te atendieron.",
            "Con datos sin nombre, sacar estadísticas para mejorar los servicios.",
        )),
        Seccion(Icons.Filled.AutoAwesome, "Inteligencia artificial", listOf(
            "La foto y la descripción se envían a un servicio de inteligencia artificial (Google Gemini) solo para saber qué problema es y a quién le toca. Nunca recibe tus datos de contacto.",
            "La IA propone y tú decides: puedes cambiar cualquier dato antes de enviar.",
        )),
        Seccion(Icons.Filled.Share, "Con quién se comparte", listOf(
            "Solo con el SIAC del Municipio de Celaya. No se venden ni se ceden a nadie más. La página que abre la cuadrilla muestra la foto y el lugar, sin tus datos.",
        )),
        Seccion(Icons.Filled.Schedule, "Cuánto tiempo", listOf(
            "Tus datos de contacto se borran del servidor en cuanto el SIAC da el folio.",
            "Las fotos se borran a los 120 días.",
            "El reporte registrado en el SIAC se conserva según las reglas del municipio.",
        )),
        Seccion(Icons.Filled.VerifiedUser, "Tus derechos", listOf(
            "Puedes pedir acceso, corrección, cancelación u oposición (derechos ARCO) ante la Unidad de Transparencia del Municipio de Celaya.",
            "Desde Ajustes → Borrar mis datos desvinculas este teléfono de tus reportes y se borran tus fotos.",
        )),
        Seccion(Icons.Filled.Description, "Fundamento", listOf(
            "Ley General de Protección de Datos Personales en Posesión de Sujetos Obligados (DOF 20-mar-2025) y Ley de Protección de Datos Personales en Posesión de Sujetos Obligados para el Estado de Guanajuato.",
            "Si este aviso cambia, te lo diremos en la app.",
        )),
    )
}

@Composable
fun PrivacidadScreen(alVolver: () -> Unit) {
    Column(Modifier.fillMaxSize().fondoSuave()) {
        Encabezado("Aviso de privacidad", alVolver)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Tarjeta(Modifier.entrada(0)) {
                Titulo(Icons.Filled.PrivacyTip, "En corto", MaterialTheme.colorScheme.primary)
                Text(AvisoPrivacidad.RESUMEN, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
            }
            AvisoPrivacidad.secciones.forEachIndexed { i, s ->
                Tarjeta(Modifier.entrada(minOf(i + 1, 6))) {
                    Titulo(s.icono, s.titulo)
                    s.parrafos.forEach { p ->
                        Text(p, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Text(
                "Versión ${AvisoPrivacidad.VERSION}. Texto propuesto por el equipo de Celaya Reporta para que el municipio lo revise y lo adopte.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Titulo(icono: ImageVector, texto: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(texto, style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.semantics { heading() })
    }
}
