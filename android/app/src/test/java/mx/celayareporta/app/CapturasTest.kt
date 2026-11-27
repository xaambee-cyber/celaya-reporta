package mx.celayareporta.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import mx.celayareporta.app.datos.Ajustes
import mx.celayareporta.app.datos.Preferencias
import mx.celayareporta.app.datos.RepositorioDemo
import mx.celayareporta.app.datos.local.BaseLocal
import mx.celayareporta.app.datos.red.Contacto
import mx.celayareporta.app.datos.red.Evento
import mx.celayareporta.app.datos.red.Reporte
import mx.celayareporta.app.datos.red.UbicacionReporte
import mx.celayareporta.app.dominio.CalidadFoto
import mx.celayareporta.app.dominio.Incidencias
import mx.celayareporta.app.dominio.Ubicador
import mx.celayareporta.app.dominio.ligaMaps
import mx.celayareporta.app.ia.FotoProcesada
import mx.celayareporta.app.ui.ajustes.AjustesScreen
import mx.celayareporta.app.ui.componentes.LocalMapasActivos
import mx.celayareporta.app.ui.guia.Bienvenida
import mx.celayareporta.app.ui.guia.CapaGuia
import mx.celayareporta.app.ui.guia.GuiaEstado
import mx.celayareporta.app.ui.guia.LocalGuia
import mx.celayareporta.app.ui.guias.GuiaDetalle
import mx.celayareporta.app.ui.inicio.InicioScreen
import mx.celayareporta.app.ui.inicio.PASOS_GUIA_INICIO
import mx.celayareporta.app.ui.inicio.ResumenInicio
import mx.celayareporta.app.ui.intro.AnimLogo
import mx.celayareporta.app.ui.intro.IntroLogo
import mx.celayareporta.app.ui.intro.LogoOficial
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import mx.celayareporta.app.ui.reportar.Analizando
import mx.celayareporta.app.ui.reportar.Enviado
import mx.celayareporta.app.ui.reportar.Fase
import mx.celayareporta.app.ui.reportar.FotoTomada
import mx.celayareporta.app.ui.reportar.ModoTextoScreen
import mx.celayareporta.app.ui.reportar.ReportarViewModel
import mx.celayareporta.app.ui.reportar.RevisarScreen
import mx.celayareporta.app.ui.seguimiento.DetalleScreen
import mx.celayareporta.app.ui.seguimiento.MisReportesScreen
import mx.celayareporta.app.ui.seguimiento.SeguimientoViewModel
import mx.celayareporta.app.ui.tema.CelayaTema
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * Capturas automáticas de cada pantalla (Roborazzi + Robolectric): permiten revisar
 * el diseño sin teléfono. Se guardan en app/build/capturas/.
 *   ./gradlew :app:recordRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi", application = Application::class)
class CapturasTest {
    @get:Rule val regla = createComposeRule()

    private fun contenedor(demo: RepositorioDemo = RepositorioDemo(0)): Contenedor {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        // GPS falso: en la PC no hay GPS y la espera real colgaría la prueba.
        val gps = object : Ubicador(ctx) {
            override suspend fun actual(timeoutMs: Long) = mx.celayareporta.app.dominio.CENTRO_CELAYA
        }
        return Contenedor(ctx, Preferencias(ctx), BaseLocal.enMemoria(ctx), null, demo, gps, null, null, null)
    }

    private fun pantalla(nombre: String, modoFacil: Boolean = false, altoContraste: Boolean = false, tema: String = "claro", esperar: (() -> Boolean)? = null, contenido: @Composable () -> Unit) {
        regla.setContent {
            CelayaTema(modoFacil = modoFacil, altoContraste = altoContraste, tema = tema, reducirMovimiento = true) {
                CompositionLocalProvider(LocalMapasActivos provides false) {
                    Box(Modifier.fillMaxSize()) { contenido() }
                }
            }
        }
        if (esperar != null) regla.waitUntil(20_000, esperar)
        regla.waitForIdle()
        regla.onRoot().captureRoboImage("build/capturas/$nombre.png")
    }

