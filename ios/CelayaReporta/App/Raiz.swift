import SwiftUI

enum Ruta: Hashable {
    case camara
    case texto
    case pendiente(String)
    case reportes
    case reporte(String)
    case cerca
    case guias
    case guia(String)
    case ajustes
    case privacidad
}

/// Tema, accesibilidad, intro, bienvenida y navegación de toda la app.
struct Raiz: View {
    @Bindable var c: Contenedor
    @Environment(\.colorScheme) private var esquemaSistema
    @Environment(\.accessibilityReduceMotion) private var reduccionSistema
    @State private var etapa: Etapa = .intro
    @State private var ruta: [Ruta] = []
    @State private var mostrarGuia = false
    @State private var guia = GuiaEstado()
    @State private var reportar: ReportarModelo
    @State private var seguimiento: SeguimientoModelo

    enum Etapa { case intro, bienvenida, app }

    init(c: Contenedor) {
        self.c = c
        _reportar = State(initialValue: ReportarModelo(c: c))
        _seguimiento = State(initialValue: SeguimientoModelo(c: c))
    }

    private var ajustes: Ajustes { c.prefs.ajustes }

    private var oscuro: Bool {
        switch ajustes.tema {
        case "oscuro": true
        case "claro": false
        default: esquemaSistema == .dark
        }
    }

    var body: some View {
        let acc = Accesibilidad(
            modoFacil: ajustes.modoFacil, altoContraste: ajustes.altoContraste,
            reducirMovimiento: ajustes.reducirMovimiento || reduccionSistema,
            leerEnVoz: ajustes.leerEnVoz, oscuro: oscuro, decir: { [c] in c.decir($0) }
        )
        let tema = Tema.de(oscuro: oscuro, altoContraste: ajustes.altoContraste)
        ZStack {
            switch etapa {
            case .intro:
                IntroLogo(reducirMovimiento: acc.reducirMovimiento) {
                    // El reloj de la intro puede llegar tarde: solo avanza si la intro sigue en pantalla.
                    guard etapa == .intro, c.captura != "01-intro" else { return }
                    withAnimation(acc.reducirMovimiento ? nil : .easeOut(duration: 0.45)) {
                        etapa = ajustes.onboardingVisto ? .app : .bienvenida
                    }
                }
                .transition(.opacity)
            case .bienvenida:
                Bienvenida(prefs: c.prefs) {
                    c.prefs.cambiar { $0.onboardingVisto = true }
                    withAnimation(.easeOut(duration: 0.4)) { etapa = .app }
                }
                .transition(.opacity)
            case .app:
                navegacion
                    .transition(.opacity.combined(with: .scale(scale: 0.97)))
            }
        }
        .environment(\.acc, acc)
        .environment(\.tema, tema)
        .environment(guia)
        .environment(c)
        .tint(tema.primario)
        .foregroundStyle(tema.sobreFondo)
        .preferredColorScheme(ajustes.tema == "oscuro" ? .dark : ajustes.tema == "claro" ? .light : nil)
        .onAppear { prepararCaptura() }
        .onChange(of: c.destino) { _, _ in abrirDestino() }
        .onChange(of: etapa) { _, _ in abrirDestino() }
    }

