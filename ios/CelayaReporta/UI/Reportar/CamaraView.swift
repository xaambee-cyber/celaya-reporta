import AVFoundation
import Observation
import SwiftUI
import UIKit

/// Cámara del teléfono (AVFoundation). Solo foto en vivo: no hay galería a propósito.
@Observable
final class Camara: NSObject, AVCapturePhotoCaptureDelegate {
    let sesion = AVCaptureSession()
    @ObservationIgnored private let salida = AVCapturePhotoOutput()
    @ObservationIgnored private let cola = DispatchQueue(label: "camara")
    @ObservationIgnored private var alTomar: ((UIImage?) -> Void)?
    @ObservationIgnored private var configurada = false
    var flashAuto = true
    var sinCamara = false

    static var permiso: AVAuthorizationStatus { AVCaptureDevice.authorizationStatus(for: .video) }

    static func pedirPermiso() async -> Bool {
        if permiso == .authorized { return true }
        return await AVCaptureDevice.requestAccess(for: .video)
    }

    func arrancar() {
        cola.async { [weak self] in
            guard let self else { return }
            if !self.configurada {
                self.configurada = true
                self.sesion.beginConfiguration()
                self.sesion.sessionPreset = .photo
                guard let disp = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: .back),
                      let entrada = try? AVCaptureDeviceInput(device: disp), self.sesion.canAddInput(entrada), self.sesion.canAddOutput(self.salida) else {
                    self.sesion.commitConfiguration()
                    DispatchQueue.main.async { self.sinCamara = true }
                    return
                }
                self.sesion.addInput(entrada)
                self.sesion.addOutput(self.salida)
                self.salida.maxPhotoQualityPrioritization = .speed
                self.sesion.commitConfiguration()
            }
            if !self.sesion.isRunning { self.sesion.startRunning() }
        }
    }

    func detener() {
        cola.async { [weak self] in if self?.sesion.isRunning == true { self?.sesion.stopRunning() } }
    }

    func tomar(_ listo: @escaping (UIImage?) -> Void) {
        guard !sinCamara else { listo(nil); return }
        alTomar = listo
        let ajustes = AVCapturePhotoSettings()
        if salida.supportedFlashModes.contains(.auto) { ajustes.flashMode = flashAuto ? .auto : .off }
        ajustes.photoQualityPrioritization = .speed
        salida.capturePhoto(with: ajustes, delegate: self)
    }

    func photoOutput(_ output: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: Error?) {
        let img = photo.fileDataRepresentation().flatMap { UIImage(data: $0) }
        DispatchQueue.main.async { [weak self] in
            self?.alTomar?(error == nil ? img : nil)
            self?.alTomar = nil
        }
    }
}

private struct VistaPrevia: UIViewRepresentable {
    let sesion: AVCaptureSession

    final class Vista: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var capa: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    }

    func makeUIView(context: Context) -> Vista {
        let v = Vista()
        v.capa.session = sesion
        v.capa.videoGravity = .resizeAspectFill
        v.backgroundColor = .black
        return v
    }

    func updateUIView(_ uiView: Vista, context: Context) {}
}

/// Cámara EN VIVO. A propósito no hay botón de galería: solo cuentan fotos tomadas en el
/// momento (evita fotos viejas o bajadas de internet).
struct CamaraView: View {
    @Bindable var vm: ReportarModelo
    let alVolver: () -> Void
    let alModoTexto: () -> Void
    @State private var permiso: Bool? = nil
    @Environment(Contenedor.self) private var c: Contenedor?

    var body: some View {
        Group {
            if vm.fase == .procesandoFoto {
                Procesando()
            } else if vm.fase == .fotoLista, vm.borrador.foto != nil {
                FotoTomada(vm: vm, alModoTexto: alModoTexto)
            } else if permiso == false {
                SinPermisoCamara(alVolver: alVolver, alModoTexto: alModoTexto)
            } else if permiso == true {
                Visor(vm: vm, alVolver: alVolver, alModoTexto: alModoTexto)
            } else {
                Color.black.ignoresSafeArea()
            }
        }
        .toolbar(vm.fase == .fotoLista ? .visible : .hidden, for: .navigationBar)
        .navigationTitle(vm.fase == .fotoLista ? "Tu foto" : "")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            if c?.captura != nil { permiso = true } else { permiso = await Camara.pedirPermiso() }
            vm.buscarUbicacion()
        }
    }
}

