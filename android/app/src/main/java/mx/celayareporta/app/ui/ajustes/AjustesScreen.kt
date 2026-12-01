package mx.celayareporta.app.ui.ajustes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.fondo.fondoSuave
import mx.celayareporta.app.BuildConfig
import mx.celayareporta.app.datos.Ajustes
import mx.celayareporta.app.datos.red.Contacto
import mx.celayareporta.app.ui.componentes.Encabezado
import mx.celayareporta.app.ui.componentes.FilaAccion
import mx.celayareporta.app.ui.componentes.Tarjeta
import mx.celayareporta.app.ui.guia.Interruptor
import mx.celayareporta.app.ui.guias.abrir

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AjustesScreen(
    ajustes: Ajustes,
    contacto: Contacto,
    alVerPrivacidad: () -> Unit,
    alCambiar: (Ajustes) -> Unit,
    alGuardarContacto: (Contacto) -> Unit,
    alBorrarDatos: () -> Unit,
    alVerGuia: () -> Unit,
    alVolver: () -> Unit,
) {
    val ctx = LocalContext.current
    var confirmarBorrado by remember { mutableStateOf(false) }
    var editarContacto by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().fondoSuave()) {
        Encabezado("Ajustes", alVolver)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Seccion("Accesibilidad")
            Tarjeta {
                Interruptor(Icons.Filled.TextIncrease, "Modo fácil", "Letra y botones más grandes", ajustes.modoFacil) { alCambiar(ajustes.copy(modoFacil = it)) }
                Interruptor(Icons.AutoMirrored.Filled.VolumeUp, "Leer en voz alta", "La app lee los avisos y el estado de tus reportes", ajustes.leerEnVoz) { alCambiar(ajustes.copy(leerEnVoz = it)) }
                Interruptor(Icons.Filled.Contrast, "Alto contraste", "Colores más fuertes y bordes marcados", ajustes.altoContraste) { alCambiar(ajustes.copy(altoContraste = it)) }
                Interruptor(Icons.Filled.Animation, "Reducir movimiento", "Sin animaciones", ajustes.reducirMovimiento) { alCambiar(ajustes.copy(reducirMovimiento = it)) }
                Spacer(Modifier.height(8.dp))
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("sistema" to "Como el teléfono", "claro" to "Claro", "oscuro" to "Oscuro").forEach { (v, t) ->
                        FilterChip(selected = ajustes.tema == v, onClick = { alCambiar(ajustes.copy(tema = v)) }, label = { Text(t) })
                    }
                }
                Text("También funciona con TalkBack y respeta el tamaño de letra de tu teléfono.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }

            Seccion("Mis datos de contacto")
            Tarjeta {
                Text(if (contacto.vacio) "No has guardado datos. Son opcionales." else listOfNotNull(contacto.nombre, contacto.telefono, contacto.correo).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                Text("Se guardan cifrados en tu teléfono y solo se envían al municipio si tú lo eliges en cada reporte.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
                FilaAccion(if (contacto.vacio) "Agregar mis datos" else "Editar mis datos", alPulsar = { editarContacto = true }, icono = Icons.Filled.Person)
            }

            Seccion("Ayuda y privacidad")
            Tarjeta(relleno = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
                FilaAccion("Ver la guía otra vez", alPulsar = alVerGuia, icono = Icons.AutoMirrored.Filled.HelpOutline, subtitulo = "Te señalamos cada botón")
                FilaAccion("Aviso de privacidad", alPulsar = alVerPrivacidad, icono = Icons.Filled.PrivacyTip, subtitulo = "Qué datos usamos y para qué")
                FilaAccion("Borrar mis datos", alPulsar = { confirmarBorrado = true }, icono = Icons.Filled.Delete, colorIcono = MaterialTheme.colorScheme.error, subtitulo = "Desvincula este teléfono de tus reportes")
            }

            run {
                // Igual que en iOS: para presentar sin internet o apuntar a otro servidor.
                Seccion("Pruebas")
                Tarjeta {
                    Interruptor(Icons.Filled.Science, "Modo demostración", "Funciona sin servidor, con datos de ejemplo", ajustes.modoDemo) { alCambiar(ajustes.copy(modoDemo = it)) }
                    var url by remember(ajustes.servidorUrl) { mutableStateOf(ajustes.servidorUrl) }
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Servidor (vacío = servidor oficial)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = RoundedCornerShape(14.dp),
                    )
                    TextButton(onClick = { alCambiar(ajustes.copy(servidorUrl = url.trim())) }) { Text("Guardar servidor") }
                    Text(
                        if (ajustes.modoDemo) "Ahora: modo demostración (sin servidor)." else "Ahora: conectado a ${ajustes.servidorUrl.ifBlank { BuildConfig.PUENTE_URL }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                "Celaya Reporta ${BuildConfig.VERSION_NAME} · Hackathon Celaya Innova 2026.\nMapas y calles del fondo © colaboradores de OpenStreetMap (ODbL). Tipografía Montserrat (OFL).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp).navigationBarsPadding(),
            )
        }
    }

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text("¿Borrar tus datos?") },
            text = { Text("Se borran tus datos de contacto, tus fotos y la lista de tus reportes en este teléfono y en nuestro servidor. Los reportes ya registrados en el municipio siguen allá. No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { confirmarBorrado = false; alBorrarDatos() }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmarBorrado = false }) { Text("Cancelar") } },
        )
    }
    if (editarContacto) {
        var c by remember { mutableStateOf(contacto) }
        AlertDialog(
            onDismissRequest = { editarContacto = false },
            title = { Text("Mis datos de contacto") },
            text = {
                Column {
                    OutlinedTextField(c.nombre.orEmpty(), { c = c.copy(nombre = it.take(120)) }, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(c.telefono.orEmpty(), { c = c.copy(telefono = it.take(20)) }, label = { Text("Teléfono") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(c.correo.orEmpty(), { c = c.copy(correo = it.take(120)) }, label = { Text("Correo") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    OutlinedTextField(c.domicilio.orEmpty(), { c = c.copy(domicilio = it.take(200)) }, label = { Text("Domicilio") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { editarContacto = false; alGuardarContacto(c) }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { editarContacto = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Seccion(t: String) {
    Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp, start = 4.dp).semantics { heading() })
}
