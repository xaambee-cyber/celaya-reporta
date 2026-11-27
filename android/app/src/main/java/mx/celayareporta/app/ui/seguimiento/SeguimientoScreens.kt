package mx.celayareporta.app.ui.seguimiento

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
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
import mx.celayareporta.app.ui.componentes.Enfatizada
import mx.celayareporta.app.ui.componentes.Historial
import mx.celayareporta.app.ui.componentes.IconoIncidencia
import mx.celayareporta.app.ui.componentes.LineaTiempo
import mx.celayareporta.app.ui.componentes.MapaPin
import mx.celayareporta.app.ui.componentes.PalomaCargando
import mx.celayareporta.app.ui.componentes.Rotulo
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.componentes.TarjetaFantasma
import mx.celayareporta.app.ui.componentes.TipoAviso
import mx.celayareporta.app.ui.componentes.colorPaso
import mx.celayareporta.app.ui.componentes.entrada
import mx.celayareporta.app.ui.componentes.presionable
import mx.celayareporta.app.ui.componentes.rememberEntradas
import mx.celayareporta.app.ui.componentes.sombraCalida
import mx.celayareporta.app.ui.fondo.Fondo
import mx.celayareporta.app.ui.fondo.FondoCelaya
import mx.celayareporta.app.ui.fondo.rememberPulso
import mx.celayareporta.app.ui.guias.abrir
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta
import java.io.File

private enum class Filtro(val texto: String) { TODOS("Todos"), CURSO("En curso"), RESUELTOS("Resueltos") }

private fun Reporte.cerrado() = (estatus ?: 0) >= 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisReportesScreen(vm: SeguimientoViewModel, alVolver: () -> Unit, alAbrir: (String) -> Unit, alRevisarPendiente: (String) -> Unit, alReportar: () -> Unit) {
    val reportes by vm.reportes.collectAsState()
    val pendientes by vm.pendientes.collectAsState()
    val cargando by vm.cargando.collectAsState()
    val aviso by vm.aviso.collectAsState()
    var filtro by rememberSaveable { mutableStateOf(Filtro.TODOS) }
    val entradas = rememberEntradas()
    LaunchedEffect(Unit) { vm.refrescar() }
    val visibles = when (filtro) {
        Filtro.TODOS -> reportes
        Filtro.CURSO -> reportes.filter { !it.cerrado() }
        Filtro.RESUELTOS -> reportes.filter { it.cerrado() }
    }
    FondoCelaya(Fondo.CIUDAD) {
        Column(Modifier.fillMaxSize()) {
            Encabezado("Mis reportes", alVolver, acciones = { IconButton(onClick = vm::refrescar) { Icon(Icons.Filled.Refresh, "Actualizar") } })
            if (reportes.isNotEmpty()) {
                Filtros(
                    filtro,
                    mapOf(
                        Filtro.TODOS to reportes.size,
                        Filtro.CURSO to reportes.count { !it.cerrado() },
                        Filtro.RESUELTOS to reportes.count { it.cerrado() },
                    ),
                    Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
                ) { filtro = it }
            }
            PullToRefreshBox(isRefreshing = cargando, onRefresh = vm::refrescar, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    aviso?.let { item(key = "aviso") { Aviso(it, TipoAviso.INFO, modifier = Modifier.entrada(0)) } }
                    if (filtro != Filtro.RESUELTOS) itemsIndexed(pendientes, key = { _, p -> "p" + p.id }) { i, p ->
                        TarjetaPendiente(p, { alRevisarPendiente(p.id) }, { vm.descartarPendiente(p.id) }, Modifier.animateItem().entrada(i, entradas, "p" + p.id))
                    }
                    itemsIndexed(visibles, key = { _, r -> r.id }) { i, r ->
                        TarjetaReporte(r, Modifier.animateItem().entrada(i + pendientes.size, entradas, r.id)) { alAbrir(r.id) }
                    }
                    if (cargando && reportes.isEmpty() && pendientes.isEmpty()) items(3) { TarjetaFantasma() }
                    if (reportes.isEmpty() && pendientes.isEmpty() && !cargando) item(key = "vacio") { Vacio(alReportar) }
                    if (reportes.isNotEmpty() && visibles.isEmpty()) item(key = "nada") {
                        Text(
                            if (filtro == Filtro.RESUELTOS) "Todavía no se resuelve ninguno. Te avisamos en cuanto pase." else "No tienes reportes en curso.",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp).entrada(0),
                        )
                    }
                    item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
                }
            }
        }
    }
}