private struct Visor: View {
    @Bindable var vm: ReportarModelo
    let alVolver: () -> Void
    let alModoTexto: () -> Void
    @State private var camara = Camara()
    @State private var tomando = false
    @State private var error: String?
    @Environment(\.acc) private var acc

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            VistaPrevia(sesion: camara.sesion).ignoresSafeArea()
            // Marco guía
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .stroke(.white.opacity(0.55), lineWidth: 2)
                .aspectRatio(0.8, contentMode: .fit)
                .padding(.horizontal, 36)
                .allowsHitTesting(false)

            VStack {
                HStack {
                    BotonCamara(icono: "chevron.left", descripcion: "Volver", accion: alVolver)
                    Spacer()
                    ChipUbicacion(p: vm.borrador.punto, fallida: vm.ubicacionFallida)
                    Spacer()
                    BotonCamara(icono: camara.flashAuto ? "bolt.badge.automatic.fill" : "bolt.slash.fill",
                                descripcion: camara.flashAuto ? "Flash automático" : "Flash apagado") { camara.flashAuto.toggle() }
                }
                .grupoVidrio()
                .padding(.horizontal, 12)
                Spacer()
                Text(error ?? (camara.sinCamara ? "Este dispositivo no tiene cámara. Puedes reportar sin foto." : "Apunta al problema y toma la foto"))
                    .estilo(.titleMedium).foregroundStyle(.white).multilineTextAlignment(.center)
                    .padding(.horizontal, 16).padding(.vertical, 8)
                    .vidrio(Capsule(), tinte: .black.opacity(0.25), claro: true)
                    .padding(.bottom, 18)
                HStack {
                    Button(action: alModoTexto) {
                        VStack(spacing: 4) {
                            Image(systemName: "keyboard").font(.system(size: 22, weight: .semibold))
                            Text("Sin foto").estilo(.labelMedium)
                        }
                        .foregroundStyle(.white)
                        .frame(width: 84, height: 70)
                        .vidrio(RoundedRectangle(cornerRadius: 22, style: .continuous), claro: true)
                    }
                    .buttonStyle(EstiloPresionable(escala: 0.92))
                    Spacer()
                    // Disparador: anillo de vidrio con el botón blanco.
                    Button {
                        tomando = true
                        camara.tomar { img in
                            tomando = false
                            if let img { vm.procesarFoto(img) } else { error = "No se pudo tomar la foto. Intenta otra vez." }
                        }
                    } label: {
                        ZStack {
                            Circle().fill(tomando ? Paleta.dorado : .white).padding(7)
                            Image(systemName: "camera.fill").font(.system(size: 30, weight: .semibold)).foregroundStyle(Paleta.guinda700)
                        }
                        .frame(width: acc.modoFacil ? 96 : 84, height: acc.modoFacil ? 96 : 84)
                        .vidrio(Circle(), claro: true)
                    }
                    .buttonStyle(EstiloPresionable(escala: 0.9))
                    .disabled(tomando || camara.sinCamara)
                    .accessibilityLabel("Tomar foto")
                    Spacer()
                    Color.clear.frame(width: 84, height: 70)
                }
                .padding(.horizontal, 28)
                .padding(.bottom, 20)
            }
        }
        .onAppear { camara.arrancar() }
        .onDisappear { camara.detener() }
    }
}

private struct BotonCamara: View {
    let icono: String
    let descripcion: String
    let accion: () -> Void
    @Environment(\.acc) private var acc

    var body: some View {
        Button(action: accion) {
            Image(systemName: icono).font(.system(size: 18, weight: .semibold)).foregroundStyle(.white)
                .frame(width: acc.toque, height: acc.toque)
                .vidrio(Circle(), interactivo: true, claro: true)
        }
        .buttonStyle(EstiloPresionable(escala: 0.9))
        .accessibilityLabel(descripcion)
    }
}

private struct ChipUbicacion: View {
    let p: Punto?
    var fallida = false
    var body: some View {
        HStack(spacing: 6) {
            if p == nil && !fallida { ProgressView().tint(.white).scaleEffect(0.7) }
            else { Image(systemName: fallida && p == nil ? "location.slash.fill" : "location.fill").font(.system(size: 13)).foregroundStyle(Paleta.dorado) }
            Text(p == nil ? (fallida ? "Sin ubicación" : "Buscando ubicación…") : "Ubicación lista" + (p?.precisionM.map { " ±\(Int($0)) m" } ?? ""))
                .estilo(.labelMedium).foregroundStyle(.white)
        }
        .padding(.horizontal, 12).padding(.vertical, 8)
        .vidrio(Capsule(), tinte: .black.opacity(0.2), claro: true)
        .animation(.easeOut, value: p == nil)
    }
}

