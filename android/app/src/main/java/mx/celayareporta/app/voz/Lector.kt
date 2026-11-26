package mx.celayareporta.app.voz

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Lectura en voz alta (para personas con baja visión o que leen con dificultad).
 * Se activa en Ajustes → "Leer en voz alta".
 */
class Lector(ctx: Context) {
    private var listo = false
    private val tts: TextToSpeech = TextToSpeech(ctx.applicationContext) { estado ->
        if (estado == TextToSpeech.SUCCESS) {
            val r = tts.setLanguage(Locale.forLanguageTag("es-MX"))
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.forLanguageTag("es"))
            tts.setSpeechRate(0.95f)
            listo = true
        }
    }

    fun decir(texto: String) {
        if (listo && texto.isNotBlank()) tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "celaya")
    }

    fun callar() {
        if (listo) tts.stop()
    }
}
