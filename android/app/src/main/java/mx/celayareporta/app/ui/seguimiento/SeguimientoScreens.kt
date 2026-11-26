package mx.celayareporta.app.ui.seguimiento

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.datos.local.Pendiente
import mx.celayareporta.app.datos.red.CercanoMapa
import mx.celayareporta.app.datos.red.Encuesta
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.dominio.avancePlazo
import mx.celayareporta.app.dominio.domicilio
import mx.celayareporta.app.dominio.haceCuanto
import mx.celayareporta.app.ui.componentes.Aviso
import mx.celayareporta.app.ui.componentes.BarraPlazo
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.Cargando
import mx.celayareporta.app.ui.componentes.ChipEstatus
import mx.celayareporta.app.ui.componentes.Encabezado
import mx.celayareporta.app.ui.componentes.Historial
import mx.celayareporta.app.ui.componentes.IconoIncidencia
import mx.celayareporta.app.ui.componentes.LineaTiempo
import mx.celayareporta.app.ui.componentes.MapaPin
import mx.celayareporta.app.ui.componentes.Rotulo
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.componentes.TipoAviso
import mx.celayareporta.app.ui.guias.abrir
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisReportesScreen(vm: SeguimientoViewModel, alVolver: () -> Unit, alAbrir: (String) -> Unit, alRevisarPendiente: (String) -> Unit, alReportar: () -> Unit) {
    val reportes by vm.reportes.collectAsState()
    val pendientes by vm.pendientes.collectAsState()
    val cargando by vm.cargando.collectAsState()
    val aviso by vm.aviso.collectAsState()
    LaunchedEffect(Unit) { vm.refrescar() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Encabezado("Mis reportes", alVolver, acciones = { IconButton(onClick = vm::refrescar) { Icon(Icons.Filled.Refresh, "Actualizar") } })
        PullToRefreshBox(isRefreshing = cargando, onRefresh = vm::refrescar, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                aviso?.let { item { Aviso(it, TipoAviso.INFO) } }
                items(pendientes, key = { it.id }) { p -> TarjetaPendiente(p, { alRevisarPendiente(p.id) }, { vm.descartarPendiente(p.id) }) }
                items(reportes, key = { it.id }) { r -> TarjetaReporte(r) { alAbrir(r.id) } }
                if (reportes.isEmpty() && pendientes.isEmpty() && !cargando) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Aún no has reportado nada", style = MaterialTheme.typography.titleLarge)
                        Text("Cuando reportes, aquí verás tu folio y en qué va.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
                        BotonPrincipal("Reportar ahora", alPulsar = alReportar, icono = Icons.Filled.CameraAlt, modifier = Modifier.padding(top = 12.dp))
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
            }
        }
    }
}

