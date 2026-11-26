package mx.celayareporta.app.ui.guias

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.Encabezado
import mx.celayareporta.app.ui.componentes.FilaAccion
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta

fun iconoGuia(id: String): ImageVector = when (id) {
    "911" -> Icons.Filled.LocalFireDepartment
    "cfe" -> Icons.Filled.Bolt
    "jumapa" -> Icons.Filled.WaterDrop
    else -> Icons.AutoMirrored.Filled.MenuBook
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

@Composable
fun GuiasScreen(alVolver: () -> Unit, alAbrir: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Encabezado("Guías y números útiles", alVolver)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("Lo que no atiende el sistema del municipio, y cómo hacerlo.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
            }
            items(Guias.todas, key = { it.id }) { g ->
                Tarjeta(relleno = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
                    FilaAccion(
                        titulo = g.titulo,
                        subtitulo = g.principal?.let { "${it.texto} · toca para ver la guía" } ?: "Guía paso a paso",
                        icono = iconoGuia(g.id),
                        colorIcono = if (g.id == "911") Paleta.Rojo else MaterialTheme.colorScheme.primary,
                        alPulsar = { alAbrir(g.id) },
                    )
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
    }
}

@Composable
fun GuiaDetalle(id: String, alVolver: () -> Unit, alVerGuiaActiva: () -> Unit = {}) {
    val g = Guias.porId(id) ?: return
    val ctx = LocalContext.current
    val acc = LocalAccesibilidad.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Encabezado(g.titulo, alVolver, acciones = {
            if (acc.leerEnVoz) IconButton(onClick = { acc.decir(g.resumen + ". " + g.secciones.joinToString(". ") { s -> s.titulo + ". " + s.puntos.joinToString(". ") }) }) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, "Leer en voz alta")
            }
        })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(g.resumen, style = MaterialTheme.typography.bodyLarge) }
            g.principal?.let { p ->
                item {
                    BotonPrincipal(
                        p.texto,
                        alPulsar = { llamar(ctx, p.numero) },
                        icono = Icons.Filled.Phone,
                        colorFondo = if (g.id == "911") Paleta.Rojo else MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (g.id == "app") item { BotonPrincipal("Ver la guía en la pantalla de inicio", alPulsar = alVerGuiaActiva) }
            items(g.secciones, key = { it.titulo }) { s ->
                Tarjeta {
                    Text(s.titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    s.puntos.forEach { Text("•  $it", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp)) }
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
            if (g.fuente.isNotBlank()) item { Text("Fuente: ${g.fuente}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
    }
}

/** Tarjeta corta para la pantalla de revisión cuando el problema no es del municipio. */
@Composable
fun GuiaRapida(id: String, alVerGuia: () -> Unit) {
    val g = Guias.porId(id) ?: return
    val ctx = LocalContext.current
    Tarjeta {
        Text(g.titulo, style = MaterialTheme.typography.titleLarge)
        Text(g.resumen, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        g.principal?.let { p ->
            BotonPrincipal(p.texto, alPulsar = { llamar(ctx, p.numero) }, icono = Icons.Filled.Phone, colorFondo = if (g.id == "911") Paleta.Rojo else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(10.dp))
        }
        BotonSecundario("Ver la guía completa", alPulsar = alVerGuia, icono = Icons.AutoMirrored.Filled.MenuBook)
    }
}

fun formatoTel(n: String): String = when (n.length) {
    10 -> "${n.substring(0, 3)} ${n.substring(3, 6)} ${n.substring(6)}"
    else -> n
}
