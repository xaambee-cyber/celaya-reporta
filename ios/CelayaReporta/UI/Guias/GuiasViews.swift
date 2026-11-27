import SwiftUI
import UIKit

func iconoGuia(_ id: String) -> String {
    switch id {
    case "911": "flame.fill"
    case "cfe": "bolt.fill"
    case "jumapa": "drop.fill"
    default: "book.fill"
    }
}

/// Color propio de cada servicio (para que cada guía se reconozca de un vistazo).
func colorGuia(_ id: String) -> [Color] {
    switch id {
    case "911": [Color(hex: 0xD23B30), Paleta.rojo, Color(hex: 0x7A1913)]
    case "cfe": [Color(hex: 0x138A5A), Color(hex: 0x0B6B45), Color(hex: 0x07432C)]
    case "jumapa": [Color(hex: 0x1C8BC9), Color(hex: 0x0E6BA3), Color(hex: 0x0A4670)]
    default: [Paleta.guinda500, Paleta.guinda700, Paleta.guinda900]
    }
}

/// Abre el marcador con el número: el vecino decide si llama.
func llamar(_ numero: String) {
    if let u = URL(string: "tel://\(numero)") { UIApplication.shared.open(u) }
}

/// Fondo vivo de cada servicio: olas para JUMAPA, una chispa que corre por el cable para CFE,
/// ondas de alerta para el 911 y palomas para la guía de la app.
struct FondoGuia: View {
    let id: String

    var body: some View {
        if id == "app" {
            ZStack {
                FondoGuinda()
                CapaPalomas(color: Paleta.dorado.opacity(0.22), densidad: 1.3)
            }
        } else {
            ZStack {
                LinearGradient(colors: colorGuia(id), startPoint: .topLeading, endPoint: .bottomTrailing)
                Canvas { ctx, size in luz(ctx, centro: CGPoint(x: size.width * 0.9, y: 0), radio: max(size.width, size.height) * 0.7, color: .white.opacity(0.16)) }
                CapaGrano(color: .white, opacidad: 0.06)
                Ciclo(id == "911" ? 1.8 : 4.2, quieta: 0.3) { t in
                    Canvas { ctx, size in
                        switch id {
                        case "jumapa": olas(ctx, size, t)
                        case "cfe": corriente(ctx, size, t)
                        default: alerta(ctx, size, t)
                        }
                    }
                }
            }
        }
    }

    private func olas(_ ctx: GraphicsContext, _ size: CGSize, _ t: Double) {
        for k in 0..<3 {
            let base = size.height * (0.62 + CGFloat(k) * 0.13)
            let amp = 7 - CGFloat(k) * 1.5
            let largo = size.width / (1.2 + CGFloat(k) * 0.4)
            let fase = (t + Double(k) * 0.33) * 2 * .pi * (k % 2 == 0 ? 1 : -1)
            var p = Path()
            p.move(to: CGPoint(x: 0, y: size.height))
            var x: CGFloat = 0
            while x <= size.width + 8 {
                p.addLine(to: CGPoint(x: x, y: base + sin(x / largo * 2 * .pi + fase) * amp))
                x += 8
            }
            p.addLine(to: CGPoint(x: size.width, y: size.height))
            p.closeSubpath()
            ctx.fill(p, with: .color(.white.opacity(0.10 + Double(k) * 0.04)))
        }
    }