/** Píldoras de filtro: la elegida se pinta de guinda con una transición de color. */
@Composable
private fun Filtros(actual: Filtro, cuentas: Map<Filtro, Int>, modifier: Modifier, alElegir: (Filtro) -> Unit) {
    Row(modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Filtro.entries.forEach { f ->
            val elegido = f == actual
            val fondo by animateColorAsState(if (elegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, tween(260), label = "f")
            val frente by animateColorAsState(if (elegido) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, tween(260), label = "t")
            val interaccion = remember { MutableInteractionSource() }
            Row(
                Modifier.presionable(interaccion, 0.94f).sombraCalida(RoundedCornerShape(99.dp), if (elegido) 4.dp else 1.dp).clip(RoundedCornerShape(99.dp)).background(fondo)
                    .selectable(elegido, interaccion, indication = androidx.compose.material3.ripple(), role = Role.Tab) { alElegir(f) }
                    .heightIn(min = LocalAccesibilidad.current.toque - 6.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(f.texto, style = MaterialTheme.typography.labelLarge, color = frente)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.clip(RoundedCornerShape(99.dp)).background(frente.copy(alpha = 0.14f)).padding(horizontal = 7.dp, vertical = 1.dp)) {
                    Text("${cuentas[f] ?: 0}", style = MaterialTheme.typography.labelMedium, color = frente)
                }
            }
        }
    }
}

@Composable
private fun Vacio(alReportar: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp).entrada(0), horizontalAlignment = Alignment.CenterHorizontally) {
        PalomaCargando(null, tam = 120.dp)
        Text("Aún no has reportado nada", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 18.dp))
        Text("Cuando reportes, aquí verás tu folio y en qué va: Recibido, En proceso y Resuelto.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
        BotonPrincipal("Reportar ahora", alPulsar = alReportar, icono = Icons.Filled.CameraAlt, modifier = Modifier.padding(top = 12.dp), destacado = true)
    }
}

/** Tres tramos (Recibido · En proceso · Resuelto) que se llenan de izquierda a derecha. */
@Composable
fun PasosMini(estatus: Int?, estado: String, modifier: Modifier = Modifier) {
    val reducido = LocalAccesibilidad.current.reducirMovimiento
    val e = if (estado == "fallido") 0 else estatus ?: 0
    val colores = if (e == 4) listOf(Paleta.Pizarra, Paleta.Gris, Paleta.Gris) else listOf(Paleta.Pizarra, Paleta.Dorado, Paleta.Olivo)
    val llenos = if (e == 4) 3 else e.coerceIn(0, 3)
    val avance = remember { Animatable(if (reducido) llenos.toFloat() else 0f) }
    LaunchedEffect(llenos) { avance.animateTo(llenos.toFloat(), tween(380 * llenos.coerceAtLeast(1), delayMillis = 200, easing = Enfatizada)) }
    val pista = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val hueco = 5.dp.toPx()
        val w = (size.width - hueco * 2) / 3f
        val r = CornerRadius(size.height / 2)
        for (i in 0..2) {
            val x = i * (w + hueco)
            drawRoundRect(pista, Offset(x, 0f), Size(w, size.height), r)
            val f = (avance.value - i).coerceIn(0f, 1f)
            if (f > 0f) drawRoundRect(colores[i], Offset(x, 0f), Size((w * f).coerceAtLeast(size.height), size.height), r)
        }
    }
}

