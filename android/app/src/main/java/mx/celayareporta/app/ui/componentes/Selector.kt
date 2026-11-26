package mx.celayareporta.app.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import java.text.Normalizer

data class OpcionSelector(val clave: String, val titulo: String, val grupo: String? = null, val subtitulo: String? = null, val icono: ImageVector? = null)

fun sinAcentos(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

/** Hoja inferior con buscador: para elegir colonia o el tipo de problema a mano. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorLista(
    titulo: String,
    opciones: List<OpcionSelector>,
    alElegir: (OpcionSelector) -> Unit,
    alCerrar: () -> Unit,
    pistaBusqueda: String = "Buscar…",
) {
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var q by remember { mutableStateOf("") }
    val filtradas = remember(q, opciones) {
        val n = sinAcentos(q.trim())
        if (n.isEmpty()) opciones else opciones.filter { sinAcentos(it.titulo).contains(n) || sinAcentos(it.grupo.orEmpty()).contains(n) }
    }
    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = estado) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(horizontal = 16.dp)) {
            Text(titulo, style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                placeholder = { Text(pistaBusqueda) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
            LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var grupoAnterior: String? = null
                filtradas.forEach { o ->
                    if (o.grupo != null && o.grupo != grupoAnterior) {
                        val g = o.grupo
                        item(key = "g_$g") { Rotulo(g, Modifier.padding(top = 14.dp, bottom = 4.dp, start = 4.dp)) }
                        grupoAnterior = g
                    }
                    item(key = o.clave) {
                        FilaAccion(titulo = o.titulo, subtitulo = o.subtitulo, icono = o.icono, alPulsar = { alElegir(o) })
                    }
                }
                if (filtradas.isEmpty()) item { Text("Sin resultados para “$q”.", Modifier.padding(16.dp)) }
            }
        }
    }
}
