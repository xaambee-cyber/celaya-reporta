package mx.celayareporta.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import mx.celayareporta.app.ui.componentes.Enfatizada
import mx.celayareporta.app.ui.componentes.Estandar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import mx.celayareporta.app.BuildConfig
import mx.celayareporta.app.Contenedor
import mx.celayareporta.app.datos.Ajustes
import mx.celayareporta.app.datos.red.Contacto
import mx.celayareporta.app.ui.ajustes.AjustesScreen
import mx.celayareporta.app.ui.guia.Bienvenida
import mx.celayareporta.app.ui.guia.CapaGuia
import mx.celayareporta.app.ui.guia.GuiaEstado
import mx.celayareporta.app.ui.guia.LocalGuia
import mx.celayareporta.app.ui.guias.GuiaDetalle
import mx.celayareporta.app.ui.guias.GuiasScreen
import mx.celayareporta.app.ui.inicio.InicioScreen
import mx.celayareporta.app.ui.inicio.PASOS_GUIA_INICIO
import mx.celayareporta.app.ui.intro.IntroLogo
import mx.celayareporta.app.ui.reportar.Analizando
import mx.celayareporta.app.ui.reportar.CamaraScreen
import mx.celayareporta.app.ui.reportar.Enviado
import mx.celayareporta.app.ui.reportar.Fase
import mx.celayareporta.app.ui.reportar.GuardadoSinSenal
import mx.celayareporta.app.ui.reportar.ModoTextoScreen
import mx.celayareporta.app.ui.reportar.ReportarViewModel
import mx.celayareporta.app.ui.reportar.RevisarScreen
import mx.celayareporta.app.ui.reportar.tienePermiso
import mx.celayareporta.app.ui.seguimiento.CercaScreen
import mx.celayareporta.app.ui.seguimiento.DetalleScreen
import mx.celayareporta.app.ui.seguimiento.MisReportesScreen
import mx.celayareporta.app.ui.seguimiento.SeguimientoViewModel
import mx.celayareporta.app.ui.tema.CelayaTema
import mx.celayareporta.app.ui.tema.Paleta
import java.io.File

@Composable
fun AppCelaya(c: Contenedor, destino: MutableStateFlow<String?>) {
    val ajustesOpc by c.prefs.ajustes.collectAsState(initial = null)
    val ajustes = ajustesOpc
    if (ajustes == null) {
        Box(Modifier.fillMaxSize().background(Paleta.Guinda700))
        return
    }
    CelayaTema(
        modoFacil = ajustes.modoFacil,
        altoContraste = ajustes.altoContraste,
        reducirMovimiento = ajustes.reducirMovimiento,
        leerEnVoz = ajustes.leerEnVoz,
        tema = ajustes.tema,
        decir = { if (ajustes.leerEnVoz) c.lector?.decir(it) },
    ) {
        Rutas(c, ajustes, destino)
    }
}