    private func corriente(_ ctx: GraphicsContext, _ size: CGSize, _ t: Double) {
        // Dos cables entre postes (abajo, sin tapar el texto) y una chispa que corre por el de arriba.
        let y1 = size.height * 0.80
        let y2 = size.height * 0.91
        let caida: CGFloat = 16
        func cable(_ y: CGFloat) -> Path {
            var p = Path()
            p.move(to: CGPoint(x: 0, y: y))
            p.addQuadCurve(to: CGPoint(x: size.width, y: y), control: CGPoint(x: size.width / 2, y: y + caida))
            return p
        }
        ctx.stroke(cable(y1), with: .color(.white.opacity(0.28)), lineWidth: 1.5)
        ctx.stroke(cable(y2), with: .color(.white.opacity(0.18)), lineWidth: 1.5)
        let u = CGFloat(t)
        let x = size.width * u
        let y = (1 - u) * (1 - u) * y1 + 2 * (1 - u) * u * (y1 + caida) + u * u * y1
        let chispa = Color(hex: 0xFFF3B0)
        ctx.fill(Path(ellipseIn: CGRect(x: x - 10, y: y - 10, width: 20, height: 20)), with: .color(chispa.opacity(0.25)))
        ctx.fill(Path(ellipseIn: CGRect(x: x - 3.5, y: y - 3.5, width: 7, height: 7)), with: .color(chispa))
        // Rayo grande y tenue a la derecha.
        let ox = size.width * 0.78
        let oy = size.height * 0.12
        let k = size.height / 140
        var r = Path()
        r.addLines([CGPoint(x: ox + 18 * k, y: oy), CGPoint(x: ox - 2 * k, y: oy + 46 * k), CGPoint(x: ox + 14 * k, y: oy + 46 * k),
                    CGPoint(x: ox - 6 * k, y: oy + 96 * k), CGPoint(x: ox + 34 * k, y: oy + 34 * k), CGPoint(x: ox + 16 * k, y: oy + 34 * k), CGPoint(x: ox + 30 * k, y: oy)])
        r.closeSubpath()
        ctx.fill(r, with: .color(.white.opacity(0.12 + 0.06 * sin(t * 2 * .pi * 3))))
    }

    private func alerta(_ ctx: GraphicsContext, _ size: CGSize, _ t: Double) {
        let c = CGPoint(x: size.width * 0.86, y: size.height * 0.3)
        for k in 0..<3 {
            let f = (t + Double(k) / 3).truncatingRemainder(dividingBy: 1)
            let r = size.height * (0.15 + f * 0.9)
            ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)), with: .color(.white.opacity((1 - f) * 0.22)), lineWidth: 2)
        }
    }
}

struct GuiasView: View {
    let alAbrir: (String) -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        FondoCelaya(.suave) {
            ScrollView {
                VStack(spacing: 14) {
                    Text("Lo que no atiende el sistema del municipio, y cómo hacerlo.").estilo(.bodyLarge).foregroundStyle(tema.sobreVariante)
                        .frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 4).entrada(0)
                    ForEach(Array(Guias.todas.enumerated()), id: \.element.id) { i, g in
                        MosaicoGuia(g: g) { alAbrir(g.id) }.entrada(i + 1)
                    }
                }
                .padding(.horizontal, 16).padding(.vertical, 6)
            }
        }
        .navigationTitle("Guías y números útiles")
        .navigationBarTitleDisplayMode(.large)
    }
}

private struct MosaicoGuia: View {
    let g: Guia
    let accion: () -> Void
    @Environment(\.acc) private var acc

    var body: some View {
        Button(action: accion) {
            HStack(spacing: 14) {
                Image(systemName: iconoGuia(g.id)).font(.system(size: 24, weight: .semibold)).foregroundStyle(.white)
                    .frame(width: 52, height: 52).vidrio(Circle(), tinte: .white.opacity(0.12), claro: true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(g.titulo).estilo(.titleLarge).foregroundStyle(.white)
                    Text(g.principal?.texto ?? "Guía paso a paso").estilo(.bodyMedium).foregroundStyle(.white.opacity(0.88))
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").foregroundStyle(.white)
            }
            .padding(18)
            .frame(maxWidth: .infinity, minHeight: acc.modoFacil ? 150 : 128)
            .background(FondoGuia(id: g.id))
            .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
            .sombraCalida()
        }
        .buttonStyle(EstiloPresionable(escala: 0.97))
    }
}

struct GuiaDetalleView: View {
    let id: String
    var alVerGuiaActiva: () -> Void = {}
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema
    @Environment(\.openURL) private var abrirURL