@Composable
fun TarjetaReporte(r: Reporte, modifier: Modifier = Modifier, alPulsar: () -> Unit) {
    Tarjeta(modifier = modifier, alPulsar = alPulsar) {
        Row(verticalAlignment = Alignment.Top) {
            IconoIncidencia(r.incidencia?.id, r.incidencia?.grupo, 50.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(r.incidencia?.nombre ?: "Reporte", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2)
                    r.folio?.let {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "#$it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(domicilio(r.ubicacion.calle, r.ubicacion.entre1, r.ubicacion.entre2, r.ubicacion.colonia), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
            }
        }
        PasosMini(r.estatus, r.estado, Modifier.padding(top = 14.dp, bottom = 12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChipEstatus(r.estatusTexto, r.estatus, r.estado)
            Spacer(Modifier.weight(1f))
            Text(haceCuanto(r.creado), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (r.vencido) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Superó el plazo estimado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun TarjetaPendiente(p: Pendiente, alRevisar: () -> Unit, alDescartar: () -> Unit, modifier: Modifier = Modifier) {
    val listo = p.estado == "listo_para_revisar"
    Tarjeta(modifier = modifier, alPulsar = if (listo) alRevisar else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(if (listo) Icons.Filled.CheckCircle else Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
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
        if (listo) BotonPrincipal("Revisar y enviar", alPulsar = alRevisar, modifier = Modifier.padding(top = 10.dp), destacado = true)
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
    FondoCelaya(Fondo.SUAVE, tinte = rep?.let { colorPaso(it.estatus ?: 1) }) {
        Column(Modifier.fillMaxSize()) {
            Encabezado(rep?.incidencia?.nombre ?: "Reporte", alVolver, subtitulo = rep?.folio?.let { "Folio $it" }, acciones = {
                if (rep != null && acc.leerEnVoz) IconButton(onClick = { acc.decir("${rep.incidencia?.nombre}. ${rep.estatusTexto}. ${rep.observaciones.orEmpty()}") }) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, "Leer en voz alta")
                }
                IconButton(onClick = { vm.abrir(id) }) { Icon(Icons.Filled.Refresh, "Actualizar") }
            })
            if (rep == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Cargando("Cargando tu reporte…") }
                return@Column
            }
            val foto = fotos[rep.id]
            val conEncuesta = (rep.estatus ?: 0) >= 3 && !rep.encuestaRespondida
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                aviso?.let { item { Aviso(it, TipoAviso.INFO, modifier = Modifier.entrada(0)) } }
                item { CabeceraReporte(rep, Modifier.entrada(0)) }
                if (conEncuesta) item {
                    Aviso(
                        "¿Cómo te atendieron? Son 3 preguntas y ayudan a mejorar el servicio.", TipoAviso.EXITO,
                        titulo = if (rep.estatus == 3) "¡Se resolvió!" else "El reporte se cerró", modifier = Modifier.entrada(1),
                    ) {
                        BotonPrincipal("Responder encuesta", alPulsar = { encuesta = true }, icono = Icons.Filled.ThumbUp, colorFondo = Paleta.Olivo, destacado = true)
                    }
                }
                item {
                    Tarjeta(modifier = Modifier.entrada(2)) {
                        Text("Seguimiento", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }.padding(bottom = 14.dp))
                        LineaTiempo(rep.estatus, rep.eventos)
                    }
                }
                if (foto != null) item {
                    val bmp = remember(foto) { File(foto).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) } }
                    if (bmp != null) Tarjeta(relleno = PaddingValues(0.dp), modifier = Modifier.entrada(3)) {
                        Box {
                            Image(bmp.asImageBitmap(), contentDescription = "Tu foto", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                            Text(
                                "Tu foto · rostros y placas difuminados", style = MaterialTheme.typography.labelMedium, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))).padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
                item {
                    Tarjeta(modifier = Modifier.entrada(4)) {
                        Rotulo("Dónde")
                        Text(domicilio(rep.ubicacion.calle, rep.ubicacion.entre1, rep.ubicacion.entre2, rep.ubicacion.colonia), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 8.dp))
                        MapaPin(rep.ubicacion.lat, rep.ubicacion.lng, Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp)), interactivo = false, zoom = 16.5)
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
                rep.descripcion?.takeIf { it.isNotBlank() }?.let {
                    item { Tarjeta(modifier = Modifier.entrada(5)) { Rotulo("Lo que escribiste"); Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp)) } }
                }
                item { Tarjeta(modifier = Modifier.entrada(6)) { Rotulo("Historial"); Spacer(Modifier.height(6.dp)); Historial(rep.eventos) } }
                item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
            }
        }
    }
    if (encuesta && rep != null) EncuestaHoja(alCerrar = { encuesta = false }) { e -> vm.responderEncuesta(rep.id, e) { encuesta = false } }
}