@Composable
fun TarjetaReporte(r: Reporte, alPulsar: () -> Unit) {
    Tarjeta(alPulsar = alPulsar) {
        Row(verticalAlignment = Alignment.Top) {
            IconoIncidencia(r.incidencia?.id, r.incidencia?.grupo, 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.incidencia?.nombre ?: "Reporte", style = MaterialTheme.typography.titleMedium)
                Text(domicilio(r.ubicacion.calle, r.ubicacion.entre1, r.ubicacion.entre2, r.ubicacion.colonia), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChipEstatus(r.estatusTexto, r.estatus, r.estado)
                    Spacer(Modifier.width(8.dp))
                    Text(listOfNotNull(r.folio?.let { "Folio $it" }, haceCuanto(r.creado)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (r.vencido) Text("Superó el plazo estimado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun TarjetaPendiente(p: Pendiente, alRevisar: () -> Unit, alDescartar: () -> Unit) {
    Tarjeta(alPulsar = if (p.estado == "listo_para_revisar") alRevisar else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when (p.estado) {
                        "listo_para_revisar" -> "Listo para revisar y enviar"
                        "error" -> "No se pudo analizar"
                        else -> "Esperando señal"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(p.texto?.take(80) ?: "Reporte con foto", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                p.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            IconButton(onClick = alDescartar) { Icon(Icons.Filled.Delete, "Descartar") }
        }
        if (p.estado == "listo_para_revisar") BotonPrincipal("Revisar y enviar", alPulsar = alRevisar, modifier = Modifier.padding(top = 10.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleScreen(vm: SeguimientoViewModel, id: String, alVolver: () -> Unit) {
    val r by vm.detalle.collectAsState()
    val aviso by vm.aviso.collectAsState()
    val fotos by vm.fotosLocales.collectAsState()
    val ctx = LocalContext.current
    val acc = LocalAccesibilidad.current
    var encuesta by remember { mutableStateOf(false) }
    LaunchedEffect(id) { vm.abrir(id) }
    val rep = r?.takeIf { it.id == id }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Encabezado(rep?.incidencia?.nombre ?: "Reporte", alVolver, subtitulo = rep?.folio?.let { "Folio $it" }, acciones = {
            if (rep != null && acc.leerEnVoz) IconButton(onClick = { acc.decir("${rep.incidencia?.nombre}. ${rep.estatusTexto}. ${rep.observaciones.orEmpty()}") }) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, "Leer en voz alta")
            }
            IconButton(onClick = { vm.abrir(id) }) { Icon(Icons.Filled.Refresh, "Actualizar") }
        })
        if (rep == null) {
            Cargando("Cargando tu reporte…")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            aviso?.let { item { Aviso(it, TipoAviso.INFO) } }
            item {
                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconoIncidencia(rep.incidencia?.id, rep.incidencia?.grupo, 52.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            ChipEstatus(rep.estatusTexto, rep.estatus, rep.estado)
                            Text(rep.incidencia?.area ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    avancePlazo(rep.creado, rep.plazoDias)?.takeIf { (rep.estatus ?: 1) < 3 }?.let {
                        Spacer(Modifier.height(16.dp))
                        BarraPlazo(it.dia, it.de, it.fraccion, it.vencido)
                    }
                    if (rep.vecinosSumados > 0) {
                        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${rep.vecinosSumados} vecino(s) más reportaron lo mismo", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if ((rep.estatus ?: 0) >= 3 && !rep.encuestaRespondida) item {
                Aviso("¿Cómo te atendieron? Son 3 preguntas y ayudan a mejorar el servicio.", TipoAviso.EXITO, titulo = if (rep.estatus == 3) "¡Se resolvió!" else "El reporte se cerró") {
                    BotonPrincipal("Responder encuesta", alPulsar = { encuesta = true }, icono = Icons.Filled.ThumbUp)
                }
            }
            item {
                Tarjeta {
                    Text("Seguimiento", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }.padding(bottom = 12.dp))
                    LineaTiempo(rep.estatus, rep.eventos)
                }
            }
            fotos[rep.id]?.let { ruta ->
                item {
                    val bmp = remember(ruta) { File(ruta).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) } }
                    if (bmp != null) Tarjeta(relleno = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Image(bmp.asImageBitmap(), contentDescription = "Tu foto", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    }
                }
            }
            item {
                Tarjeta {
                    Rotulo("Dónde")
                    Text(domicilio(rep.ubicacion.calle, rep.ubicacion.entre1, rep.ubicacion.entre2, rep.ubicacion.colonia), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 8.dp))
                    MapaPin(rep.ubicacion.lat, rep.ubicacion.lng, Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(16.dp)), interactivo = false, zoom = 16.5)
                    Row(Modifier.padding(top = 8.dp)) {
                        TextButton(onClick = { abrir(ctx, rep.ubicacion.mapsUrl) }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Google Maps")
                        }
                        TextButton(onClick = {
                            val t = "Reporte «${rep.incidencia?.nombre}» en Celaya" + (rep.folio?.let { ", folio $it" } ?: "") + ": ${rep.estatusTexto}. ${rep.ubicacion.mapsUrl}"
                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }) { Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Compartir") }
                    }
                }
            }
            rep.descripcion?.takeIf { it.isNotBlank() }?.let { item { Tarjeta { Rotulo("Lo que escribiste"); Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp)) } } }
            item { Tarjeta { Rotulo("Historial"); Spacer(Modifier.height(6.dp)); Historial(rep.eventos) } }
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
    }
    if (encuesta && rep != null) EncuestaHoja(alCerrar = { encuesta = false }) { e -> vm.responderEncuesta(rep.id, e) { encuesta = false } }
}

/** Las mismas 3 preguntas del portal del municipio, ahora en el celular. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EncuestaHoja(alCerrar: () -> Unit, alEnviar: (Encuesta) -> Unit) {
    var rapidez by remember { mutableStateOf<String?>(null) }
    var calidad by remember { mutableStateOf<String?>(null) }
    var atencion by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = alCerrar) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("¿Cómo te atendieron?", style = MaterialTheme.typography.headlineSmall)
            Pregunta("La atención fue…", listOf("Rapido" to "Rápida", "Lento" to "Lenta"), rapidez) { rapidez = it }
            Pregunta("La reparación quedó…", listOf("Excelente", "Satisfactoria", "Regular", "Puede ser mejor", "Inadecuada").map { it to it }, calidad) { calidad = it }
            Pregunta("El trato del personal fue…", listOf("Excelente", "Satisfactoria", "Regular", "Puede mejorar", "Inadecuado").map { it to it }, atencion) { atencion = it }
            BotonPrincipal("Enviar", alPulsar = { alEnviar(Encuesta(rapidez!!, calidad!!, atencion!!)) }, habilitado = rapidez != null && calidad != null && atencion != null)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pregunta(texto: String, opciones: List<Pair<String, String>>, elegido: String?, alElegir: (String) -> Unit) {
    Column {
        Text(texto, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            opciones.forEach { (valor, etiqueta) -> FilterChip(selected = elegido == valor, onClick = { alElegir(valor) }, label = { Text(etiqueta) }) }
        }
    }
}

@Composable
fun CercaScreen(vm: SeguimientoViewModel, alVolver: () -> Unit) {
    val lista by vm.cercanos.collectAsState()
    val aviso by vm.aviso.collectAsState()
    LaunchedEffect(Unit) { vm.buscarCercanos() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Encabezado("Cerca de ti", alVolver, subtitulo = "Reportes abiertos a menos de 400 m")
        val l = lista
        if (l == null) {
            Cargando("Buscando reportes cerca…")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            aviso?.let { item { Aviso(it, TipoAviso.INFO) } }
            if (l.isEmpty()) item { Text("No hay reportes abiertos cerca. ¡Tu colonia va bien!", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp)) }
            items(l, key = { it.reporteId }) { c -> TarjetaCercano(c) { vm.sumarme(c.reporteId) } }
            item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
        }
    }
}

@Composable
private fun TarjetaCercano(c: CercanoMapa, alSumarme: () -> Unit) {
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoIncidencia(c.incidencia?.id, c.incidencia?.grupo, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.incidencia?.nombre ?: "Reporte", style = MaterialTheme.typography.titleMedium)
                Text("A ${c.distanciaM} m · ${haceCuanto(c.creado)}" + (c.folio?.let { " · folio $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ChipEstatus(listOf("Recibido", "Recibido", "En proceso", "Resuelto", "No procede").getOrElse(c.estatus ?: 1) { "Recibido" }, c.estatus ?: 1)
        }
        if (!c.loSigo) BotonSecundario("Yo también lo vi: sumarme", alPulsar = alSumarme, icono = Icons.Filled.Group, modifier = Modifier.padding(top = 10.dp))
        else Text("Ya lo sigues", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 10.dp))
    }
}