    private fun fotoFalsa(oscura: Boolean = false): FotoProcesada {
        val b = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        if (oscura) c.drawColor(Color.rgb(14, 14, 18)) else {
            c.drawColor(Color.rgb(46, 58, 92))
            val p = Paint().apply { color = Color.rgb(120, 120, 120); strokeWidth = 26f }
            c.drawLine(400f, 600f, 400f, 120f, p)
            c.drawLine(400f, 120f, 520f, 150f, p)
            p.color = Color.rgb(60, 60, 60)
            c.drawRect(500f, 140f, 580f, 175f, p)
            p.color = Color.rgb(80, 80, 80)
            c.drawRect(0f, 520f, 800f, 600f, p)
        }
        val calidad = if (oscura) CalidadFoto.Resultado(CalidadFoto.Problema.OSCURA, 14.0, 2.0) else CalidadFoto.Resultado(CalidadFoto.Problema.NINGUNO, 90.0, 300.0)
        return FotoProcesada(ByteArray(16), b, if (oscura) 0 else 1, 0, calidad)
    }

    private fun reporteEjemplo(estatus: Int, haceH: Long = 30): Reporte {
        val creado = Instant.now().minusSeconds(haceH * 3600).toString()
        val eventos = buildList {
            add(Evento("app", null, "Enviado desde la app", fecha = creado))
            add(Evento("siac", 1, "Recibido por el municipio · folio 49301", fecha = creado))
            if (estatus >= 2) add(Evento("siac", 2, "En proceso", "CUADRILLA ASIGNADA, SE CAMBIA FOTOCELDA MAÑANA", Instant.now().minusSeconds(4 * 3600).toString()))
            if (estatus >= 3) add(Evento("siac", 3, "Resuelto", "SE REPARÓ LUMINARIA Y SE PROBÓ FOTOCELDA", Instant.now().minusSeconds(600).toString()))
        }
        return Reporte(
            id = "r_ej_$estatus", folio = "49301", estado = "enviado", estatus = estatus,
            estatusTexto = listOf("", "Recibido", "En proceso", "Resuelto")[estatus],
            incidencia = Incidencias.porId("lampara_apagada")!!.copy(area = "Alumbrado Público", plazoDias = 5),
            plazoDias = 5, vecinosSumados = 2,
            ubicacion = UbicacionReporte(20.5222, -100.8122, "Portal Independencia", "S/N", "Calle Hidalgo", "Calle Manuel Doblado", 2, "ZONA CENTRO", ligaMaps(20.5222, -100.8122)),
            descripcion = "Frente al jardín, el poste de concreto", creado = creado, eventos = eventos,
        )
    }

    @Test fun c01_intro() = pantalla("01-intro") { IntroLogo(reducirMovimiento = true) {} }

    @Test fun c02_bienvenida() = pantalla("02-bienvenida") { Bienvenida(Ajustes(), {}, {}) }