@Composable
private fun Rutas(c: Contenedor, ajustes: Ajustes, destino: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val guia = remember { GuiaEstado() }
    var mostrarGuia by remember { mutableStateOf(false) }
    val reportar: ReportarViewModel = viewModel { ReportarViewModel(c) }
    val seguimiento: SeguimientoViewModel = viewModel { SeguimientoViewModel(c) }
    val alcance = rememberCoroutineScope()
    val pendienteDestino by destino.collectAsState()
    val actual by nav.currentBackStackEntryAsState()
    val ctx = LocalContext.current

    fun guardar(a: Ajustes) = alcance.launch {
        c.prefs.cambiar {
            it.modoFacil = a.modoFacil; it.altoContraste = a.altoContraste; it.leerEnVoz = a.leerEnVoz
            it.reducirMovimiento = a.reducirMovimiento; it.tema = a.tema; it.modoDemo = a.modoDemo; it.servidorUrl = a.servidorUrl
        }
    }

    // Abrir desde una notificación (después de la intro).
    LaunchedEffect(pendienteDestino, actual?.destination?.route) {
        val d = pendienteDestino ?: return@LaunchedEffect
        if (actual?.destination?.route == "inicio") {
            if (d.startsWith("pendiente/")) reportar.cargarPendiente(d.removePrefix("pendiente/"))
            nav.navigate(d)
            destino.value = null
        }
    }

    val sinMovimiento = ajustes.reducirMovimiento
    // Eje compartido: la pantalla nueva entra un quinto del ancho y se posa (curva enfatizada);
    // la anterior se corre un poco y se desvanece. Desde la intro, el inicio se disuelve.
    val entrar: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when {
            sinMovimiento -> EnterTransition.None
            initialState.destination.route == "intro" -> fadeIn(tween(520)) + scaleIn(tween(620, easing = Enfatizada), initialScale = 0.96f)
            else -> slideInHorizontally(tween(440, easing = Enfatizada)) { it / 5 } + fadeIn(tween(260, delayMillis = 60))
        }
    }
    val salir: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when {
            sinMovimiento -> ExitTransition.None
            initialState.destination.route == "intro" -> fadeOut(tween(380))
            else -> slideOutHorizontally(tween(340, easing = Estandar)) { -it / 10 } + fadeOut(tween(200))
        }
    }
    val volver: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (sinMovimiento) EnterTransition.None else slideInHorizontally(tween(440, easing = Enfatizada)) { -it / 5 } + fadeIn(tween(260, delayMillis = 60))
    }
    val volverSalir: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (sinMovimiento) ExitTransition.None else slideOutHorizontally(tween(340, easing = Estandar)) { it / 8 } + fadeOut(tween(200))
    }

    CompositionLocalProvider(LocalGuia provides guia) {
        Box(Modifier.fillMaxSize()) {
            NavHost(nav, startDestination = "intro", enterTransition = entrar, exitTransition = salir, popEnterTransition = volver, popExitTransition = volverSalir) {
                composable("intro") {
                    IntroLogo(ajustes.reducirMovimiento) {
                        nav.navigate(if (ajustes.onboardingVisto) "inicio" else "bienvenida") { popUpTo("intro") { inclusive = true } }
                    }
                }
                composable("bienvenida") {
                    Bienvenida(ajustes, alCambiar = { guardar(it) }) {
                        alcance.launch { c.prefs.cambiar { it.onboardingVisto = true } }
                        nav.navigate("inicio") { popUpTo("bienvenida") { inclusive = true } }
                    }
                }
                composable("inicio") {
                    val resumen by seguimiento.resumen.collectAsState()
                    LaunchedEffect(Unit) {
                        if (!ajustes.guiaInicioVista) {
                            delay(500)
                            mostrarGuia = true
                        }
                    }
                    InicioScreen(
                        resumen = resumen,
                        alReportar = { reportar.nuevo(); nav.navigate("camara") },
                        alTexto = { reportar.nuevo(); nav.navigate("texto") },
                        alMisReportes = { nav.navigate("reportes") },
                        alCerca = { nav.navigate("cerca") },
                        alGuias = { nav.navigate("guias") },
                        alAjustes = { nav.navigate("ajustes") },
                        alAyuda = { mostrarGuia = true },
                    )
                }
                composable("camara") {
                    FlujoReporte(reportar, nav, esTexto = false) {
                        CamaraScreen(reportar, alVolver = { nav.popBackStack() }, alModoTexto = { reportar.otraFoto(); nav.navigate("texto") { popUpTo("camara") { inclusive = true } } })
                    }
                }
                composable("texto") {
                    FlujoReporte(reportar, nav, esTexto = true) {
                        ModoTextoScreen(reportar, c.repo, alVolver = { nav.popBackStack() })
                    }
                }
                composable("pendiente/{id}") {
                    FlujoReporte(reportar, nav, esTexto = true) {
                        ModoTextoScreen(reportar, c.repo, alVolver = { nav.popBackStack() })
                    }
                }
                composable("reportes") {
                    MisReportesScreen(
                        seguimiento,
                        alVolver = { nav.popBackStack() },
                        alAbrir = { nav.navigate("reporte/$it") },
                        alRevisarPendiente = { id -> reportar.cargarPendiente(id); nav.navigate("pendiente/$id") },
                        alReportar = { reportar.nuevo(); nav.navigate("camara") },
                    )
                }
                composable("reporte/{id}") { e ->
                    DetalleScreen(seguimiento, e.arguments?.getString("id").orEmpty(), alVolver = { if (!nav.popBackStack()) nav.navigate("inicio") })
                }
                composable("cerca") { CercaScreen(seguimiento, alVolver = { nav.popBackStack() }) }
                composable("guias") { GuiasScreen(alVolver = { nav.popBackStack() }, alAbrir = { nav.navigate("guia/$it") }) }
                composable("guia/{id}") { e ->
                    GuiaDetalle(e.arguments?.getString("id").orEmpty(), alVolver = { nav.popBackStack() }, alVerGuiaActiva = {
                        nav.popBackStack("inicio", inclusive = false)
                        mostrarGuia = true
                    })
                }
                composable("privacidad") { mx.celayareporta.app.ui.ajustes.PrivacidadScreen(alVolver = { nav.popBackStack() }) }
                composable("ajustes") {
                    var contacto by remember { mutableStateOf(Contacto()) }
                    LaunchedEffect(Unit) { contacto = c.contacto() }
                    AjustesScreen(
                        ajustes = ajustes,
                        contacto = contacto,
                        alVerPrivacidad = { nav.navigate("privacidad") },
                        alCambiar = { guardar(it) },
                        alGuardarContacto = { nuevo -> alcance.launch { c.guardarContacto(nuevo); contacto = c.contacto() } },
                        alBorrarDatos = {
                            alcance.launch {
                                runCatching { c.repo.borrarMisDatos() }
                                c.base.reportes().borrarTodo()
                                c.base.pendientes().borrarTodo()
                                c.prefs.guardarContactoCifrado(null)
                                File(ctx.filesDir, "fotos").deleteRecursively()
                                contacto = Contacto()
                            }
                        },
                        alVerGuia = {
                            nav.popBackStack("inicio", inclusive = false)
                            mostrarGuia = true
                        },
                        alVolver = { nav.popBackStack() },
                    )
                }
            }
            if (mostrarGuia && actual?.destination?.route == "inicio") {
                CapaGuia(PASOS_GUIA_INICIO, guia) {
                    mostrarGuia = false
                    alcance.launch { c.prefs.cambiar { it.guiaInicioVista = true } }
                }
            }
        }
    }
}