    var body: some View {
        if let g = Guias.porId(id) {
            let acento = colorGuia(g.id)[1]
            FondoCelaya(.suave, tinte: acento) {
                ScrollView {
                    VStack(spacing: 14) {
                        // Cabecera con el fondo vivo del servicio.
                        VStack(alignment: .leading, spacing: 0) {
                            Image(systemName: iconoGuia(g.id)).font(.system(size: 28, weight: .semibold)).foregroundStyle(.white)
                                .frame(width: 58, height: 58).vidrio(Circle(), tinte: .white.opacity(0.12), claro: true).entrada(0)
                            Text(g.titulo).estilo(.headlineMedium).foregroundStyle(.white).padding(.top, 12).accessibilityAddTraits(.isHeader).entrada(1)
                            Text(g.resumen).estilo(.bodyLarge).foregroundStyle(.white.opacity(0.9)).padding(.top, 6).entrada(2)
                            if let p = g.principal {
                                BotonPrincipal(p.texto, icono: "phone.fill", colorFondo: .white, colorTexto: colorGuia(g.id)[2], destacado: true) { llamar(p.numero) }
                                    .padding(.top, 16).entrada(3)
                            }
                        }
                        .padding(.horizontal, 20).padding(.top, 110).padding(.bottom, 22)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(FondoGuia(id: g.id))
                        .clipShape(UnevenRoundedRectangle(bottomLeadingRadius: 36, bottomTrailingRadius: 36, style: .continuous))

                        if g.id == "app" { BotonPrincipal("Ver la guía en la pantalla de inicio", accion: alVerGuiaActiva).padding(.horizontal, 16) }
                        ForEach(Array(g.secciones.enumerated()), id: \.offset) { i, s in
                            Tarjeta {
                                HStack(spacing: 10) {
                                    RoundedRectangle(cornerRadius: 2).fill(acento).frame(width: 4, height: 20)
                                    Text(s.titulo).estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie).accessibilityAddTraits(.isHeader)
                                }
                                ForEach(s.puntos, id: \.self) { punto in
                                    HStack(alignment: .top, spacing: 12) {
                                        Circle().fill(acento).frame(width: 7, height: 7).padding(.top, 9)
                                        Text(punto).estilo(.bodyLarge).foregroundStyle(tema.sobreSuperficie)
                                    }
                                    .padding(.top, 8)
                                }
                                ForEach(s.telefonos, id: \.self) { t in
                                    BotonSecundario("\(t.texto): \(formatoTel(t.numero))", icono: "phone.fill") { llamar(t.numero) }.padding(.top, 10)
                                    if let nota = t.nota { Text(nota).estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.top, 4) }
                                }
                                ForEach(s.enlaces, id: \.self) { e in
                                    BotonSecundario(e.texto, icono: "arrow.up.right.square") { if let u = URL(string: e.url) { abrirURL(u) } }.padding(.top, 10)
                                }
                            }
                            .padding(.horizontal, 16)
                            .entrada(i + 4)
                        }
                        if !g.fuente.isEmpty {
                            Text("Fuente: \(g.fuente)").estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                                .frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 20).padding(.bottom, 20)
                        }
                    }
                }
                .ignoresSafeArea(edges: .top)
            }
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    if acc.leerEnVoz {
                        Button { acc.decir(g.resumen + ". " + g.secciones.map { $0.titulo + ". " + $0.puntos.joined(separator: ". ") }.joined(separator: ". ")) } label: {
                            Image(systemName: "speaker.wave.2.fill")
                        }
                        .accessibilityLabel("Leer en voz alta")
                    }
                }
            }
            .toolbarBackground(.hidden, for: .navigationBar)
            .tint(.white)
        }
    }
}

/// Tarjeta corta para la pantalla de revisión cuando el problema no es del municipio.
struct GuiaRapida: View {
    let id: String
    let alVerGuia: () -> Void

    var body: some View {
        if let g = Guias.porId(id) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 12) {
                    Image(systemName: iconoGuia(g.id)).font(.system(size: 22, weight: .semibold)).foregroundStyle(.white)
                        .frame(width: 44, height: 44).vidrio(Circle(), tinte: .white.opacity(0.12), claro: true)
                    Text(g.titulo).estilo(.titleLarge).foregroundStyle(.white)
                }
                Text(g.resumen).estilo(.bodyMedium).foregroundStyle(.white.opacity(0.9)).padding(.top, 10).padding(.bottom, 14)
                if let p = g.principal {
                    BotonPrincipal(p.texto, icono: "phone.fill", colorFondo: .white, colorTexto: colorGuia(g.id)[2], destacado: true) { llamar(p.numero) }
                        .padding(.bottom, 10)
                }
                Button(action: alVerGuia) {
                    Label("Ver la guía completa", systemImage: "book.fill").estilo(.labelLarge).foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .vidrio(RoundedRectangle(cornerRadius: 18, style: .continuous), tinte: .white.opacity(0.1), interactivo: true, claro: true)
                }
                .buttonStyle(EstiloPresionable())
            }
            .padding(18)
            .background(FondoGuia(id: g.id))
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .sombraCalida()
        }
    }
}
