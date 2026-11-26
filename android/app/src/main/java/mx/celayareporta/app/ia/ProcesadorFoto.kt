package mx.celayareporta.app.ia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import mx.celayareporta.app.dominio.CalidadFoto
import mx.celayareporta.app.dominio.Placas
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Foto lista para mandar: chica, sin metadatos y con rostros y placas difuminados. */
class FotoProcesada(
    val jpeg: ByteArray,
    val vista: Bitmap,
    val rostros: Int,
    val placas: Int,
    val calidad: CalidadFoto.Resultado,
)

/**
 * Todo esto pasa EN EL TELÉFONO, antes de que la foto salga:
 *  1. Se reduce a 1600 px y se gira según el sensor.
 *  2. Se revisa si se ve (oscura / borrosa) → si no, se le dice al vecino.
 *  3. ML Kit encuentra rostros y textos tipo placa → se pixelan.
 *  4. Se vuelve a codificar en JPEG: así se borran los metadatos (EXIF, GPS de la cámara).
 */
class ProcesadorFoto {
    private val rostros = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setMinFaceSize(0.05f)
            .build(),
    )
    private val textos = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun procesar(original: Bitmap, rotacion: Int): FotoProcesada = withContext(Dispatchers.Default) {
        val base = escalarYGirar(original, rotacion, 1600)
        val calidad = evaluarCalidad(base)
        val trabajo = base.copy(Bitmap.Config.ARGB_8888, true)
        val imagen = InputImage.fromBitmap(base, 0)

        val caras = runCatching { rostros.process(imagen).await() }.getOrDefault(emptyList())
        for (c in caras) pixelar(trabajo, crecer(c.boundingBox, 0.25f, trabajo))

        var placas = 0
        val texto = runCatching { textos.process(imagen).await() }.getOrNull()
        texto?.textBlocks?.forEach { bloque ->
            bloque.lines.forEach { linea ->
                val caja = linea.boundingBox
                if (caja != null && Placas.pareceplaca(linea.text)) {
                    pixelar(trabajo, crecer(caja, 0.2f, trabajo))
                    placas++
                }
            }
        }
        FotoProcesada(comprimir(trabajo), trabajo, caras.size, placas, calidad)
    }

    private fun escalarYGirar(b: Bitmap, rot: Int, maxLado: Int): Bitmap {
        val escala = minOf(1f, maxLado.toFloat() / max(b.width, b.height))
        val m = Matrix().apply {
            postScale(escala, escala)
            if (rot != 0) postRotate(rot.toFloat())
        }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }

    private fun evaluarCalidad(b: Bitmap): CalidadFoto.Resultado {
        val lado = 256
        val chica = Bitmap.createScaledBitmap(b, lado, (lado * b.height / b.width.toFloat()).roundToInt().coerceAtLeast(3), true)
        val px = IntArray(chica.width * chica.height)
        chica.getPixels(px, 0, chica.width, 0, 0, chica.width, chica.height)
        val luma = IntArray(px.size) { i ->
            val c = px[i]
            ((Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000)
        }
        return CalidadFoto.evaluar(luma, chica.width, chica.height)
    }

    private fun crecer(r: Rect, f: Float, b: Bitmap): Rect {
        val dx = (r.width() * f).roundToInt()
        val dy = (r.height() * f).roundToInt()
        return Rect((r.left - dx).coerceAtLeast(0), (r.top - dy).coerceAtLeast(0), (r.right + dx).coerceAtMost(b.width), (r.bottom + dy).coerceAtMost(b.height))
    }

    /** Pixelado fuerte: no se puede revertir (a diferencia de un desenfoque suave). */
    private fun pixelar(b: Bitmap, r: Rect) {
        if (r.width() < 4 || r.height() < 4) return
        val recorte = Bitmap.createBitmap(b, r.left, r.top, r.width(), r.height())
        val chico = Bitmap.createScaledBitmap(recorte, max(1, r.width() / 14), max(1, r.height() / 14), false)
        val grande = Bitmap.createScaledBitmap(chico, r.width(), r.height(), false)
        Canvas(b).drawBitmap(grande, r.left.toFloat(), r.top.toFloat(), Paint())
    }

    /** JPEG de máximo ~450 KB (el puente acepta hasta 1.5 MB). */
    private fun comprimir(b: Bitmap): ByteArray {
        var q = 82
        while (true) {
            val out = ByteArrayOutputStream()
            b.compress(Bitmap.CompressFormat.JPEG, q, out)
            val bytes = out.toByteArray()
            if (bytes.size <= 450_000 || q <= 45) return bytes
            q -= 10
        }
    }
}
