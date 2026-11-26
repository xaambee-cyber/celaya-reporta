package mx.celayareporta.app.datos

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.almacen: DataStore<Preferences> by preferencesDataStore(name = "ajustes")

/** Accesibilidad y tema. Todo se puede cambiar en Ajustes. */
data class Ajustes(
    val modoFacil: Boolean = false,
    val altoContraste: Boolean = false,
    val leerEnVoz: Boolean = false,
    val reducirMovimiento: Boolean = false,
    /** sistema | claro | oscuro */
    val tema: String = "sistema",
    val onboardingVisto: Boolean = false,
    val guiaInicioVista: Boolean = false,
    val servidorUrl: String = "",
    val modoDemo: Boolean = false,
)

class Preferencias(private val ctx: Context) {
    private object K {
        val modoFacil = booleanPreferencesKey("modo_facil")
        val altoContraste = booleanPreferencesKey("alto_contraste")
        val leerEnVoz = booleanPreferencesKey("leer_en_voz")
        val reducirMovimiento = booleanPreferencesKey("reducir_movimiento")
        val tema = stringPreferencesKey("tema")
        val onboarding = booleanPreferencesKey("onboarding_visto")
        val guiaInicio = booleanPreferencesKey("guia_inicio_vista")
        val servidor = stringPreferencesKey("servidor_url")
        val demo = booleanPreferencesKey("modo_demo")
        val contacto = stringPreferencesKey("contacto_cifrado")
        val introDia = stringPreferencesKey("intro_dia")
    }

    val ajustes: Flow<Ajustes> = ctx.almacen.data.map { p ->
        Ajustes(
            modoFacil = p[K.modoFacil] ?: false,
            altoContraste = p[K.altoContraste] ?: false,
            leerEnVoz = p[K.leerEnVoz] ?: false,
            reducirMovimiento = p[K.reducirMovimiento] ?: false,
            tema = p[K.tema] ?: "sistema",
            onboardingVisto = p[K.onboarding] ?: false,
            guiaInicioVista = p[K.guiaInicio] ?: false,
            servidorUrl = p[K.servidor] ?: "",
            modoDemo = p[K.demo] ?: false,
        )
    }

    suspend fun actual(): Ajustes = ajustes.first()

    suspend fun cambiar(bloque: (MutableAjustes) -> Unit) {
        ctx.almacen.edit { p ->
            val m = MutableAjustes(p)
            bloque(m)
        }
    }

    class MutableAjustes internal constructor(private val p: androidx.datastore.preferences.core.MutablePreferences) {
        var modoFacil: Boolean
            get() = p[K.modoFacil] ?: false
            set(v) { p[K.modoFacil] = v }
        var altoContraste: Boolean
            get() = p[K.altoContraste] ?: false
            set(v) { p[K.altoContraste] = v }
        var leerEnVoz: Boolean
            get() = p[K.leerEnVoz] ?: false
            set(v) { p[K.leerEnVoz] = v }
        var reducirMovimiento: Boolean
            get() = p[K.reducirMovimiento] ?: false
            set(v) { p[K.reducirMovimiento] = v }
        var tema: String
            get() = p[K.tema] ?: "sistema"
            set(v) { p[K.tema] = v }
        var onboardingVisto: Boolean
            get() = p[K.onboarding] ?: false
            set(v) { p[K.onboarding] = v }
        var guiaInicioVista: Boolean
            get() = p[K.guiaInicio] ?: false
            set(v) { p[K.guiaInicio] = v }
        var servidorUrl: String
            get() = p[K.servidor] ?: ""
            set(v) { p[K.servidor] = v }
        var modoDemo: Boolean
            get() = p[K.demo] ?: false
            set(v) { p[K.demo] = v }
    }

    suspend fun contactoCifrado(): String? = ctx.almacen.data.first()[K.contacto]
    suspend fun guardarContactoCifrado(v: String?) {
        ctx.almacen.edit { if (v == null) it.remove(K.contacto) else it[K.contacto] = v }
    }

    /** La intro completa se ve una vez al día; después es instantánea. */
    suspend fun introVistaHoy(hoy: String): Boolean = ctx.almacen.data.first()[K.introDia] == hoy
    suspend fun marcarIntro(hoy: String) {
        ctx.almacen.edit { it[K.introDia] = hoy }
    }

    suspend fun borrarTodo() {
        ctx.almacen.edit { it.clear() }
    }
}