    private var navegacion: some View {
        NavigationStack(path: $ruta) {
            InicioView(
                resumen: seguimiento.resumen,
                alReportar: { reportar.nuevo(); ruta.append(.camara) },
                alTexto: { reportar.nuevo(); ruta.append(.texto) },
                alMisReportes: { ruta.append(.reportes) },
                alCerca: { ruta.append(.cerca) },
                alGuias: { ruta.append(.guias) },
                alAjustes: { ruta.append(.ajustes) },
                alAyuda: { mostrarGuia = true }
            )
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: Ruta.self) { destino($0) }
        }
        .overlay {
            if mostrarGuia && ruta.isEmpty {
                CapaGuia(pasos: pasosGuiaInicio, estado: guia) {
                    withAnimation { mostrarGuia = false }
                    c.prefs.cambiar { $0.guiaInicioVista = true }
                }
                .transition(.opacity)
            }
        }
        .task {
            if !ajustes.guiaInicioVista && c.captura == nil {
                try? await Task.sleep(nanoseconds: 600_000_000)
                withAnimation { mostrarGuia = true }
            }
        }
    }

    @ViewBuilder
    private func destino(_ r: Ruta) -> some View {
        switch r {
        case .camara:
            FlujoReporte(vm: reportar, esTexto: false, ruta: $ruta) {
                CamaraView(vm: reportar, alVolver: { _ = ruta.popLast() }, alModoTexto: {
                    reportar.otraFoto()
                    ruta.removeAll { $0 == .camara }
                    ruta.append(.texto)
                })
            }
        case .texto, .pendiente:
            FlujoReporte(vm: reportar, esTexto: true, ruta: $ruta) {
                ModoTextoView(vm: reportar, alVolver: { _ = ruta.popLast() })
            }
        case .reportes:
            MisReportesView(vm: seguimiento,
                            alAbrir: { ruta.append(.reporte($0)) },
                            alRevisarPendiente: { id in reportar.cargarPendiente(id); ruta.append(.pendiente(id)) },
                            alReportar: { reportar.nuevo(); ruta.append(.camara) })
        case .reporte(let id):
            DetalleView(vm: seguimiento, id: id)
        case .cerca:
            CercaView(vm: seguimiento)
        case .guias:
            GuiasView(alAbrir: { ruta.append(.guia($0)) })
        case .guia(let id):
            GuiaDetalleView(id: id, alVerGuiaActiva: {
                ruta.removeAll()
                mostrarGuia = true
            })
        case .ajustes:
            AjustesView(c: c, alVerGuia: {
                ruta.removeAll()
                mostrarGuia = true
            }, alVerPrivacidad: { ruta.append(.privacidad) })
        case .privacidad:
            PrivacidadView()
        }
    }

    /// Abrir desde un aviso (después de la intro).
    private func abrirDestino() {
        guard etapa == .app, let d = c.destino else { return }
        c.destino = nil
        if d.hasPrefix("pendiente/") {
            let id = String(d.dropFirst("pendiente/".count))
            reportar.cargarPendiente(id)
            ruta = [.pendiente(id)]
        } else if d.hasPrefix("reporte/") {
            ruta = [.reporte(String(d.dropFirst("reporte/".count)))]
        }
    }

    /// Capturas automáticas: deja la app en la pantalla pedida, con datos de ejemplo.
    private func prepararCaptura() {
        guard let nombre = c.captura else { return }
        Capturas.preparar(nombre, c: c, reportar: reportar, seguimiento: seguimiento) { etapaNueva, rutaNueva, guiaActiva in
            etapa = etapaNueva
            ruta = rutaNueva
            mostrarGuia = guiaActiva
        }
    }
}

/// Decide qué pantalla del flujo de reporte se ve según la fase (igual que Android).
struct FlujoReporte<Inicial: View>: View {
    @Bindable var vm: ReportarModelo
    @Environment(Contenedor.self) private var c: Contenedor?
    let esTexto: Bool
    @Binding var ruta: [Ruta]
    @ViewBuilder var inicial: () -> Inicial

    var body: some View {
        Group {
            switch vm.fase {
            case .analizando:
                Analizando(foto: vm.borrador.usarFoto ? vm.borrador.foto : nil)
                    .toolbar(.hidden, for: .navigationBar)
            case .revisando, .enviando:
                RevisarView(vm: vm, alVolver: { vm.volverAtras(esTexto: esTexto) }, alOtraFoto: {
                    vm.otraFoto()
                    if esTexto { ruta = [.camara] }
                }, alVerGuia: { ruta.append(.guia($0)) })
            case .enviado(let r):
                Enviado(r: r, alSeguimiento: { ruta = [.reporte(r.id)] }, alInicio: { ruta.removeAll() })
                    .toolbar(.hidden, for: .navigationBar)
                    .task { if c?.captura == nil { await Avisos.pedirPermiso() } }
            case .guardadoSinSenal:
                GuardadoSinSenal(alMisReportes: { ruta = [.reportes] }, alInicio: { ruta.removeAll() })
                    .toolbar(.hidden, for: .navigationBar)
            case .error:
                if vm.borrador.propuesta != nil || vm.borrador.incidencia != nil {
                    RevisarView(vm: vm, alVolver: { _ = ruta.popLast() }, alOtraFoto: { vm.otraFoto() }, alVerGuia: { ruta.append(.guia($0)) })
                } else {
                    inicial()
                }
            default:
                inicial()
            }
        }
        .animation(.easeInOut(duration: 0.3), value: vm.fase.clave)
        .alert("Atención", isPresented: Binding(get: { vm.fase.mensajeError != nil }, set: { if !$0 { vm.cerrarError() } })) {
            Button("Entendido") { vm.cerrarError() }
        } message: {
            Text(vm.fase.mensajeError ?? "")
        }
    }
}
