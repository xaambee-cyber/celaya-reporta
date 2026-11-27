import SwiftUI

/// Vidrio al estilo de iOS: en iOS 26 usa Liquid Glass (`glassEffect`); en versiones
/// anteriores, un material translúcido con un filo de luz. Con "alto contraste" se vuelve
/// una superficie sólida con borde marcado (el vidrio baja la legibilidad).
struct ModificadorVidrio<Forma: Shape>: ViewModifier {
    let forma: Forma
    var tinte: Color?
    var interactivo = false
    var claro = false
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema

    func body(content: Content) -> some View {
        if acc.altoContraste {
            content
                .background(forma.fill(tinte ?? tema.superficie))
                .overlay(forma.stroke(tema.contorno, lineWidth: 2))
        } else {
            conVidrio(content)
        }
    }

    @ViewBuilder
    private func conVidrio(_ content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content.glassEffect(vidrio, in: forma)
        } else {
            content
                .background(
                    forma.fill(claro ? AnyShapeStyle(.ultraThinMaterial) : AnyShapeStyle(.regularMaterial))
                        .overlay(forma.fill((tinte ?? .clear).opacity(tinte == nil ? 0 : 0.55)))
                )
                .overlay(
                    forma.stroke(
                        LinearGradient(colors: [.white.opacity(acc.oscuro ? 0.22 : 0.7), .white.opacity(0.05)], startPoint: .topLeading, endPoint: .bottomTrailing),
                        lineWidth: 0.8
                    )
                )
        }
    }

    @available(iOS 26.0, *)
    private var vidrio: Glass {
        var g: Glass = claro ? .clear : .regular
        if let tinte { g = g.tint(tinte) }
        if interactivo { g = g.interactive() }
        return g
    }
}

extension View {
    /// Fondo de vidrio con la forma dada (tarjetas, píldoras, barras).
    func vidrio<S: Shape>(_ forma: S, tinte: Color? = nil, interactivo: Bool = false, claro: Bool = false) -> some View {
        modifier(ModificadorVidrio(forma: forma, tinte: tinte, interactivo: interactivo, claro: claro))
    }

    /// Agrupa piezas de vidrio para que se fundan y "morfen" entre sí (iOS 26).
    @ViewBuilder
    func grupoVidrio(espacio: CGFloat = 12) -> some View {
        if #available(iOS 26.0, *) {
            GlassEffectContainer(spacing: espacio) { self }
        } else {
            self
        }
    }
}
