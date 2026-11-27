package mx.celayareporta.app.ui.reportar

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.fondo.fondoSuave
import mx.celayareporta.app.ui.fondo.fondoGuinda
import mx.celayareporta.app.ui.componentes.entrada
import mx.celayareporta.app.ui.componentes.sombraCalida
import mx.celayareporta.app.datos.red.ColoniaSimple
import mx.celayareporta.app.datos.red.IncidenciaDto
import mx.celayareporta.app.datos.red.Propuesta
import mx.celayareporta.app.dominio.domicilio
import mx.celayareporta.app.dominio.textoPlazo
import mx.celayareporta.app.ui.componentes.Aviso
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.Encabezado
import mx.celayareporta.app.ui.componentes.IconoIncidencia
import mx.celayareporta.app.ui.componentes.MapaPin
import mx.celayareporta.app.ui.componentes.OpcionSelector
import mx.celayareporta.app.ui.componentes.Rotulo
import mx.celayareporta.app.ui.componentes.SelectorLista
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.componentes.TipoAviso
import mx.celayareporta.app.ui.componentes.iconoDe
import mx.celayareporta.app.ui.guias.GuiaRapida
import mx.celayareporta.app.ui.guias.abrir
import mx.celayareporta.app.ui.guias.llamar
import mx.celayareporta.app.ui.tema.Paleta
import mx.celayareporta.app.voz.rememberDictado

