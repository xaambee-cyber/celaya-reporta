import SwiftUI

private struct Pagina: Identifiable {
    let id: Int
    let icono: String
    let titulo: String
    let texto: String
}

private let paginas = [
    Pagina(id: 0, icono: "camera.fill", titulo: "Reporta con una foto",
           texto: "¿Ves una lámpara apagada, un bache o basura en la calle? Toma una foto ahí mismo. No necesitas saber a qué oficina le toca."),
    Pagina(id: 1, icono: "sparkles", titulo: "La app llena el reporte",
           texto: "Una inteligencia artificial reconoce el problema y lo manda al área correcta del municipio. Tu ubicación pone la calle y la colonia. Tú solo revisas y envías."),
    Pagina(id: 2, icono: "bell.badge.fill", titulo: "Sigue tu reporte",
           texto: "Recibes un folio y te avisamos cuando tu reporte va en proceso y cuando se resuelve, con lo que escribió la cuadrilla."),
]

/// Bienvenida de 4 páginas con paralaje (la ilustración se desliza más que el texto).
/// La última deja activar la accesibilidad de inmediato.
struct Bienvenida: View {
    let prefs: Preferencias
    let alTerminar: () -> Void
    @State private var pagina: Int? = 0
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema

    private var total: Int { paginas.count + 1 }
    private var actual: Int { pagina ?? 0 }

    var body: some View {
        FondoCelaya(.palomas) {
            VStack(spacing: 0) {
                HStack {
                    LogoOficial().frame(width: 118).padding(6).background(RoundedRectangle(cornerRadius: 12).fill(.white))
                    Spacer()
                    Button("Saltar", action: alTerminar).estilo(.labelLarge).foregroundStyle(tema.primario)
                        .padding(.horizontal, 14).padding(.vertical, 8).vidrio(Capsule(), interactivo: true)
                }
                .padding(.horizontal, 20).padding(.top, 4)

                ScrollView(.horizontal) {
                    LazyHStack(spacing: 0) {
                        ForEach(0..<total, id: \.self) { i in
                            Group {
                                if i < paginas.count { PaginaInfo(p: paginas[i]) } else { PaginaAccesibilidad(prefs: prefs) }
                            }
                            .containerRelativeFrame(.horizontal)
                            .id(i)
                        }
                    }
                    .scrollTargetLayout()
                }
                .scrollTargetBehavior(.paging)
                .scrollPosition(id: $pagina)
                .scrollIndicators(.hidden)

                HStack(spacing: 8) {
                    ForEach(0..<total, id: \.self) { i in
                        Capsule().fill(i == actual ? tema.primario : tema.contorno)
                            .frame(width: i == actual ? 26 : 8, height: 8)
                    }
                }
                .animation(.spring(response: 0.35, dampingFraction: 0.75), value: actual)
                .padding(.vertical, 12)
                .accessibilityHidden(true)

                BotonPrincipal(actual < total - 1 ? "Siguiente" : "Empezar", destacado: actual == total - 1) {
                    if actual < total - 1 { withAnimation(.enfatizada(0.5)) { pagina = actual + 1 } } else { alTerminar() }
                }
                .padding(.horizontal, 20).padding(.vertical, 12)
            }
        }
        .onChange(of: actual) { _, n in
            if n < paginas.count { acc.decir("\(paginas[n].titulo). \(paginas[n].texto)") }
            else { acc.decir("Hecha para todos. Puedes activar el modo fácil, leer en voz alta o alto contraste.") }
        }
    }
}

private struct PaginaInfo: View {
    let p: Pagina
    @Environment(\.tema) private var tema

    var body: some View {
        VStack(spacing: 0) {
            Spacer()
            Ilustracion(icono: p.icono, indice: p.id)
                .scrollTransition(axis: .horizontal) { content, fase in
                    content.offset(x: fase.value * 140).scaleEffect(1 - abs(fase.value) * 0.25)
                }
            Text(p.titulo).estilo(.headlineLarge).foregroundStyle(tema.sobreFondo).multilineTextAlignment(.center).padding(.top, 32)
                .accessibilityAddTraits(.isHeader)
            Text(p.texto).estilo(.bodyLarge).foregroundStyle(tema.sobreVariante).multilineTextAlignment(.center).padding(.top, 12)
            Spacer()
        }
        .padding(28)
    }
}

