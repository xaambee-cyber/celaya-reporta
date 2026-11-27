import Observation
import SwiftUI

/// Guía ACTIVA dentro de la app: oscurece la pantalla y señala cada botón con una explicación.
@Observable
final class GuiaEstado {
    var objetivos: [String: CGRect] = [:]
}

struct PasoGuia {
    let id: String
    let titulo: String
    let texto: String
}

private struct ObjetivoGuia: ViewModifier {
    let id: String
    @Environment(GuiaEstado.self) private var guia: GuiaEstado?

    func body(content: Content) -> some View {
        content.background(
            GeometryReader { g in
                let marco = g.frame(in: .global)
                Color.clear
                    .onAppear { guia?.objetivos[id] = marco }
                    .onChange(of: marco) { _, nuevo in guia?.objetivos[id] = nuevo }
            }
        )
    }
}

extension View {
    /// Marca un elemento para que la guía lo pueda señalar.
    func objetivoGuia(_ id: String) -> some View { modifier(ObjetivoGuia(id: id)) }
}

struct CapaGuia: View {
    let pasos: [PasoGuia]
    let estado: GuiaEstado
    let alTerminar: () -> Void
    @State private var i = 0
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema

    var body: some View {
        GeometryReader { geo in
            let paso = pasos[min(i, pasos.count - 1)]
            let objetivo = estado.objetivos[paso.id]?.insetBy(dx: -10, dy: -10)
            let arriba = objetivo.map { $0.midY > geo.size.height * 0.55 } ?? false
            ZStack(alignment: .topLeading) {
                // Velo oscuro con un hueco donde está el botón.
                Canvas { ctx, size in
                    ctx.fill(Path(CGRect(origin: .zero, size: size)), with: .color(.black.opacity(0.74)))
                    if let objetivo {
                        var hueco = ctx
                        hueco.blendMode = .destinationOut
                        hueco.fill(Path(roundedRect: objetivo, cornerRadius: 14), with: .color(.black))
                        ctx.stroke(Path(roundedRect: objetivo, cornerRadius: 14), with: .color(Paleta.doradoSuave), lineWidth: 2.5)
                    }
                }
                .compositingGroup()
                .animation(acc.reducirMovimiento ? nil : .spring(response: 0.45, dampingFraction: 0.8), value: i)

                VStack(alignment: .leading, spacing: 6) {
                    Text("Paso \(i + 1) de \(pasos.count)").estilo(.labelMedium).foregroundStyle(tema.secundario)
                    Text(paso.titulo).estilo(.titleLarge).foregroundStyle(tema.sobreSuperficie)
                    Text(paso.texto).estilo(.bodyLarge).foregroundStyle(tema.sobreSuperficie).fixedSize(horizontal: false, vertical: true)
                    HStack {
                        Button("Saltar guía", action: alTerminar)
                        Spacer()
                        Button(i < pasos.count - 1 ? "Siguiente" : "¡Entendido!") { siguiente() }.fontWeight(.bold)
                    }
                    .padding(.top, 8)
                    .foregroundStyle(tema.primario)
                }
                .padding(20)
                .vidrio(RoundedRectangle(cornerRadius: 24, style: .continuous), tinte: tema.superficie.opacity(0.75))
                .padding(.horizontal, 20)
                .offset(y: posicionTarjeta(objetivo, arriba: arriba, alto: geo.size.height))
                .animation(acc.reducirMovimiento ? nil : .spring(response: 0.45, dampingFraction: 0.85), value: i)
                .accessibilityElement(children: .contain)
            }
            .contentShape(Rectangle())
            .onTapGesture { siguiente() }
        }
        .ignoresSafeArea()
        .onAppear { decirPaso() }
        .onChange(of: i) { _, _ in decirPaso() }
    }

    private func posicionTarjeta(_ objetivo: CGRect?, arriba: Bool, alto: CGFloat) -> CGFloat {
        guard let objetivo else { return alto * 0.35 }
        let y = arriba ? objetivo.minY - 20 - 230 : objetivo.maxY + 20
        return max(60, y)
    }

    private func siguiente() {
        if i < pasos.count - 1 { i += 1 } else { alTerminar() }
    }

    private func decirPaso() {
        let p = pasos[min(i, pasos.count - 1)]
        acc.decir("\(p.titulo). \(p.texto)")
    }
}