/**
 * "Revisa y envía": la propuesta de la IA, con TODOS los datos editables.
 * El vecino puede no tocar nada (lo normal) o corregir cualquier campo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevisarScreen(vm: ReportarViewModel, alVolver: () -> Unit, alOtraFoto: () -> Unit, alVerGuia: (String) -> Unit) {
    val b by vm.borrador.collectAsState()
    val fase by vm.fase.collectAsState()
    val colonias by vm.colonias.collectAsState()
    val incidencias by vm.incidencias.collectAsState()
    var elegirIncidencia by remember { mutableStateOf(false) }
    var elegirColonia by remember { mutableStateOf(false) }
    val prop = b.propuesta
    val ctx = LocalContext.current
    val dictado = rememberDictado { vm.ponerDescripcion((b.descripcion + " " + it).trim()) }
    val externo = prop?.tipo == "externo" && b.incidencia == null

    Column(Modifier.fillMaxSize().fondoSuave().imePadding()) {
        Encabezado("Revisa y envía", alVolver, subtitulo = prop?.ia?.let { if (it.proveedor == "demo") "Modo demostración: sin servidor (IA de ejemplo)" else if (it.simulada) "IA simulada (el servidor no tiene llave de Gemini)" else if (it.degradada) "IA de respaldo" else null })
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // ── Emergencia
            if (prop?.alertaEmergencia == true) item {
                Aviso("Si hay riesgo para alguien, llama al 911 ahora. Este reporte no sustituye una emergencia.", TipoAviso.ERROR, titulo = "¿Es una emergencia?") {
                    BotonPrincipal("Llamar al 911", alPulsar = { llamar(ctx, "911") }, icono = Icons.Filled.Phone, colorFondo = Paleta.Rojo)
                }
            }
            // ── Lo que dijo la IA
            if (prop != null) item { Box(Modifier.entrada(0)) { CabeceraIa(prop, b.incidencia) } }

            // ── No es del municipio: guía de JUMAPA, CFE o 911
            if (externo && prop?.guia != null) item {
                GuiaRapida(prop.guia) { alVerGuia(prop.guia) }
                TextButton(onClick = { elegirIncidencia = true }) { Text("No es eso: elegir otro problema") }
            }

            // ── Pregunta de un toque
            if (prop != null && (prop.tipo == "pregunta" || prop.tipo == "no_incidencia" || prop.tipo == "foto_ilegible" || prop.tipo == "foto_dudosa") && b.incidencia == null) item {
                Tarjeta {
                    Text(if (prop.alternativas.isEmpty()) "Elige qué problema es" else "¿Cuál de estas es?", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    prop.alternativas.forEach { alt ->
                        OpcionIncidencia(alt) { vm.elegirIncidencia(alt) }
                        Spacer(Modifier.height(8.dp))
                    }
                    BotonSecundario("Otro problema…", alPulsar = { elegirIncidencia = true }, icono = Icons.Filled.Search)
                    if (prop.tipo == "foto_ilegible" || prop.tipo == "foto_dudosa") {
                        Spacer(Modifier.height(8.dp))
                        BotonSecundario("Tomar otra foto", alPulsar = alOtraFoto, icono = Icons.Filled.CameraAlt)
                    }
                }
            }

            // ── Ya hay un reporte igual aquí
            if (prop != null && prop.cercanos.isNotEmpty() && b.incidencia?.id == prop.incidencia?.id) item {
                val c = prop.cercanos.first()
                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Ya hay un reporte igual aquí", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("${c.incidencia} a ${c.distanciaM} m" + (c.folio?.let { " · folio $it" } ?: "") + ". Si te sumas, te avisamos lo mismo y no se duplica el trabajo de la cuadrilla.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                    BotonPrincipal("Sumarme a ese reporte", alPulsar = { vm.sumarme(c.reporteId) }, icono = Icons.Filled.Group)
                    TextButton(onClick = {}) { Text("Es otro: enviaré el mío abajo") }
                }
            }

            // ── Foto
            val foto = b.foto
            if (foto != null && b.usarFoto) item {
                Tarjeta(relleno = androidx.compose.foundation.layout.PaddingValues(0.dp), modifier = Modifier.entrada(1)) {
                    Box {
                        Image(foto.vista.asImageBitmap(), contentDescription = "Foto del problema", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                        Surface(Modifier.align(Alignment.BottomStart).padding(10.dp), shape = RoundedCornerShape(99.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(etiquetaPrivacidad(foto.rostros, foto.placas), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // ── QUÉ
            if (!externo) item {
                Tarjeta(modifier = Modifier.entrada(2)) {
                    Rotulo("Qué")
                    val inc = b.incidencia
                    if (inc != null) {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).clickable { elegirIncidencia = true }, verticalAlignment = Alignment.CenterVertically) {
                            IconoIncidencia(inc.id, inc.grupo)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(inc.nombre, style = MaterialTheme.typography.titleLarge)
                                Text(inc.area ?: inc.grupo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { elegirIncidencia = true }) { Icon(Icons.Filled.Edit, "Cambiar el problema") }
                        }
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(textoPlazo(inc.plazoDias), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        if (!inc.disponible) Aviso("El sistema de pruebas del municipio aún no tiene este tipo de reporte. Se guardará y se enviará cuando lo habiliten.", TipoAviso.ALERTA, modifier = Modifier.padding(top = 10.dp))
                    } else {
                        BotonSecundario("Elegir el problema", alPulsar = { elegirIncidencia = true }, icono = Icons.Filled.Search, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }

            // ── DÓNDE
            if (!externo) item {
                Tarjeta(modifier = Modifier.entrada(3)) {
                    Rotulo("Dónde")
                    val p = b.punto
                    if (p != null) {
                        Spacer(Modifier.height(8.dp))
                        MapaPin(p.lat, p.lng, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp)), interactivo = true) { la, ln -> vm.moverPin(la, ln) }
                        Text("Mueve el mapa si el pin no quedó justo en el lugar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    }
                    Campo("Calle", b.calle, vm::ponerCalle)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Campo("Número", b.numero, vm::ponerNumero, Modifier.weight(0.38f))
                        Campo("Entre calle", b.entre1, vm::ponerEntre1, Modifier.weight(0.62f))
                    }
                    Campo("Y la calle", b.entre2, vm::ponerEntre2)
                    Spacer(Modifier.height(12.dp))
                    Text("Colonia", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val opciones = (listOfNotNull(b.colonia) + b.coloniasSugeridas).distinctBy { it.clave }
                        opciones.forEach { c ->
                            FilterChip(
                                selected = b.colonia?.clave == c.clave,
                                onClick = { vm.elegirColonia(c) },
                                label = { Text(nombreBonito(c.nombre)) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                            )
                        }
                        FilterChip(selected = false, onClick = { elegirColonia = true }, label = { Text("Buscar otra") }, leadingIcon = { Icon(Icons.Filled.Search, null, Modifier.size(18.dp)) })
                    }
                    vm.mapsUrl()?.let { url ->
                        TextButton(onClick = { abrir(ctx, url) }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ver en Google Maps")
                        }
                    }
                }
            }

            // ── DETALLES
            if (!externo) item {
                Tarjeta(modifier = Modifier.entrada(4)) {
                    Rotulo("Detalles para la cuadrilla (opcional)")
                    OutlinedTextField(
                        value = b.descripcion,
                        onValueChange = vm::ponerDescripcion,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        placeholder = { Text("Ej. frente a la tienda, la lámpara del poste de concreto") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = { IconButton(onClick = { dictado.iniciar() }) { Icon(Icons.Filled.Mic, "Dictar") } },
                    )
                }
            }

            // ── CONTACTO
            if (!externo) item {
                Tarjeta(modifier = Modifier.entrada(5)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Que el municipio pueda contactarme", style = MaterialTheme.typography.titleMedium)
                            Text("Opcional. Se guardan cifrados en tu teléfono.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = b.enviarContacto, onCheckedChange = vm::ponerEnviarContacto)
                    }
                    if (b.enviarContacto) {
                        Campo("Nombre", b.contacto.nombre.orEmpty(), { vm.ponerContacto(b.contacto.copy(nombre = it.take(120))) })
                        Campo("Teléfono", b.contacto.telefono.orEmpty(), { vm.ponerContacto(b.contacto.copy(telefono = it.take(20))) }, tipo = KeyboardType.Phone)
                        Campo("Correo", b.contacto.correo.orEmpty(), { vm.ponerContacto(b.contacto.copy(correo = it.take(120))) }, tipo = KeyboardType.Email)
                        Campo("Tu domicilio", b.contacto.domicilio.orEmpty(), { vm.ponerContacto(b.contacto.copy(domicilio = it.take(200))) })
                    }
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text("La IA nunca ve tus datos. El servidor no los guarda: van directo al municipio.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        if (!externo) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(16.dp).navigationBarsPadding()) {
                b.faltante?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp)) }
                BotonPrincipal("Enviar reporte", alPulsar = vm::enviar, icono = Icons.Filled.Send, habilitado = b.faltante == null, cargando = fase == Fase.Enviando, destacado = true)
            }
        }
    }

    if (elegirIncidencia) {
        SelectorLista(
            titulo = "¿Qué problema es?",
            opciones = incidencias.map { OpcionSelector(it.id, it.nombre, it.grupo, it.area, iconoDe(it.id)) },
            alElegir = { o ->
                elegirIncidencia = false
                val i = incidencias.first { it.id == o.clave }
                if (i.canal == "siac") vm.elegirIncidencia(i) else alVerGuia(when (i.canal) { "jumapa" -> "jumapa"; "cfe" -> "cfe"; else -> "911" })
            },
            alCerrar = { elegirIncidencia = false },
            pistaBusqueda = "Ej. lámpara, bache, basura",
        )
    }
    if (elegirColonia) {
        SelectorLista(
            titulo = "Elige la colonia",
            opciones = colonias.map { OpcionSelector(it.clave.toString(), nombreBonito(it.nombre)) },
            alElegir = { o ->
                elegirColonia = false
                colonias.firstOrNull { it.clave.toString() == o.clave }?.let(vm::elegirColonia)
            },
            alCerrar = { elegirColonia = false },
            pistaBusqueda = "Escribe el nombre de la colonia",
        )
    }
}

@Composable
private fun CabeceraIa(p: Propuesta, elegida: IncidenciaDto?) {
    val (tipo, titulo) = when (p.tipo) {
        "propuesta" -> (if (p.requiereConfirmacion) TipoAviso.ALERTA else TipoAviso.EXITO) to (if (p.requiereConfirmacion) "Creemos que es esto: confírmalo" else "Lo reconocimos")
        "foto_ilegible" -> TipoAviso.ALERTA to "La foto no se ve bien"
        "foto_dudosa" -> TipoAviso.ALERTA to "No reconocimos la foto"
        "externo" -> TipoAviso.INFO to "No lo atiende el municipio"
        "no_incidencia" -> TipoAviso.INFO to "No parece un problema de servicio público"
        else -> TipoAviso.INFO to "Ayúdanos a elegir"
    }
    val texto = buildString {
        append(p.mensaje)
        if (p.tipo == "propuesta" && p.confianza > 0) append(" (IA ${(p.confianza * 100).toInt()} %)")
        if (p.motivo.isNotBlank() && p.tipo == "propuesta") append("\n${p.motivo}")
    }
    if (elegida != null && p.tipo != "propuesta") return
    // En "pregunta" la tarjeta de abajo ya pregunta; no se repite arriba.
    if (p.tipo == "pregunta") return
    if (p.tipo == "propuesta" && p.confianza > 0) TarjetaIa(titulo, p) else Aviso(texto, tipo, titulo = titulo)
}

/** Lo que dijo la IA, con un anillo de confianza que se dibuja al entrar. */
@Composable
private fun TarjetaIa(titulo: String, p: Propuesta) {
    val reducido = mx.celayareporta.app.ui.tema.LocalAccesibilidad.current.reducirMovimiento
    val avance = remember { androidx.compose.animation.core.Animatable(if (reducido) p.confianza.toFloat() else 0f) }
    LaunchedEffect(Unit) { avance.animateTo(p.confianza.toFloat(), androidx.compose.animation.core.tween(1200, delayMillis = 200, easing = mx.celayareporta.app.ui.componentes.Enfatizada)) }
    val color = if (p.requiereConfirmacion) Paleta.Dorado else Color(0xFF8FD3A8)
    Row(
        Modifier.fillMaxWidth().sombraCalida(RoundedCornerShape(24.dp), 4.dp).clip(RoundedCornerShape(24.dp)).fondoGuinda(arcos = false).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val g = 6.dp.toPx()
                val caja = androidx.compose.ui.geometry.Size(size.width - g, size.height - g)
                val o = androidx.compose.ui.geometry.Offset(g / 2, g / 2)
                drawArc(Color.White.copy(alpha = 0.16f), 0f, 360f, false, o, caja, style = androidx.compose.ui.graphics.drawscope.Stroke(g))
                drawArc(color, -90f, 360f * avance.value, false, o, caja, style = androidx.compose.ui.graphics.drawscope.Stroke(g, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Text("${(avance.value * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("INTELIGENCIA ARTIFICIAL", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE8CF9C))
            Text(titulo, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(p.mensaje, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.88f), modifier = Modifier.padding(top = 2.dp))
            if (p.motivo.isNotBlank()) Text(p.motivo, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun OpcionIncidencia(i: IncidenciaDto, alPulsar: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = alPulsar),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconoIncidencia(i.id, i.grupo, 42.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(i.nombre, style = MaterialTheme.typography.titleMedium)
                Text(i.area ?: i.grupo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Campo(etiqueta: String, valor: String, alCambiar: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), tipo: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(etiqueta) },
        singleLine = true,
        modifier = modifier.padding(top = 8.dp),
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = tipo),
    )
}

/** Lo que hizo el teléfono con la foto, dicho con números (no una promesa genérica). */
fun etiquetaPrivacidad(rostros: Int, placas: Int): String {
    val partes = listOfNotNull(
        rostros.takeIf { it > 0 }?.let { if (it == 1) "1 rostro" else "$it rostros" },
        placas.takeIf { it > 0 }?.let { if (it == 1) "1 placa" else "$it placas" },
    )
    if (partes.isEmpty()) return "Revisada: sin rostros ni placas"
    // Concordancia: "1 rostro difuminado", "2 placas difuminadas", "1 rostro y 1 placa difuminados".
    val participio = when {
        placas == 0 -> if (rostros == 1) "difuminado" else "difuminados"
        rostros == 0 -> if (placas == 1) "difuminada" else "difuminadas"
        else -> "difuminados"
    }
    return partes.joinToString(" y ") + " " + participio
}

/** "FRACC. EL VERGEL" → "Fracc. El Vergel" */
fun nombreBonito(s: String): String = s.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }
