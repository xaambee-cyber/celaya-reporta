package mx.celayareporta.app.ui.reportar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import mx.celayareporta.app.ui.fondo.fondoSuave
import mx.celayareporta.app.dominio.Punto
import mx.celayareporta.app.ui.componentes.Aviso
import mx.celayareporta.app.ui.componentes.BotonPrincipal
import mx.celayareporta.app.ui.componentes.BotonSecundario
import mx.celayareporta.app.ui.componentes.TipoAviso
import mx.celayareporta.app.ui.tema.LocalAccesibilidad
import mx.celayareporta.app.ui.tema.Paleta
import mx.celayareporta.app.voz.rememberDictado
import kotlin.coroutines.resume

fun tienePermiso(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

/**
 * Cámara EN VIVO. A propósito no hay botón de galería: solo cuentan fotos tomadas
 * en el momento (evita fotos viejas o bajadas de internet).
 */
@Composable
fun CamaraScreen(vm: ReportarViewModel, alVolver: () -> Unit, alModoTexto: () -> Unit) {
    val ctx = LocalContext.current
    val fase by vm.fase.collectAsState()
    val b by vm.borrador.collectAsState()
    var permisoCamara by remember { mutableStateOf(tienePermiso(ctx, Manifest.permission.CAMERA)) }
    var pedido by remember { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        permisoCamara = r[Manifest.permission.CAMERA] == true || tienePermiso(ctx, Manifest.permission.CAMERA)
        pedido = true
        if (r[Manifest.permission.ACCESS_FINE_LOCATION] == true || r[Manifest.permission.ACCESS_COARSE_LOCATION] == true) vm.buscarUbicacion()
    }
    LaunchedEffect(Unit) {
        val faltan = listOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).filterNot { tienePermiso(ctx, it) }
        if (faltan.isNotEmpty()) pedir.launch(faltan.toTypedArray()) else vm.buscarUbicacion()
    }

    when {
        fase == Fase.ProcesandoFoto -> Procesando()
        fase == Fase.FotoLista && b.foto != null -> FotoTomada(vm, b, alModoTexto)
        !permisoCamara && pedido -> SinPermisoCamara(alVolver, alModoTexto)
        permisoCamara -> Visor(vm, b.punto, alVolver, alModoTexto)
        else -> Box(Modifier.fillMaxSize().background(Color.Black))
    }
}

@Composable
private fun Visor(vm: ReportarViewModel, punto: Punto?, alVolver: () -> Unit, alModoTexto: () -> Unit) {
    val ctx = LocalContext.current
    val ciclo = LocalLifecycleOwner.current
    val vista = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val captura = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    var flash by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_AUTO) }
    var tomando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val acc = LocalAccesibilidad.current
    // Emulador para el video: foto de ejemplo en lugar de la cámara (solo depuración).
    val fotoGrabacion = remember { Grabacion.foto(ctx) }

    LaunchedEffect(Unit) {
        if (fotoGrabacion != null) return@LaunchedEffect
        val proveedor = proveedorCamara(ctx)
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(vista.surfaceProvider) }
        runCatching {
            proveedor.unbindAll()
            proveedor.bindToLifecycle(ciclo, CameraSelector.DEFAULT_BACK_CAMERA, preview, captura)
        }.onFailure { error = "No se pudo abrir la cámara." }
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() } }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (fotoGrabacion != null) {
            Image(fotoGrabacion.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            AndroidView(factory = { vista }, modifier = Modifier.fillMaxSize())
        }
        // Marco guía
        Box(Modifier.align(Alignment.Center).fillMaxWidth(0.82f).aspectRatio(0.8f).border(2.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(28.dp)))

        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = alVolver, modifier = Modifier.size(acc.toque)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Color.White) }
            Spacer(Modifier.weight(1f))
            ChipUbicacion(punto, vm.ubicacionFallida.collectAsState().value)
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = {
                    flash = if (flash == ImageCapture.FLASH_MODE_OFF) ImageCapture.FLASH_MODE_AUTO else ImageCapture.FLASH_MODE_OFF
                    captura.flashMode = flash
                },
                modifier = Modifier.size(acc.toque),
            ) {
                Icon(if (flash == ImageCapture.FLASH_MODE_OFF) Icons.Filled.FlashOff else Icons.Filled.FlashOn, if (flash == ImageCapture.FLASH_MODE_OFF) "Flash apagado" else "Flash automático", tint = Color.White)
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(error ?: "Apunta al problema y toma la foto", color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(90.dp).clickable(role = Role.Button, onClick = alModoTexto)) {
                    Icon(Icons.Filled.Keyboard, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    Text("Sin foto", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
                // Disparador
                Box(
                    Modifier.size(if (acc.modoFacil) 96.dp else 84.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)).padding(7.dp).clip(CircleShape)
                        .background(if (tomando) Paleta.Dorado else Color.White)
                        .clickable(enabled = !tomando, role = Role.Button) {
                            tomando = true
                            if (fotoGrabacion != null) {
                                tomando = false
                                vm.procesarFoto(fotoGrabacion.copy(fotoGrabacion.config ?: android.graphics.Bitmap.Config.ARGB_8888, true), 0)
                                return@clickable
                            }
                            captura.takePicture(
                                ContextCompat.getMainExecutor(ctx),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val rot = image.imageInfo.rotationDegrees
                                        val bmp = image.toBitmap()
                                        image.close()
                                        tomando = false
                                        vm.procesarFoto(bmp, rot)
                                    }

                                    override fun onError(e: ImageCaptureException) {
                                        tomando = false
                                        error = "No se pudo tomar la foto. Intenta otra vez."
                                    }
                                },
                            )
                        }
                        .semantics { contentDescription = "Tomar foto" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Paleta.Guinda700, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.width(90.dp))
            }
        }
    }
}

@Composable
private fun ChipUbicacion(p: Punto?, fallida: Boolean = false) {
    Surface(shape = RoundedCornerShape(99.dp), color = Color.Black.copy(alpha = 0.5f), contentColor = Color.White) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (p == null && !fallida) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
            else Icon(if (p == null) Icons.Filled.LocationOff else Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = Paleta.Dorado)
            Spacer(Modifier.width(6.dp))
            Text(
                if (p == null) (if (fallida) "Sin ubicación" else "Buscando ubicación…") else "Ubicación lista" + (p.precisionM?.let { " ±${it.toInt()} m" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun Procesando() {
    Column(Modifier.fillMaxSize().background(Color.Black), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(color = Paleta.Dorado)
        Spacer(Modifier.height(18.dp))
        Text("Protegiendo la privacidad…", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text("Difuminamos rostros y placas en tu teléfono", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Foto tomada: se ve si salió bien. Si no se distingue, se le dice y puede hacerlo a mano. */
@Composable
fun FotoTomada(vm: ReportarViewModel, b: Borrador, alModoTexto: () -> Unit) {
    val f = b.foto ?: return
    val dictado = rememberDictado { vm.ponerTexto((b.texto + " " + it).trim()) }
    Column(
        Modifier.fillMaxSize().fondoSuave().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Tu foto", style = MaterialTheme.typography.headlineMedium)
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
            Image(f.vista.asImageBitmap(), contentDescription = "Foto tomada", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f))
            if (f.rostros + f.placas > 0) {
                Surface(Modifier.align(Alignment.BottomStart).padding(10.dp), shape = RoundedCornerShape(99.dp), color = Color.Black.copy(alpha = 0.6f), contentColor = Color.White) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(etiquetaPrivacidad(f.rostros, f.placas), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (!f.calidad.ok) {
            Aviso(f.calidad.mensaje + " Puedes tomar otra o hacer el reporte a mano.", TipoAviso.ALERTA, titulo = "No se ve bien")
            BotonPrincipal("Tomar otra foto", alPulsar = vm::otraFoto, icono = Icons.Filled.Refresh)
            BotonSecundario("Hacerlo a mano", alPulsar = { vm.aMano() }, icono = Icons.Filled.Edit)
        } else {
            OutlinedTextField(
                value = b.texto,
                onValueChange = vm::ponerTexto,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Agrega un detalle (opcional)") },
                placeholder = { Text("Ej. lleva así desde el lunes") },
                trailingIcon = { IconButton(onClick = { dictado.iniciar() }) { Icon(Icons.Filled.Mic, "Dictar") } },
                shape = RoundedCornerShape(16.dp),
                minLines = 2,
            )
            BotonPrincipal("Analizar y continuar", alPulsar = vm::analizar, icono = Icons.Filled.AutoAwesome, habilitado = b.punto != null)
            val fallida by vm.ubicacionFallida.collectAsState()
            if (b.punto == null && fallida) {
                Aviso("No encontramos tu ubicación. Revisa el permiso y el GPS, o toca «¿Ya no estás en el lugar?» para marcarla en el mapa.", TipoAviso.ALERTA) {
                    TextButton(onClick = { vm.buscarUbicacion() }) { Text("Volver a buscar mi ubicación") }
                }
            } else if (b.punto == null) {
                Text("Esperando tu ubicación… Si tarda, puedes continuar sin foto y marcarla en el mapa.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BotonSecundario("Tomar otra", alPulsar = vm::otraFoto, icono = Icons.Filled.Refresh)
        }
        Text("¿Ya no estás en el lugar?", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = alModoTexto).padding(vertical = 8.dp))
    }
}

@Composable
private fun SinPermisoCamara(alVolver: () -> Unit, alModoTexto: () -> Unit) {
    Column(Modifier.fillMaxSize().fondoSuave().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Aviso("Para reportar con foto, la app necesita usar la cámara. También puedes reportar escribiendo o dictando.", TipoAviso.INFO, titulo = "Sin permiso de cámara")
        Spacer(Modifier.height(20.dp))
        BotonPrincipal("Reportar sin foto", alPulsar = alModoTexto, icono = Icons.Filled.Keyboard)
        Spacer(Modifier.height(10.dp))
        BotonSecundario("Volver", alPulsar = alVolver)
    }
}

private suspend fun proveedorCamara(ctx: Context): ProcessCameraProvider = suspendCancellableCoroutine { k ->
    val f = ProcessCameraProvider.getInstance(ctx)
    f.addListener({ k.resume(f.get()) }, ContextCompat.getMainExecutor(ctx))
}
