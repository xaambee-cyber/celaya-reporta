package mx.celayareporta.app.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EmojiNature
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Toys
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.tema.Paleta

fun iconoDe(id: String?): ImageVector = when (id) {
    "lampara_apagada", "circuito_apagado", "lampara_encendida_dia", "lampara_intermitente", "lampara_por_caer" -> Icons.Filled.Lightbulb
    "poste_danado" -> Icons.Filled.Construction
    "cable_alumbrado_colgando" -> Icons.Filled.Cable
    "bache" -> Icons.Filled.Construction
    "arbol_caido", "arbol_riesgo", "arbol_visibilidad" -> Icons.Filled.Park
    "poda_tirada", "area_verde_descuidada" -> Icons.Filled.Grass
    "juegos_danados" -> Icons.Filled.Toys
    "graffiti_puente" -> Icons.Filled.FormatPaint
    "enjambre_abejas" -> Icons.Filled.EmojiNature
    "basura_via_publica", "lote_baldio" -> Icons.Filled.DeleteSweep
    "calle_sucia" -> Icons.Filled.CleaningServices
    "no_paso_camion" -> Icons.Filled.LocalShipping
    "animal_muerto" -> Icons.Filled.Pets
    "camion_no_para", "camion_maltrato", "camion_manejo", "camion_cobro", "camion_ruta" -> Icons.Filled.DirectionsBus
    "agua_fuga_o_falta" -> Icons.Filled.WaterDrop
    "sin_luz_domicilio" -> Icons.Filled.Bolt
    "emergencia" -> Icons.Filled.LocalFireDepartment
    else -> Icons.Filled.Report
}

@Composable
fun colorGrupo(grupo: String?): Color = when (grupo) {
    "Alumbrado" -> Paleta.Dorado
    "Calles" -> Paleta.Gris
    "Árboles y áreas verdes" -> Paleta.Olivo
    "Basura y limpieza" -> Paleta.Pizarra
    "Camión urbano" -> Paleta.Guinda500
    "Fuera del municipio" -> Paleta.Rojo
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun IconoIncidencia(id: String?, grupo: String?, tam: Dp = 48.dp) {
    val c = colorGrupo(grupo)
    Box(Modifier.size(tam).clip(RoundedCornerShape(tam / 3)).background(c.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        Icon(iconoDe(id), contentDescription = null, tint = c, modifier = Modifier.size(tam * 0.55f))
    }
}