/// Círculo guinda con el ícono y, alrededor, piezas del logo oficial en órbita
/// (palomas, la C y hojas de la rama, según la página).
private struct Ilustracion: View {
    let icono: String
    let indice: Int
    @Environment(\.tema) private var tema

    var body: some View {
        ZStack {
            Ciclo(14, quieta: 0.1) { t in
                Canvas { ctx, size in
                    let c = CGPoint(x: size.width / 2, y: size.height / 2)
                    luz(ctx, centro: c, radio: size.width * 0.55, color: Paleta.dorado.opacity(0.25))
                    let r = size.width * 0.44
                    ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)), with: .color(tema.contorno.opacity(0.7)),
                               style: StrokeStyle(lineWidth: 1.5, dash: [5, 6], dashPhase: t * 200))
                    for k in 0..<3 {
                        let signo: Double = indice % 2 == 0 ? 1 : -1
                        let a = (t + Double(k) / 3) * 2 * .pi * signo
                        let pos = CGPoint(x: c.x + cos(a) * r, y: c.y + sin(a) * r)
                        switch (indice + k) % 3 {
                        case 0: dibujarPaloma(ctx, centro: pos, ancho: 46, grados: -8)
                        case 1: dibujarForma(ctx, FormasCelaya.piezasC[k % FormasCelaya.piezasC.count], centro: pos, ancho: 30, color: Paleta.guinda500, grados: a * 20)
                        default: dibujarForma(ctx, FormasCelaya.rama, centro: pos, ancho: 22, color: Paleta.olivo, grados: a * 25)
                        }
                    }
                }
            }
            Image(systemName: icono)
                .font(.system(size: 60, weight: .semibold))
                .foregroundStyle(.white)
                .frame(width: 150, height: 150)
                .background(FondoGuinda())
                .clipShape(Circle())
                .sombraCalida(8)
        }
        .frame(width: 250, height: 250)
        .accessibilityHidden(true)
    }
}

private struct PaginaAccesibilidad: View {
    let prefs: Preferencias
    @Environment(\.tema) private var tema

    var body: some View {
        VStack(spacing: 0) {
            Spacer()
            Image(systemName: "figure.wave")
                .font(.system(size: 40, weight: .semibold))
                .foregroundStyle(tema.primario)
                .frame(width: 84, height: 84)
                .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(tema.contenedorPrimario))
            Text("Hecha para todos").estilo(.headlineLarge).foregroundStyle(tema.sobreFondo).padding(.top, 20)
            Text("Actívalo ahora o después en Ajustes.").estilo(.bodyLarge).foregroundStyle(tema.sobreVariante).padding(.top, 6).padding(.bottom, 18)
            VStack(spacing: 0) {
                Interruptor(icono: "textformat.size", titulo: "Modo fácil", sub: "Letra y botones más grandes",
                            valor: Binding(get: { prefs.ajustes.modoFacil }, set: { v in prefs.cambiar { $0.modoFacil = v } }))
                Interruptor(icono: "speaker.wave.2.fill", titulo: "Leer en voz alta", sub: "La app te lee lo importante",
                            valor: Binding(get: { prefs.ajustes.leerEnVoz }, set: { v in prefs.cambiar { $0.leerEnVoz = v } }))
                Interruptor(icono: "circle.lefthalf.filled", titulo: "Alto contraste", sub: "Colores más fuertes para ver mejor",
                            valor: Binding(get: { prefs.ajustes.altoContraste }, set: { v in prefs.cambiar { $0.altoContraste = v } }))
            }
            .padding(.horizontal, 16).padding(.vertical, 6)
            .vidrio(RoundedRectangle(cornerRadius: 24, style: .continuous))
            Spacer()
        }
        .padding(24)
    }
}
