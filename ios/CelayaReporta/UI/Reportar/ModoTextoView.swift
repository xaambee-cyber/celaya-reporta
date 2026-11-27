import SwiftUI

/// Reportar SIN FOTO: escribiendo o dictando. Sirve cuando el vecino ya pasó por ahí (y marca
/// el lugar en el mapa) o cuando no puede usar la cámara.
struct ModoTextoView: View {
    @Bindable var vm: ReportarModelo
    let alVolver: () -> Void
    @State private var q = ""
    @State private var resultados: [ResultadoBusqueda] = []
    @State private var busqueda: Task<Void, Never>?
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc
    @Environment(Contenedor.self) private var c: Contenedor?

    var body: some View {
        let b = vm.borrador
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Rotulo("¿Qué pasa?").entrada(0)
                CampoTexto(nil, texto: Binding(get: { vm.borrador.texto }, set: { vm.ponerTexto($0) }),
                           pista: "Ej. La lámpara de la esquina no prende desde el lunes", lineas: 4...8, conDictado: true)
                    .entrada(0)
                Text("Toca el micrófono para dictarlo con tu voz.").estilo(.bodySmall).foregroundStyle(tema.sobreVariante)

                Rotulo("¿Dónde?").padding(.top, 6).entrada(1)
                HStack(spacing: 10) {
                    OpcionLugar(texto: "Estoy en el lugar", icono: "location.fill", elegido: b.enElLugar) { vm.ponerEnElLugar(true) }
                    OpcionLugar(texto: "Ya no estoy ahí", icono: "map.fill", elegido: !b.enElLugar) { vm.ponerEnElLugar(false) }
                }
                .grupoVidrio()
                .entrada(1)
                if !b.enElLugar {
                    CampoTexto(nil, texto: Binding(get: { q }, set: { buscar($0) }), pista: "Busca la calle o colonia", icono: "magnifyingglass")
                    ForEach(resultados.prefix(5), id: \.self) { r in
                        FilaAccion(r.nombre, subtitulo: r.tipo == "calle" ? "Calle" : "Colonia", icono: "mappin.and.ellipse") {
                            vm.ponerPunto(r.lat, r.lng)
                            q = r.nombre
                            resultados = []
                        }
                    }
                }
                let sinGps = b.enElLugar && b.punto == nil && vm.ubicacionFallida
                let p = b.punto ?? ((b.enElLugar && !sinGps) ? nil : centroCelaya)
                if let p {
                    MapaPin(lat: p.lat, lng: p.lng, interactivo: true) { la, ln in vm.moverPin(la, ln) }
                        .frame(height: 260)
                        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
                        .entrada(2)
                    if sinGps {
                        Aviso("No encontramos tu ubicación (revisa que la app tenga permiso de ubicación). Mueve el mapa hasta el lugar del problema.", tipo: .alerta) {
                            Button("Volver a buscar mi ubicación") { vm.buscarUbicacion() }.estilo(.labelLarge)
                        }
                    } else {
                        Text(b.enElLugar ? "Usamos tu ubicación. Si no es exacta, mueve el mapa." : "Mueve el mapa hasta que el pin quede donde está el problema.")
                            .estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                    }
                } else {
                    HStack(spacing: 10) {
                        ProgressView()
                        Text("Buscando tu ubicación…").estilo(.bodyMedium)
                    }
                }
            }
            .padding(20)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(FondoSuave())
        .safeAreaInset(edge: .bottom) {
            BotonPrincipal("Analizar y continuar", icono: "sparkles",
                           habilitado: b.texto.trimmingCharacters(in: .whitespaces).count >= 4 && (b.punto != nil || !b.enElLugar || vm.ubicacionFallida), destacado: true) {
                if b.punto == nil && (!b.enElLugar || vm.ubicacionFallida) { vm.ponerPunto(centroCelaya.lat, centroCelaya.lng) }
                vm.analizar()
            }
            .padding(.horizontal, 20).padding(.vertical, 12)
            .background(.bar)
        }
        .navigationTitle("Reportar sin foto")
        .navigationBarTitleDisplayMode(.inline)
        .task { if b.enElLugar { vm.buscarUbicacion() } }
    }

    private func buscar(_ nuevo: String) {
        q = nuevo
        busqueda?.cancel()
        busqueda = Task {
            try? await Task.sleep(nanoseconds: 350_000_000)
            guard !Task.isCancelled, let c else { return }
            resultados = nuevo.count >= 3 ? ((try? await c.repo.buscar(nuevo)) ?? []) : []
        }
    }
}

private struct OpcionLugar: View {
    let texto: String
    let icono: String
    let elegido: Bool
    let accion: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Button(action: accion) {
            VStack(alignment: .leading, spacing: 8) {
                Image(systemName: icono).font(.system(size: 22, weight: .semibold)).foregroundStyle(elegido ? tema.sobrePrimario : tema.primario)
                Text(texto).estilo(.titleSmall).foregroundStyle(elegido ? tema.sobrePrimario : tema.sobreSuperficie)
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .vidrio(RoundedRectangle(cornerRadius: 18, style: .continuous), tinte: elegido ? tema.primario : nil, interactivo: true)
            .animation(.easeOut(duration: 0.2), value: elegido)
        }
        .buttonStyle(EstiloPresionable())
        .accessibilityAddTraits(elegido ? [.isSelected, .isButton] : .isButton)
    }
}
