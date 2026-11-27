import SwiftUI
import UIKit

/// Mezcla dos colores (para la paloma que cambia de color al pasar de un paso a otro).
func mezclar(_ a: Color, _ b: Color, _ t: Double) -> Color {
    var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
    var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
    UIColor(a).getRed(&r1, green: &g1, blue: &b1, alpha: &a1)
    UIColor(b).getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
    let t = CGFloat(min(max(t, 0), 1))
    return Color(red: r1 + (r2 - r1) * t, green: g1 + (g2 - g1) * t, blue: b1 + (b2 - b1) * t, opacity: a1 + (a2 - a1) * t)
}

private struct CentrosLinea: PreferenceKey {
    static var defaultValue: [Int: CGFloat] = [:]
    static func reduce(value: inout [Int: CGFloat], nextValue: () -> [Int: CGFloat]) { value.merge(nextValue()) { $1 } }
}

private struct PasoLinea {
    let titulo: String
    let estatus: Int
}

/// Seguimiento con la paloma oficial: baja por la línea hasta el paso en el que va tu reporte
/// (Recibido → En proceso → Resuelto), encendiendo cada paso al pasar, y ahí se queda.
/// Debajo de cada paso, lo que escribió la cuadrilla. Igual que en Android.
struct LineaTiempo: View {
    let estatus: Int?
    let eventos: [Evento]
    @State private var centros: [Int: CGFloat] = [:]
    @Environment(\.tema) private var tema

    var body: some View {
        let pasos = estatus == 4
            ? [PasoLinea(titulo: "Recibido", estatus: 1), PasoLinea(titulo: "No procede", estatus: 4)]
            : [PasoLinea(titulo: "Recibido", estatus: 1), PasoLinea(titulo: "En proceso", estatus: 2), PasoLinea(titulo: "Resuelto", estatus: 3)]
        let actual = estatus ?? 0
        let indiceActual = max(0, pasos.lastIndex { actual >= $0.estatus || (estatus == 4 && $0.estatus == 4) } ?? 0)
        let terminado = estatus == 3 || estatus == 4
        Progreso(0.45 + 0.65 * Double(indiceActual), retraso: 0.3) { e in
            Ciclo(2.2) { pulso in
                let prog = e * Double(indiceActual)
                ZStack(alignment: .topLeading) {
                    riel(pasos: pasos, prog: prog, indiceActual: indiceActual, terminado: terminado, pulso: pulso)
                    VStack(alignment: .leading, spacing: 0) {
                        ForEach(Array(pasos.enumerated()), id: \.offset) { i, paso in
                            fila(i, paso, prog: prog, hecho: i <= indiceActual, esActual: i == indiceActual && !terminado, ultimo: i == pasos.count - 1)
                                .background(GeometryReader { g in
                                    Color.clear.preference(key: CentrosLinea.self, value: [i: g.frame(in: .named("linea")).minY + 16])
                                })
                        }
                    }
                }
            }
        }
        .coordinateSpace(name: "linea")
        .onPreferenceChange(CentrosLinea.self) { centros = $0 }
    }

