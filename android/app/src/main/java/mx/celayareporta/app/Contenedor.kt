package mx.celayareporta.app

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import mx.celayareporta.app.datos.CifradoLocal
import mx.celayareporta.app.datos.Preferencias
import mx.celayareporta.app.datos.Repositorio
import mx.celayareporta.app.datos.RepositorioDemo
import mx.celayareporta.app.datos.RepositorioRemoto
import mx.celayareporta.app.datos.local.BaseLocal
import mx.celayareporta.app.datos.red.ApiCliente
import mx.celayareporta.app.datos.red.Contacto
import mx.celayareporta.app.datos.red.FirmadorKeystore
import mx.celayareporta.app.datos.red.JsonApp
import mx.celayareporta.app.dominio.Ubicador
import mx.celayareporta.app.ia.ProcesadorFoto
import mx.celayareporta.app.voz.Lector

/** Dependencias de la app, armadas a mano (sin librerías de inyección). */
class Contenedor(
    val ctx: Context,
    val prefs: Preferencias,
    val base: BaseLocal,
    private val remoto: Repositorio?,
    val demo: RepositorioDemo,
    val ubicador: Ubicador,
    val procesador: ProcesadorFoto?,
    val lector: Lector?,
    private val cifrado: CifradoLocal?,
) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _modoDemo = MutableStateFlow(remoto == null)
    val modoDemo: StateFlow<Boolean> = _modoDemo

    /** En modo demostración todo funciona sin servidor. */
    val repo: Repositorio get() = if (_modoDemo.value || remoto == null) demo else remoto

    init {
        alcance.launch { prefs.ajustes.collect { _modoDemo.value = remoto == null || it.modoDemo } }
    }

    suspend fun contacto(): Contacto {
        val c = prefs.contactoCifrado() ?: return Contacto()
        val texto = cifrado?.descifrar(c) ?: return Contacto()
        return runCatching { JsonApp.decodeFromString(Contacto.serializer(), texto) }.getOrDefault(Contacto())
    }

    suspend fun guardarContacto(c: Contacto) {
        val cf = cifrado ?: return
        prefs.guardarContactoCifrado(if (c.vacio) null else cf.cifrar(JsonApp.encodeToString(Contacto.serializer(), c)))
    }

    companion object {
        fun crear(ctx: Context): Contenedor {
            val prefs = Preferencias(ctx)
            val urlOverride = MutableStateFlow("")
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            scope.launch { prefs.ajustes.collect { urlOverride.value = it.servidorUrl } }
            val api = ApiCliente(
                baseUrl = { urlOverride.value.ifBlank { BuildConfig.PUENTE_URL } },
                firmador = FirmadorKeystore(),
                pines = BuildConfig.PINES_TLS,
                versionApp = BuildConfig.VERSION_NAME,
            )
            return Contenedor(
                ctx = ctx,
                prefs = prefs,
                base = BaseLocal.crear(ctx),
                remoto = RepositorioRemoto(api, ctx),
                demo = RepositorioDemo(),
                ubicador = Ubicador(ctx),
                procesador = ProcesadorFoto(),
                lector = Lector(ctx),
                cifrado = CifradoLocal(),
            )
        }
    }
}
