package mx.celayareporta.app.ui.reportar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import mx.celayareporta.app.BuildConfig
import java.io.File

/**
 * Solo para grabar el video de la entrega en un EMULADOR, que no tiene cámara de verdad.
 *
 * Si la app es de depuración y existe `Android/data/mx.celayareporta.app/files/grabacion.jpg`
 * (se copia con adb), el visor muestra esa foto en lugar de la cámara y el disparador la usa
 * como si se acabara de tomar. Todo lo demás (privacidad, IA, GPS, envío al SIAC) es lo real.
 * En el APK de entrega (release) esto nunca se activa.
 */
object Grabacion {
    fun foto(ctx: Context): Bitmap? {
        if (!BuildConfig.DEBUG) return null
        val f = File(ctx.getExternalFilesDir(null), "grabacion.jpg")
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }
}