/** Cabecera del detalle: ícono con halo que late mientras el reporte sigue abierto. */
@Composable
private fun CabeceraReporte(rep: Reporte, modifier: Modifier) {
    val pulso by rememberPulso(2400)
    val abierto = (rep.estatus ?: 1) < 3
    val color = colorPaso(rep.estatus ?: 1)
    Tarjeta(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                if (abierto) Canvas(Modifier.fillMaxSize()) {
                    for (k in 0..1) {
                        val f = (pulso + k * 0.5f) % 1f
                        drawCircle(color, size.minDimension / 2 * (0.62f + f * 0.38f), alpha = (1f - f) * 0.35f)
                    }
                }
                IconoIncidencia(rep.incidencia?.id, rep.incidencia?.grupo, 58.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                ChipEstatus(rep.estatusTexto, rep.estatus, rep.estado)
                Text(rep.incidencia?.area ?: "", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Text(listOfNotNull(rep.folio?.let { "Folio $it" }, haceCuanto(rep.creado)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        avancePlazo(rep.creado, rep.plazoDias)?.takeIf { (rep.estatus ?: 1) < 3 }?.let {
            Spacer(Modifier.height(18.dp))
            BarraPlazo(it.dia, it.de, it.fraccion, it.vencido)
        }
        if (rep.vecinosSumados > 0) {
            Row(
                Modifier.padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (rep.vecinosSumados == 1) "1 vecino más reportó lo mismo" else "${rep.vecinosSumados} vecinos más reportaron lo mismo",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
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
    val entradas = rememberEntradas()
    LaunchedEffect(Unit) { vm.buscarCercanos() }
    FondoCelaya(Fondo.CIUDAD) {
        Column(Modifier.fillMaxSize()) {
            Encabezado("Cerca de ti", alVolver, subtitulo = "Reportes abiertos a menos de 400 m")
            val l = lista
            if (l == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Cargando("Buscando reportes cerca…") }
                return@Column
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                aviso?.let { item { Aviso(it, TipoAviso.INFO) } }
                if (l.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp).entrada(0), horizontalAlignment = Alignment.CenterHorizontally) {
                        PalomaCargando(null, tam = 110.dp)
                        Text("Tu colonia va bien", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
                        Text("No hay reportes abiertos cerca de ti.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                itemsIndexed(l, key = { _, c -> c.reporteId }) { i, c -> TarjetaCercano(c, Modifier.animateItem().entrada(i, entradas, c.reporteId)) { vm.sumarme(c.reporteId) } }
                item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
            }
        }
    }
}

@Composable
private fun TarjetaCercano(c: CercanoMapa, modifier: Modifier = Modifier, alSumarme: () -> Unit) {
    Tarjeta(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoIncidencia(c.incidencia?.id, c.incidencia?.grupo, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.incidencia?.nombre ?: "Reporte", style = MaterialTheme.typography.titleMedium)
                Text(haceCuanto(c.creado) + (c.folio?.let { " · folio $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("${c.distanciaM}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("metros", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        PasosMini(c.estatus ?: 1, "", Modifier.padding(top = 12.dp, bottom = 10.dp))
        ChipEstatus(listOf("Recibido", "Recibido", "En proceso", "Resuelto", "No procede").getOrElse(c.estatus ?: 1) { "Recibido" }, c.estatus ?: 1)
        AnimatedContent(c.loSigo, label = "sigo") { sigo ->
            if (!sigo) BotonSecundario("Yo también lo vi: sumarme", alPulsar = alSumarme, icono = Icons.Filled.Group, modifier = Modifier.padding(top = 10.dp))
            else Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ya lo sigues: te avisamos cuando cambie", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}