private struct Procesando: View {
    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            VStack(spacing: 6) {
                PalomaCargando(texto: nil, tam: 90)
                Text("Protegiendo la privacidad…").estilo(.titleMedium).foregroundStyle(.white).padding(.top, 12)
                Text("Difuminamos rostros y placas en tu teléfono").estilo(.bodyMedium).foregroundStyle(.white.opacity(0.7))
            }
        }
    }
}

/// Foto tomada: se ve si salió bien. Si no se distingue, se le dice y puede hacerlo a mano.
struct FotoTomada: View {
    @Bindable var vm: ReportarModelo
    let alModoTexto: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        if let f = vm.borrador.foto {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    ZStack(alignment: .bottomLeading) {
                        Color.clear.aspectRatio(4 / 3, contentMode: .fit)
                            .overlay(Image(uiImage: f.vista).resizable().scaledToFill())
                            .clipped()
                            .accessibilityLabel("Foto tomada")
                        if f.rostros + f.placas > 0 {
                            Label(etiquetaPrivacidad(f.rostros, f.placas), systemImage: "eye.slash.fill")
                                .estilo(.labelMedium).foregroundStyle(.white)
                                .padding(.horizontal, 12).padding(.vertical, 6)
                                .vidrio(Capsule(), tinte: .black.opacity(0.35), claro: true)
                                .padding(10)
                        }
                    }
                    .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                    .entrada(0)
                    if !f.calidad.ok {
                        Aviso(f.calidad.mensaje + " Puedes tomar otra o hacer el reporte a mano.", tipo: .alerta, titulo: "No se ve bien").entrada(1)
                        BotonPrincipal("Tomar otra foto", icono: "arrow.counterclockwise") { vm.otraFoto() }.entrada(2)
                        BotonSecundario("Hacerlo a mano", icono: "pencil") { vm.aMano() }.entrada(3)
                    } else {
                        CampoTexto("Agrega un detalle (opcional)", texto: Binding(get: { vm.borrador.texto }, set: { vm.ponerTexto($0) }),
                                   pista: "Ej. lleva así desde el lunes", lineas: 2...5, conDictado: true).entrada(1)
                        BotonPrincipal("Analizar y continuar", icono: "sparkles", habilitado: vm.borrador.punto != nil, destacado: true) { vm.analizar() }.entrada(2)
                        if vm.borrador.punto == nil {
                            if vm.ubicacionFallida {
                                Aviso("No encontramos tu ubicación. Revisa el permiso de ubicación o toca «¿Ya no estás en el lugar?» para marcarla en el mapa.", tipo: .alerta) {
                                    Button("Volver a buscar mi ubicación") { vm.buscarUbicacion() }.estilo(.labelLarge)
                                }
                            } else {
                                Text("Esperando tu ubicación… Si tarda, puedes continuar sin foto y marcarla en el mapa.").estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                            }
                        }
                        BotonSecundario("Tomar otra", icono: "arrow.counterclockwise") { vm.otraFoto() }.entrada(3)
                    }
                    Button("¿Ya no estás en el lugar?", action: alModoTexto).estilo(.bodyMedium).foregroundStyle(tema.primario).padding(.vertical, 8)
                }
                .padding(20)
            }
            .background(FondoSuave())
        }
    }
}

private struct SinPermisoCamara: View {
    let alVolver: () -> Void
    let alModoTexto: () -> Void

    var body: some View {
        VStack(spacing: 10) {
            Aviso("Para reportar con foto, la app necesita usar la cámara. Puedes activarla en Ajustes del iPhone, o reportar escribiendo o dictando.", tipo: .info, titulo: "Sin permiso de cámara")
                .padding(.bottom, 10)
            BotonPrincipal("Reportar sin foto", icono: "keyboard", accion: alModoTexto)
            BotonSecundario("Abrir Ajustes del iPhone", icono: "gearshape") {
                if let u = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(u) }
            }
            BotonSecundario("Volver", accion: alVolver)
        }
        .padding(24)
        .frame(maxHeight: .infinity)
        .background(FondoSuave())
    }
}
