package mx.celayareporta.app.ui.reportar

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import mx.celayareporta.app.ui.componentes.Aviso
import mx.celayareporta.app.ui.componentes.TipoAviso
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.celayareporta.app.ui.fondo.fondoSuave
import mx.celayareporta.app.datos.Repositorio
import mx.celayareporta.app.datos.red.ResultadoBusqueda
import mx.celayareporta.app.dominio.CENTRO_CELAYA
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.Encabezado
import mx.celayareporta.app.ui.componentes.FilaAccion
import mx.celayareporta.app.ui.componentes.MapaPin
import mx.celayareporta.app.ui.componentes.Rotulo
import mx.celayareporta.app.voz.rememberDictado

/**
 * Reportar SIN FOTO: escribiendo o dictando. Sirve cuando el vecino ya pasó por ahí
 * (y marca el lugar en el mapa) o cuando no puede usar la cámara.
 */
@Composable
fun ModoTextoScreen(vm: ReportarViewModel, repo: Repositorio, alVolver: () -> Unit) {
    val ctx = LocalContext.current
    val b by vm.borrador.collectAsState()
    val sinGpsFallo by vm.ubicacionFallida.collectAsState()
    var q by remember { mutableStateOf("") }
    var resultados by remember { mutableStateOf<List<ResultadoBusqueda>>(emptyList()) }
    val alcance = rememberCoroutineScope()
    var busqueda by remember { mutableStateOf<Job?>(null) }
    val dictado = rememberDictado { vm.ponerTexto((b.texto + " " + it).trim()) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) vm.buscarUbicacion() else vm.ponerEnElLugar(false)
    }
    LaunchedEffect(Unit) {
        if (b.enElLugar) {
            if (tienePermiso(ctx, Manifest.permission.ACCESS_FINE_LOCATION) || tienePermiso(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)) vm.buscarUbicacion()
            else pedir.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    Column(Modifier.fillMaxSize().fondoSuave().imePadding()) {
        Encabezado("Reportar sin foto", alVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Rotulo("¿Qué pasa?")
            OutlinedTextField(
                value = b.texto,
                onValueChange = vm::ponerTexto,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Ej. La lámpara de la esquina no prende desde el lunes") },
                minLines = 4,
                shape = RoundedCornerShape(18.dp),
                trailingIcon = { IconButton(onClick = { dictado.iniciar() }) { Icon(Icons.Filled.Mic, "Dictar con la voz") } },
            )
            Text("Toca el micrófono para dictarlo con tu voz.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Rotulo("¿Dónde?")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OpcionLugar("Estoy en el lugar", Icons.Filled.MyLocation, b.enElLugar, Modifier.weight(1f)) {
                    vm.ponerEnElLugar(true)
                    if (!tienePermiso(ctx, Manifest.permission.ACCESS_FINE_LOCATION)) pedir.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                OpcionLugar("Ya no estoy ahí", Icons.Filled.Map, !b.enElLugar, Modifier.weight(1f)) { vm.ponerEnElLugar(false) }
            }
            if (!b.enElLugar) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { nuevo ->
                        q = nuevo
                        busqueda?.cancel()
                        busqueda = alcance.launch {
                            delay(350)
                            resultados = if (nuevo.length >= 3) runCatching { repo.buscar(nuevo) }.getOrDefault(emptyList()) else emptyList()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Busca la calle o colonia") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
                resultados.take(5).forEach { r ->
                    FilaAccion(r.nombre, subtitulo = if (r.tipo == "calle") "Calle" else "Colonia", icono = Icons.Filled.Place, alPulsar = {
                        vm.ponerPunto(r.lat, r.lng)
                        q = r.nombre
                        resultados = emptyList()
                    })
                }
            }
            val sinGps = b.enElLugar && b.punto == null && sinGpsFallo
            val p = b.punto ?: if (!b.enElLugar || sinGps) CENTRO_CELAYA else null
            if (p != null) {
                MapaPin(p.lat, p.lng, Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(22.dp)), interactivo = true) { la, ln -> vm.moverPin(la, ln) }
                if (sinGps) {
                    Aviso("No encontramos tu ubicación (revisa el permiso y que el GPS esté prendido). Mueve el mapa hasta el lugar del problema.", TipoAviso.ALERTA) {
                        TextButton(onClick = { vm.buscarUbicacion() }) { Text("Volver a buscar mi ubicación") }
                    }
                } else {
                    Text(
                        if (b.enElLugar) "Usamos tu ubicación. Si no es exacta, mueve el mapa." else "Mueve el mapa hasta que el pin quede donde está el problema.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text("Buscando tu ubicación…", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
        }
        Column(Modifier.padding(20.dp).navigationBarsPadding()) {
            BotonPrincipal(
                "Analizar y continuar",
                alPulsar = {
                    if (b.punto == null && (!b.enElLugar || sinGpsFallo)) vm.ponerPunto(CENTRO_CELAYA.lat, CENTRO_CELAYA.lng)
                    vm.analizar()
                },
                icono = Icons.Filled.AutoAwesome,
                habilitado = b.texto.trim().length >= 4 && (b.punto != null || !b.enElLugar || sinGpsFallo),
            )
        }
    }
}

@Composable
private fun OpcionLugar(texto: String, icono: ImageVector, elegido: Boolean, modifier: Modifier, alPulsar: () -> Unit) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.RadioButton, onClick = alPulsar).semantics { selected = elegido },
        shape = RoundedCornerShape(18.dp),
        color = if (elegido) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (elegido) 2.dp else 1.dp, if (elegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.Start) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp).height(8.dp))
            Text(texto, style = MaterialTheme.typography.titleSmall)
        }
    }
}
