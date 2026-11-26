package mx.celayareporta.app.datos.red

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import okhttp3.CertificatePinner
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Error con mensaje para el vecino, tal como lo manda el puente. */
class ErrorApi(val codigo: String, override val message: String, val http: Int) : Exception(message)

/** No hubo internet o el puente no respondió. */
class SinConexion(causa: Throwable? = null) : Exception("Sin conexión", causa)

/**
 * Cliente del puente: TLS (con certificado fijado si se configuró), token corto
 * y firma del teléfono en cada solicitud. Si el token vence, se renueva solo.
 */
class ApiCliente(
    private val baseUrl: () -> String,
    private val firmador: Firmador,
    pines: String = "",
    private val versionApp: String = "0.1.0",
) {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .apply {
            val lista = pines.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            if (lista.isNotEmpty()) {
                val host = runCatching { baseUrl().toHttpUrl().host }.getOrNull()
                if (host != null) certificatePinner(CertificatePinner.Builder().apply { lista.forEach { add(host, "sha256/$it") } }.build())
            }
        }
        .build()

    private val json = JsonApp
    private val candado = Mutex()
    @Volatile private var token: String? = null
    @Volatile private var expiraMs: Long = 0

    private suspend fun asegurarSesion() = candado.withLock {
        if (token != null && System.currentTimeMillis() < expiraMs - 60_000) return@withLock
        val cuerpo = json.encodeToString(AltaDispositivo.serializer(), AltaDispositivo(firmador.llavePublica, "android", Build.MODEL?.take(60), versionApp))
        val r = crudo("POST", "/v1/dispositivos", cuerpo, conToken = false)
        val reg = json.decodeFromString(RespuestaRegistro.serializer(), r)
        token = reg.token
        expiraMs = runCatching { Instant.parse(reg.expira).toEpochMilli() }.getOrDefault(System.currentTimeMillis() + 10 * 60_000)
    }

    private suspend fun crudo(metodo: String, ruta: String, cuerpo: String?, conToken: Boolean): String = withContext(Dispatchers.IO) {
        val fecha = Instant.now().toString()
        val firma = firmador.firmar(Canonico.texto(metodo, ruta, fecha, cuerpo ?: "").toByteArray(Charsets.UTF_8))
        val b = Request.Builder()
            .url(baseUrl().trimEnd('/') + ruta)
            .header("X-Fecha", fecha)
            .header("X-Firma", firma)
            .header("User-Agent", "CelayaReporta-Android/$versionApp")
        if (conToken) token?.let { b.header("Authorization", "Bearer $it") }
        val tipo = "application/json; charset=utf-8".toMediaType()
        when (metodo) {
            "GET" -> b.get()
            "DELETE" -> if (cuerpo != null) b.delete(cuerpo.toRequestBody(tipo)) else b.delete()
            else -> b.method(metodo, (cuerpo ?: "").toRequestBody(tipo))
        }
        val resp = try {
            http.newCall(b.build()).execute()
        } catch (e: IOException) {
            throw SinConexion(e)
        }
        resp.use {
            val texto = it.body?.string().orEmpty()
            if (!it.isSuccessful) {
                val err = runCatching { json.decodeFromString(CuerpoError.serializer(), texto).error }.getOrNull()
                throw ErrorApi(err?.codigo ?: "http_${it.code}", err?.mensaje ?: "El servidor respondió ${it.code}.", it.code)
            }
            texto
        }
    }

    private suspend fun pedir(metodo: String, ruta: String, cuerpo: String?): String {
        asegurarSesion()
        return try {
            crudo(metodo, ruta, cuerpo, conToken = true)
        } catch (e: ErrorApi) {
            if (e.http == 401 && e.codigo in setOf("sesion_vencida", "dispositivo_desconocido")) {
                token = null
                asegurarSesion()
                crudo(metodo, ruta, cuerpo, conToken = true)
            } else throw e
        }
    }

    suspend fun <R> get(ruta: String, des: KSerializer<R>): R = json.decodeFromString(des, pedir("GET", ruta, null))

    suspend fun <T, R> post(ruta: String, datos: T, ser: KSerializer<T>, des: KSerializer<R>): R =
        json.decodeFromString(des, pedir("POST", ruta, json.encodeToString(ser, datos)))

    suspend fun <R> postVacio(ruta: String, des: KSerializer<R>): R = json.decodeFromString(des, pedir("POST", ruta, null))

    suspend fun delete(ruta: String) {
        pedir("DELETE", ruta, null)
    }

    fun olvidarSesion() {
        token = null
    }
}