    private func riel(pasos: [PasoLinea], prog: Double, indiceActual: Int, terminado: Bool, pulso: Double) -> some View {
        let colores = pasos.map { colorPaso($0.estatus) }
        let pista = tema.contornoSuave
        let vacio = tema.contorno
        let superficie = tema.superficie
        return Canvas { ctx, size in
            guard centros.count >= pasos.count else { return }
            let x: CGFloat = 22
            let ys = pasos.indices.map { centros[$0] ?? 0 }
            func yEn(_ p: Double) -> CGFloat {
                let i0 = min(max(Int(p.rounded(.down)), 0), ys.count - 1)
                let i1 = min(i0 + 1, ys.count - 1)
                return ys[i0] + (ys[i1] - ys[i0]) * (p - Double(i0))
            }
            let yPaloma = yEn(prog)
            // Pista y avance
            var linea = Path()
            linea.move(to: CGPoint(x: x, y: ys.first!))
            linea.addLine(to: CGPoint(x: x, y: ys.last!))
            ctx.stroke(linea, with: .color(pista), style: StrokeStyle(lineWidth: 3, lineCap: .round))
            if yPaloma > ys.first! {
                var avance = Path()
                avance.move(to: CGPoint(x: x, y: ys.first!))
                avance.addLine(to: CGPoint(x: x, y: yPaloma))
                let cs = Array(colores.prefix(indiceActual + 1))
                ctx.stroke(avance, with: .linearGradient(Gradient(colors: cs.count < 2 ? cs + cs : cs), startPoint: CGPoint(x: x, y: ys.first!),
                                                        endPoint: CGPoint(x: x, y: max(ys[indiceActual], ys.first! + 1))),
                           style: StrokeStyle(lineWidth: 4, lineCap: .round))
            }
            // Puntos: se encienden al pasar la paloma y dibujan su palomita.
            for i in pasos.indices {
                let c = CGPoint(x: x, y: ys[i])
                let r: CGFloat = 10
                let circulo = Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2))
                let enc = min(max((prog - Double(i) + 0.35) / 0.35, 0), 1)
                ctx.fill(circulo, with: .color(superficie))
                if enc <= 0 {
                    ctx.stroke(circulo, with: .color(vacio), style: StrokeStyle(lineWidth: 2, dash: [4, 3]))
                } else {
                    let rr = r * (0.6 + 0.4 * enc)
                    ctx.fill(Path(ellipseIn: CGRect(x: c.x - rr, y: c.y - rr, width: rr * 2, height: rr * 2)), with: .color(colores[i].opacity(enc)))
                    let trazo = min(max((prog - Double(i) - 0.05) / 0.45, 0), 1)
                    if (i < indiceActual || (terminado && i == indiceActual)) && trazo > 0 {
                        var check = Path()
                        let k = r * 0.55
                        check.move(to: CGPoint(x: c.x - k * 0.75, y: c.y + k * 0.02))
                        check.addLine(to: CGPoint(x: c.x - k * 0.18, y: c.y + k * 0.6))
                        check.addLine(to: CGPoint(x: c.x + k * 0.85, y: c.y - k * 0.55))
                        ctx.stroke(check.trimmedPath(from: 0, to: trazo), with: .color(.white), style: StrokeStyle(lineWidth: k * 0.42, lineCap: .round, lineJoin: .round))
                    }
                }
            }
            // La paloma, sobre su círculo del color del paso en el que va.
            let i0 = min(max(Int(prog.rounded(.down)), 0), pasos.count - 1)
            let i1 = min(i0 + 1, pasos.count - 1)
            let color = mezclar(colores[i0], colores[i1], prog - Double(i0))
            let centro = CGPoint(x: x, y: yPaloma)
            let rp: CGFloat = 17
            if !terminado {
                let rr = rp * (1 + pulso * 0.9)
                ctx.fill(Path(ellipseIn: CGRect(x: centro.x - rr, y: centro.y - rr, width: rr * 2, height: rr * 2)), with: .color(color.opacity((1 - pulso) * 0.35)))
            }
            let disco = Path(ellipseIn: CGRect(x: centro.x - rp, y: centro.y - rp, width: rp * 2, height: rp * 2))
            ctx.fill(disco, with: .color(color))
            ctx.stroke(disco, with: .color(.white.opacity(0.18)), lineWidth: 2)
            dibujarPaloma(ctx, centro: CGPoint(x: centro.x, y: centro.y + 1), ancho: rp * 1.45, colorAve: .white, colorRama: .white)
        }
        .accessibilityHidden(true)
    }

    private func fila(_ i: Int, _ paso: PasoLinea, prog: Double, hecho: Bool, esActual: Bool, ultimo: Bool) -> some View {
        let evento = eventos.last { $0.estatus == paso.estatus }
        let brillo = hecho ? 0.45 + 0.55 * min(max((prog - Double(i) + 0.6) / 0.6, 0), 1) : 1
        let nota = min(max((prog - Double(i) + 0.3) / 0.3, 0), 1)
        return HStack(alignment: .top, spacing: 0) {
            Color.clear.frame(width: 52, height: 1)
            VStack(alignment: .leading, spacing: 2) {
                Text(paso.titulo + (esActual ? "  ·  aquí va" : "")).estilo(.titleMedium).foregroundStyle(hecho ? tema.sobreSuperficie : tema.sobreVariante)
                if let evento {
                    Text(fechaLegible(evento.fecha)).estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                } else if !hecho {
                    Text("Pendiente").estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                }
                if let obs = evento?.observaciones, !obs.isEmpty {
                    Text("“\(obs)”").estilo(.bodyMedium).italic().foregroundStyle(tema.sobreSuperficie)
                        .padding(.horizontal, 14).padding(.vertical, 10)
                        .background(UnevenRoundedRectangle(topLeadingRadius: 4, bottomLeadingRadius: 16, bottomTrailingRadius: 16, topTrailingRadius: 16, style: .continuous)
                            .fill(colorPaso(paso.estatus).opacity(0.14)))
                        .padding(.top, 6)
                        .opacity(nota)
                        .offset(y: (1 - nota) * 10)
                }
            }
            .opacity(brillo)
            .padding(.top, 4).padding(.bottom, 14)
            Spacer(minLength: 0)
        }
        .frame(minHeight: ultimo ? 52 : 74, alignment: .top)
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(paso.titulo). \(hecho ? (esActual ? "Aquí va tu reporte" : "Hecho") : "Pendiente"). \(evento?.observaciones ?? "")")
    }
}

/// Historial completo (incluye los eventos de la app: enviado, vecinos sumados…).
struct Historial: View {
    let eventos: [Evento]
    @Environment(\.tema) private var tema
    @State private var entradas = Entradas()

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(eventos.reversed().enumerated()), id: \.offset) { i, e in
                HStack(alignment: .top, spacing: 12) {
                    Circle().fill(e.estatus.map(colorPaso) ?? Paleta.guinda500).frame(width: 10, height: 10).padding(.top, 6)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(e.texto).estilo(.bodyMedium).foregroundStyle(tema.sobreSuperficie)
                        Text(fechaLegible(e.fecha)).estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                    }
                }
                .padding(.vertical, 7)
                .entrada(i, entradas: entradas, clave: (e.fecha ?? "") + e.texto, retraso: 0.4)
            }
        }
    }
}
