package mx.celayareporta.app.trabajo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import mx.celayareporta.app.CelayaReportaApp
import mx.celayareporta.app.MainActivity
import mx.celayareporta.app.R
import mx.celayareporta.app.datos.recordar
import mx.celayareporta.app.datos.red.EntradaClasificar
import mx.celayareporta.app.datos.red.ErrorApi
import mx.celayareporta.app.datos.red.JsonApp
import mx.celayareporta.app.datos.red.Propuesta
import mx.celayareporta.app.datos.red.SinConexion
import java.io.File
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Sin cuenta de pago de Apple no hay push en iOS, así que las dos apps usan el
 * mismo método: revisar en segundo plano y lanzar AVISOS LOCALES.
 */
object Avisos {
    const val CANAL = "estatus"
    const val EXTRA_REPORTE = "reporteId"
    const val EXTRA_PENDIENTE = "pendienteId"

    fun crearCanal(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val c = NotificationChannel(CANAL, ctx.getString(R.string.canal_avisos), NotificationManager.IMPORTANCE_DEFAULT)
            c.description = ctx.getString(R.string.canal_avisos_desc)
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(c)
        }
    }

    fun mostrar(ctx: Context, id: Int, titulo: String, texto: String, reporteId: String? = null, pendienteId: String? = null) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val abrir = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            reporteId?.let { putExtra(EXTRA_REPORTE, it) }
            pendienteId?.let { putExtra(EXTRA_PENDIENTE, it) }
        }
        val pi = PendingIntent.getActivity(ctx, id, abrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_aviso)
            .setColor(0xFF611232.toInt())
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }
}

/** Cada ~15 min (cuando hay internet): ¿cambió el estatus de algún reporte mío? */
class SincronizarWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as CelayaReportaApp).contenedor
        if (c.repo.esDemo) return Result.success()
        return try {
            val previos = c.base.reportes().todos().associateBy { it.id }
            for (r in c.repo.misReportes()) {
                val antes = previos[r.id]
                val cambio = antes != null && (antes.estatus != r.estatus || antes.eventos < r.eventos.size)
                c.base.recordar(r)
                if (cambio) {
                    val que = r.incidencia?.nombre ?: "tu reporte"
                    val obs = r.observaciones?.takeIf { it.isNotBlank() }?.let { " La cuadrilla escribió: \"$it\"." } ?: ""
                    Avisos.mostrar(applicationContext, r.id.hashCode(), "$que: ${r.estatusTexto}", "Folio ${r.folio ?: "—"}.$obs", reporteId = r.id)
                }
            }
            Result.success()
        } catch (e: SinConexion) {
            Result.retry()
        } catch (e: Exception) {
            Result.success()
        }
    }
}

/** Reportes guardados SIN SEÑAL: al volver el internet, la IA los analiza y se avisa para revisarlos. */
class PendientesWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as CelayaReportaApp).contenedor
        val lista = c.base.pendientes().porAnalizar()
        for (p in lista) {
            try {
                val foto = p.fotoRuta?.let { File(it) }?.takeIf { it.exists() }?.readBytes()
                val prop = c.repo.clasificar(
                    EntradaClasificar(
                        foto = foto?.let { Base64.getEncoder().encodeToString(it) },
                        texto = p.texto,
                        lat = p.lat,
                        lng = p.lng,
                        precisionM = p.precisionM,
                        enElLugar = p.enElLugar,
                        capturadaEn = p.capturadaEn,
                        diferida = true,
                    ),
                )
                c.base.pendientes().guardar(p.copy(estado = "listo_para_revisar", propuestaJson = JsonApp.encodeToString(Propuesta.serializer(), prop)))
                Avisos.mostrar(applicationContext, p.id.hashCode(), "Tu reporte está listo para revisar", "Volvió la señal y ya lo analizamos. Revísalo y envíalo.", pendienteId = p.id)
            } catch (e: SinConexion) {
                return Result.retry()
            } catch (e: ErrorApi) {
                c.base.pendientes().guardar(p.copy(estado = "error", error = e.message))
            }
        }
        return Result.success()
    }
}

object Programador {
    private val conRed = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun arrancar(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        wm.enqueueUniquePeriodicWork(
            "sincronizar",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SincronizarWorker>(15, TimeUnit.MINUTES).setConstraints(conRed).build(),
        )
        revisarPendientes(ctx)
    }

    fun revisarPendientes(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            "pendientes",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<PendientesWorker>().setConstraints(conRed).build(),
        )
    }

    fun sincronizarYa(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            "sincronizar_ya",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SincronizarWorker>().setConstraints(conRed).build(),
        )
    }
}

/** Guarda la foto procesada en el teléfono (para la cola sin señal y para verla en el detalle). */
fun guardarFotoLocal(ctx: Context, nombre: String, jpeg: ByteArray): String {
    val dir = File(ctx.filesDir, "fotos").apply { mkdirs() }
    val f = File(dir, "$nombre.jpg")
    f.writeBytes(jpeg)
    return f.absolutePath
}