    @Test fun c03_inicio() = pantalla("03-inicio") {
        InicioScreen(ResumenInicio(abiertos = 2, resueltos = 5, listos = 1), {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun c04_inicio_guia_activa() = pantalla("04-inicio-guia-activa") {
        val g = remember { GuiaEstado() }
        CompositionLocalProvider(LocalGuia provides g) {
            InicioScreen(ResumenInicio(), {}, {}, {}, {}, {}, {}, {})
            CapaGuia(PASOS_GUIA_INICIO, g) {}
        }
    }

    @Test fun c05_foto_no_se_ve() {
        val vm = ReportarViewModel(contenedor())
        vm.ponerFoto(fotoFalsa(oscura = true))
        pantalla("05-foto-no-se-ve") { FotoTomada(vm, vm.borrador.value) {} }
    }

    @Test fun c06_foto_lista() {
        val vm = ReportarViewModel(contenedor())
        vm.ponerPunto(20.5222, -100.8122)
        vm.ponerFoto(fotoFalsa())
        pantalla("06-foto-lista") { FotoTomada(vm, vm.borrador.value) {} }
    }

    @Test fun c07_analizando() = pantalla("07-analizando") { Analizando(fotoFalsa()) }

    private fun revisar(nombre: String, texto: String, conFoto: Boolean, modoFacil: Boolean = false) {
        val c = contenedor()
        val vm = ReportarViewModel(c)
        vm.ponerPunto(20.5222, -100.8122)
        vm.ponerTexto(texto)
        if (conFoto) vm.ponerFoto(fotoFalsa())
        vm.analizar()
        regla.waitUntil(8_000) { vm.fase.value == Fase.Revisando }
        pantalla(nombre, modoFacil = modoFacil) { RevisarScreen(vm, {}, {}, {}) }
    }

    @Test fun c08_revisar_propuesta() = revisar("08-revisar-propuesta", "La lámpara de la esquina no prende y está bien oscuro", conFoto = true)

    @Test fun c09_revisar_pregunta() = revisar("09-revisar-pregunta", "", conFoto = true)

    @Test fun c10_revisar_jumapa() = revisar("10-revisar-jumapa", "Hay una fuga de agua enorme en la esquina", conFoto = false)

    @Test fun c11_enviado() = pantalla("11-enviado") { Enviado(reporteEjemplo(1, 0), {}, {}) }

    @Test fun c12_mis_reportes() {
        val demo = RepositorioDemo(0)
        demo.sembrar(reporteEjemplo(1, 0).copy(id = "a"), 10_000)
        demo.sembrar(reporteEjemplo(1).copy(id = "b", incidencia = Incidencias.porId("bache"), folio = "49288"), 120_000)
        demo.sembrar(reporteEjemplo(1).copy(id = "c", incidencia = Incidencias.porId("arbol_riesgo"), folio = "49270"), 400_000)
        val vm = SeguimientoViewModel(contenedor(demo))
        pantalla("12-mis-reportes") { MisReportesScreen(vm, {}, {}, {}, {}) }
    }

    @Test fun c13_detalle() {
        val demo = RepositorioDemo(0)
        demo.sembrar(reporteEjemplo(1), 120_000)
        val vm = SeguimientoViewModel(contenedor(demo))
        pantalla("13-detalle", esperar = { vm.detalle.value != null }) { DetalleScreen(vm, "r_ej_1") {} }
    }

    @Test fun c20_detalle_resuelto_encuesta() {
        val demo = RepositorioDemo(0)
        demo.sembrar(reporteEjemplo(1), 200_000)
        val vm = SeguimientoViewModel(contenedor(demo))
        pantalla("20-detalle-resuelto", esperar = { vm.detalle.value != null }) { DetalleScreen(vm, "r_ej_1") {} }
    }

    @Test fun c21_cerca() {
        val vm = SeguimientoViewModel(contenedor())
        pantalla("21-cerca-de-ti", esperar = { vm.cercanos.value != null }) { mx.celayareporta.app.ui.seguimiento.CercaScreen(vm) {} }
    }

    /** Cuatro momentos de la intro animada, para revisar que cada pieza del logo entra bien. */
    @Test fun c23_intro_cuadros() = pantalla("23-intro-cuadros") {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
        ) {
            listOf(
                AnimLogo(ave = 0.55f, simbolo = 0f, rama = 0f, texto = 0f, lema = 0f, gobierno = 0f),
                AnimLogo(ave = 1f, simbolo = 0.45f, rama = 0f, texto = 0f, lema = 0f, gobierno = 0f),
                AnimLogo(ave = 1f, simbolo = 1f, rama = 0.6f, texto = 0.45f, lema = 0f, gobierno = 0f),
                AnimLogo.COMPLETO,
            ).forEach { LogoOficial(Modifier.fillMaxWidth(), it) }
        }
    }

    @Test fun c22_guias() = pantalla("22-guias") { mx.celayareporta.app.ui.guias.GuiasScreen({}, {}) }

    @Test fun c14_modo_texto() {
        val vm = ReportarViewModel(contenedor())
        vm.ponerEnElLugar(false)
        vm.ponerTexto("Ya van tres días que no pasa el camión de la basura")
        pantalla("14-modo-texto") { ModoTextoScreen(vm, RepositorioDemo(0)) {} }
    }

    @Test fun c15_guia_jumapa() = pantalla("15-guia-jumapa") { GuiaDetalle("jumapa", {}) }

    @Test fun c16_ajustes() = pantalla("16-ajustes") {
        AjustesScreen(Ajustes(modoFacil = true, leerEnVoz = true), Contacto(nombre = "Vecina de Celaya", telefono = "461 000 0000"), "https://x/privacidad", {}, {}, {}, {}, {})
    }

    @Test fun c17_inicio_modo_facil_contraste() = pantalla("17-inicio-facil-contraste", modoFacil = true, altoContraste = true) {
        InicioScreen(ResumenInicio(abiertos = 1), {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun c18_inicio_oscuro() = pantalla("18-inicio-oscuro", tema = "oscuro") {
        InicioScreen(ResumenInicio(abiertos = 1, resueltos = 2), {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun c19_revisar_modo_facil() = revisar("19-revisar-modo-facil", "Hay un bache enorme frente a la escuela", conFoto = false, modoFacil = true)

    /**
     * Fotogramas de una animación: el reloj queda congelado y se captura en cada [ms].
     * (Las animaciones infinitas no corren en pruebas; se ven en su primer cuadro.)
     */
    private fun cuadros(nombre: String, ms: List<Long>, contenido: @Composable () -> Unit) {
        regla.mainClock.autoAdvance = false
        regla.setContent {
            CelayaTema(tema = "claro", reducirMovimiento = false) {
                CompositionLocalProvider(LocalMapasActivos provides false) { Box(Modifier.fillMaxSize()) { contenido() } }
            }
        }
        var t = 0L
        ms.forEachIndexed { i, m ->
            regla.mainClock.advanceTimeBy(m - t)
            t = m
            regla.onRoot().captureRoboImage("build/capturas/$nombre-${i + 1}.png")
        }
    }

    @Test fun c24_enviado_cuadros() = cuadros("24-enviado", listOf(450, 1100, 1900, 3400)) { Enviado(reporteEjemplo(1, 0), {}, {}) }

    @Test fun c25_seguimiento_cuadros() = cuadros("25-seguimiento", listOf(350, 1000, 1700, 2600)) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(16.dp)) {
            mx.celayareporta.app.ui.componentes.Tarjeta { mx.celayareporta.app.ui.componentes.LineaTiempo(3, reporteEjemplo(3).eventos) }
        }
    }

    @Test fun c26_inicio_cuadros() = cuadros("26-inicio", listOf(250, 800, 1800)) {
        InicioScreen(ResumenInicio(abiertos = 2, resueltos = 5), {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun c27_guia_cfe() = pantalla("27-guia-cfe") { GuiaDetalle("cfe", {}) }

    /** GPS que no responde (sin permiso o sin señal): debe salir el aviso con el mapa, no quedarse cargando. */
    @Test fun c28_modo_texto_sin_gps() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        org.robolectric.Shadows.shadowOf(ctx).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val sinGps = object : Ubicador(ctx) {
            override suspend fun actual(timeoutMs: Long): mx.celayareporta.app.dominio.Punto? = null
        }
        val c = Contenedor(ctx, Preferencias(ctx), BaseLocal.enMemoria(ctx), null, RepositorioDemo(0), sinGps, null, null, null)
        val vm = ReportarViewModel(c)
        vm.ponerTexto("La lámpara de la esquina no prende")
        vm.buscarUbicacion()
        pantalla("28-modo-texto-sin-gps", esperar = { vm.ubicacionFallida.value }) { ModoTextoScreen(vm, RepositorioDemo(0)) {} }
    }
}