/** Decide qué pantalla del flujo de reporte se ve según la fase. */
@Composable
private fun FlujoReporte(vm: ReportarViewModel, nav: NavHostController, esTexto: Boolean, inicial: @Composable () -> Unit) {
    val fase by vm.fase.collectAsState()
    val b by vm.borrador.collectAsState()
    val ctx = LocalContext.current
    val permisoAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    when (val f = fase) {
        Fase.Analizando -> Analizando(b.foto)
        Fase.Revisando, Fase.Enviando -> RevisarScreen(
            vm,
            alVolver = { vm.volverAtras(esTexto) },
            alOtraFoto = {
                vm.otraFoto()
                if (esTexto) nav.navigate("camara") { popUpTo("inicio") }
            },
            alVerGuia = { nav.navigate("guia/$it") },
        )
        is Fase.Enviado -> {
            LaunchedEffect(f) {
                if (Build.VERSION.SDK_INT >= 33 && !tienePermiso(ctx, Manifest.permission.POST_NOTIFICATIONS)) permisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Enviado(
                f.reporte,
                alSeguimiento = { nav.navigate("reporte/${f.reporte.id}") { popUpTo("inicio") } },
                alInicio = { nav.popBackStack("inicio", inclusive = false) },
            )
        }
        Fase.GuardadoSinSenal -> GuardadoSinSenal(
            alMisReportes = { nav.navigate("reportes") { popUpTo("inicio") } },
            alInicio = { nav.popBackStack("inicio", inclusive = false) },
        )
        is Fase.Error -> {
            if (b.propuesta != null || b.incidencia != null) RevisarScreen(vm, alVolver = { nav.popBackStack() }, alOtraFoto = { vm.otraFoto() }, alVerGuia = { nav.navigate("guia/$it") }) else inicial()
            AlertDialog(
                onDismissRequest = vm::cerrarError,
                title = { Text("Atención") },
                text = { Text(f.mensaje) },
                confirmButton = { TextButton(onClick = vm::cerrarError) { Text("Entendido") } },
            )
        }
        else -> inicial()
    }
}
