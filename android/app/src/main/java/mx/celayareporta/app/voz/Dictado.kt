package mx.celayareporta.app.voz

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Dictar en vez de escribir: abre el reconocimiento de voz del teléfono en español
 * de México. No necesita permiso de micrófono para la app (lo maneja el sistema).
 */
class Dictado(private val lanzar: () -> Boolean) {
    /** false si el teléfono no tiene reconocimiento de voz. */
    fun iniciar(): Boolean = lanzar()
}

@Composable
fun rememberDictado(alTexto: (String) -> Unit): Dictado {
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val t = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!t.isNullOrBlank()) alTexto(t)
        }
    }
    return remember(lanzador) {
        Dictado {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Cuéntanos qué pasa")
            try {
                lanzador.launch(i); true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }
}
