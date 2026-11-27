import SwiftUI
import UIKit

private let pasosAnalisis = ["Viendo qué problema es", "Buscando la calle y la colonia", "Eligiendo el área del municipio"]

/// Mientras la IA piensa: la foto enmarcada con esquinas que respiran, una línea dorada que la
/// escanea, puntos que "detectan" y una lista de pasos que se va palomeando.
struct Analizando: View {
    let foto: FotoProcesada?
    @State private var paso = 0
    @Environment(\.acc) private var acc

    var body: some View {
        ZStack {
            FondoGuinda(arcos: false).ignoresSafeArea()
            // Ondas de "radar" detrás de la foto.
            Ciclo(2.6) { p in
                Canvas { ctx, size in
                    let c = CGPoint(x: size.width / 2, y: size.height * 0.36)
                    for k in 0..<3 {
                        let f = (p + Double(k) / 3).truncatingRemainder(dividingBy: 1)
                        let r = size.width * (0.35 + f * 0.55)
                        ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)), with: .color(Paleta.dorado.opacity((1 - f) * 0.22)), lineWidth: 1.5)
                    }
                }
            }
            .ignoresSafeArea()
            .accessibilityHidden(true)

            VStack(spacing: 0) {
                Spacer()
                ZStack {
                    Group {
                        if let foto {
                            Color.clear.overlay(Image(uiImage: foto.vista).resizable().scaledToFill()).clipped()
                        } else {
                            Ciclo(3) { t in
                                Canvas { ctx, size in
                                    dibujarPaloma(ctx, centro: CGPoint(x: size.width / 2, y: size.height / 2 + sin(t * 2 * .pi) * 8), ancho: size.width * 0.62,
                                                  colorAve: Paleta.dorado, colorRama: Paleta.verdeMenta)
                                }
                            }
                        }
                    }
                    .background(.white.opacity(0.08))
                    .overlay { Escaneo() }
                    .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
                    .padding(10)
                    Esquinas()
                }
                .aspectRatio(1, contentMode: .fit)
                .padding(.horizontal, 32)
                .accessibilityHidden(true)

                Text(foto != nil ? "Analizando tu foto" : "Analizando tu reporte").estilo(.headlineMedium).foregroundStyle(.white).padding(.top, 28)
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(Array(pasosAnalisis.enumerated()), id: \.offset) { i, texto in
                        PasoAnalisis(texto: texto, hecho: i < paso, activo: i == paso)
                    }
                }
                .padding(.top, 16)
                .accessibilityElement(children: .combine)
                Spacer()
            }
            .padding(.horizontal, 20)
        }
        .task {
            if acc.reducirMovimiento { paso = 1; return }
            while paso < pasosAnalisis.count - 1 {
                try? await Task.sleep(nanoseconds: 1_300_000_000)
                withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) { paso += 1 }
            }
        }
    }
}

/// Línea dorada que barre la foto, con estela, y puntos que se encienden donde "detecta".
private struct Escaneo: View {
    var body: some View {
        Ciclo(3.4, quieta: 0.5) { t in
            Canvas { ctx, size in
                // Ida y vuelta con la curva enfatizada.
                let ida = t < 0.5 ? t * 2 : (1 - t) * 2
                let y = size.height * curvaEnfatizada(ida)
                ctx.fill(Path(CGRect(x: 0, y: y - 140, width: size.width, height: 140)),
                         with: .linearGradient(Gradient(colors: [.clear, Paleta.dorado.opacity(0.38)]), startPoint: CGPoint(x: 0, y: y - 140), endPoint: CGPoint(x: 0, y: y)))
                ctx.fill(Path(CGRect(x: 0, y: y - 1.5, width: size.width, height: 3)), with: .color(Paleta.dorado))
                ctx.fill(Path(CGRect(x: 0, y: y - 0.5, width: size.width, height: 1)), with: .color(.white.opacity(0.8)))
                for i in 0..<7 {
                    // Posiciones fijas (semilla) para que no salten.
                    let px = 0.12 + Double((i * 37 + 11) % 76) / 100
                    let py = 0.12 + Double((i * 53 + 29) % 76) / 100
                    let fase = ((t - Double(i) / 7).truncatingRemainder(dividingBy: 1) + 1).truncatingRemainder(dividingBy: 1)
                    let a = fase < 0.25 ? fase / 0.25 : min(max((0.6 - fase) / 0.35, 0), 1)
                    guard a > 0 else { continue }
                    let c = CGPoint(x: size.width * px, y: size.height * py)
                    ctx.fill(Path(ellipseIn: CGRect(x: c.x - 4, y: c.y - 4, width: 8, height: 8)), with: .color(Paleta.dorado.opacity(a)))
                    let r = 4 + 10 * a
                    ctx.stroke(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)), with: .color(Paleta.dorado.opacity(a * 0.5)), lineWidth: 1)
                }
            }
        }
    }
}

/// Esquinas del visor que respiran.
private struct Esquinas: View {
    var body: some View {
        Ciclo(2.2, quieta: 0) { t in
            Canvas { ctx, size in
                let m = (t < 0.5 ? t * 2 : (1 - t) * 2) * 5
                let l: CGFloat = 30
                let esquinas: [(CGPoint, CGPoint)] = [
                    (CGPoint(x: m, y: m), CGPoint(x: 1, y: 1)), (CGPoint(x: size.width - m, y: m), CGPoint(x: -1, y: 1)),
                    (CGPoint(x: m, y: size.height - m), CGPoint(x: 1, y: -1)), (CGPoint(x: size.width - m, y: size.height - m), CGPoint(x: -1, y: -1)),
                ]
                for (o, d) in esquinas {
                    var p = Path()
                    p.move(to: CGPoint(x: o.x, y: o.y + d.y * l))
                    p.addLine(to: o)
                    p.addLine(to: CGPoint(x: o.x + d.x * l, y: o.y))
                    ctx.stroke(p, with: .color(.white), style: StrokeStyle(lineWidth: 3.5, lineCap: .round, lineJoin: .round))
                }
            }
        }
    }
}

private struct PasoAnalisis: View {
    let texto: String
    let hecho: Bool
    let activo: Bool

    var body: some View {
        HStack(spacing: 12) {
            ZStack {
                if hecho {
                    Circle().fill(Paleta.dorado)
                    Image(systemName: "checkmark").font(.system(size: 12, weight: .heavy)).foregroundStyle(Paleta.guinda900)
                        .transition(.scale.combined(with: .opacity))
                } else if activo {
                    Circle().stroke(.white.opacity(0.2), lineWidth: 2)
                    Ciclo(1.0) { t in
                        Circle().trim(from: 0, to: 0.28).stroke(Paleta.dorado, style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                            .rotationEffect(.degrees(t * 360))
                    }
                } else {
                    Circle().stroke(.white.opacity(0.35), lineWidth: 1.5)
                }
            }
            .frame(width: 24, height: 24)
            Text(texto).estilo(.titleMedium).foregroundStyle(hecho ? Paleta.doradoSuave : .white)
        }
        .opacity(hecho || activo ? 1 : 0.5)
    }
}

/// Una pieza de confeti: sale disparada del sello y cae con gravedad, girando.
private struct Confeti {
    let x0: Double, vx: Double, vy: Double, giro: Double, tipo: Int, color: Color, tam: Double
}

private let confetis: [Confeti] = {
    var semilla: UInt64 = 13
    func azar() -> Double {
        semilla = semilla &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
        return Double(semilla >> 11) / Double(1 << 53)
    }
    let colores = [Color.white, Paleta.dorado, Paleta.doradoSuave, Paleta.verdeMenta, Paleta.guinda100]
    return (0..<34).map { _ in
        let angulo = (-90 + (azar() - 0.5) * 150) * .pi / 180
        let v = 0.55 + azar() * 0.75
        return Confeti(x0: (azar() - 0.5) * 0.1, vx: cos(angulo) * v, vy: sin(angulo) * v * 1.25, giro: (azar() - 0.5) * 900,
                       tipo: Int(azar() * 4), color: colores[Int(azar() * Double(colores.count)) % colores.count], tam: 0.7 + azar() * 0.7)
    }
}()

/// Reporte recibido: la paloma oficial cruza el cielo guinda y se posa junto al sello, sale
/// confeti hecho con piezas del logo y el folio aparece con dígitos que ruedan.
struct Enviado: View {
    let r: Reporte
    let alSeguimiento: () -> Void
    let alInicio: () -> Void
    @State private var folioVisible = "00000"
    @State private var sello = false
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema

    private var conFolio: Bool { r.folio != nil }

    var body: some View {
        ZStack {
            FondoSuave()
            ScrollView {
                VStack(spacing: 0) {
                    cielo
                    VStack(spacing: 0) {
                        Text(conFolio ? "¡Listo! Tu reporte llegó" : "Tu reporte está guardado")
                            .estilo(.headlineMedium).foregroundStyle(tema.sobreFondo).multilineTextAlignment(.center)
                            .padding(.top, 26).entrada(0, retraso: 0.5)
                        Text(textoEstado).estilo(.bodyLarge).foregroundStyle(tema.sobreVariante).multilineTextAlignment(.center)
                            .padding(.top, 8).padding(.bottom, 14).entrada(1, retraso: 0.5)
                        if !r.soyDueno {
                            Aviso("Te sumaste a un reporte que ya existía. Te avisaremos igual que a quien lo envió.", tipo: .exito).entrada(2, retraso: 0.5)
                        } else if r.vecinosSumados > 0 {
                            Aviso("\(r.vecinosSumados) \(r.vecinosSumados == 1 ? "vecino más reportó" : "vecinos más reportaron") lo mismo: la cuadrilla atiende uno solo.", tipo: .info)
                                .entrada(2, retraso: 0.5)
                        }
                        Text(domicilio(r.ubicacion)).estilo(.bodyMedium).foregroundStyle(tema.sobreVariante).multilineTextAlignment(.center)
                            .padding(.vertical, 12).entrada(3, retraso: 0.5)
                        BotonPrincipal("Ver seguimiento", icono: "list.bullet.rectangle.fill", destacado: true, accion: alSeguimiento).entrada(4, retraso: 0.5)
                        ShareLink(item: textoCompartir) {
                            Label("Compartir", systemImage: "square.and.arrow.up").estilo(.labelLarge).foregroundStyle(tema.primario)
                                .frame(maxWidth: .infinity, minHeight: acc.toque + 4)
                                .vidrio(RoundedRectangle(cornerRadius: 18, style: .continuous), interactivo: true)
                        }
                        .padding(.top, 10).entrada(5, retraso: 0.5)
                        BotonSecundario("Volver al inicio", icono: "house.fill", accion: alInicio).padding(.top, 10).entrada(6, retraso: 0.5)
                    }
                    .padding(.horizontal, 24).padding(.bottom, 24)
                }
            }
            .ignoresSafeArea(edges: .top)
            if conFolio && !acc.reducirMovimiento { confeti }
        }
        .task {
            guard let f = r.folio else { return }
            folioVisible = String(repeating: "0", count: f.count)
            if acc.reducirMovimiento {
                sello = true
                folioVisible = f
            } else {
                try? await Task.sleep(nanoseconds: 350_000_000)
                withAnimation(.spring(response: 0.55, dampingFraction: 0.55)) { sello = true }
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                try? await Task.sleep(nanoseconds: 250_000_000)
                withAnimation(.spring(response: 0.9, dampingFraction: 0.85)) { folioVisible = f }
            }
            acc.decir("Listo. Tu folio es \(f.map(String.init).joined(separator: " ")).")
        }
    }

    private var textoEstado: String {
        if conFolio { return "\(r.incidencia?.area ?? "El área correspondiente") lo recibió. \(textoPlazo(r.plazoDias)). Te avisaremos cuando cambie." }
        if r.estado == "verificando" { return "Se perdió la conexión justo al enviarlo. Estamos confirmando con el municipio si llegó; no lo reenviamos para no duplicarlo." }
        if r.estado == "esperando_clave" { return "Este tipo de reporte aún no está habilitado en el sistema del municipio. Lo enviaremos en cuanto lo habiliten." }
        return "Lo estamos enviando. En cuanto el municipio dé folio, te avisamos."
    }

    private var textoCompartir: String {
        "Reporté «\(r.incidencia?.nombre ?? "un problema")» al municipio de Celaya\(r.folio.map { " (folio \($0))" } ?? ""). Ubicación: \(r.ubicacion.mapsUrl)"
    }

    /// Cielo guinda con la paloma y el sello.
    private var cielo: some View {
        ZStack {
            Progreso(2.2) { v in
                Canvas { ctx, size in
                    // Vuelo en curva (Bézier): entra por abajo a la izquierda, sube y se posa junto al sello.
                    let a0 = CGPoint(x: -size.width * 0.12, y: size.height * 0.95)
                    let c0 = CGPoint(x: size.width * 0.42, y: -size.height * 0.45)
                    let fin = CGPoint(x: size.width * 0.88, y: size.height * 0.74)
                    func punto(_ t: Double) -> CGPoint {
                        let u = 1 - t
                        return CGPoint(x: u * u * a0.x + 2 * u * t * c0.x + t * t * fin.x, y: u * u * a0.y + 2 * u * t * c0.y + t * t * fin.y)
                    }
                    let apagado = min(max((1 - v) / 0.25, 0), 1)
                    for k in 1...14 {
                        let t = v - Double(k) * 0.028
                        if t > 0 {
                            let p = punto(t)
                            let r = 3.2 - Double(k) * 0.18
                            ctx.fill(Path(ellipseIn: CGRect(x: p.x - r, y: p.y - r, width: r * 2, height: r * 2)),
                                     with: .color(Paleta.dorado.opacity((1 - Double(k) / 14) * 0.8 * apagado)))
                        }
                    }
                    let p = punto(v)
                    luz(ctx, centro: p, radio: 56, color: Paleta.dorado.opacity(0.3))
                    dibujarPaloma(ctx, centro: p, ancho: 64, grados: -10 + (1 - v) * -20)
                }
            }
            .accessibilityHidden(true)

            VStack(spacing: 16) {
                Text(conFolio ? "RECIBIDO POR EL MUNICIPIO" : r.estatusTexto.uppercased())
                    .estilo(.labelMedium).tracking(2).foregroundStyle(Paleta.doradoSuave)
                VStack(spacing: 2) {
                    Text(conFolio ? "FOLIO" : "ESTADO").font(Font(Tipografia.montserrat(13, peso: 800))).tracking(4)
                        .foregroundStyle(conFolio ? Paleta.guinda500 : Paleta.doradoTexto)
                    if conFolio {
                        Text(folioVisible).font(Font(Tipografia.montserrat(40, peso: 800))).foregroundStyle(Paleta.guinda700)
                            .contentTransition(.numericText()).monospacedDigit()
                    } else {
                        Text(r.estatusTexto).font(Font(Tipografia.montserrat(24, peso: 800))).foregroundStyle(Paleta.doradoTexto)
                    }
                }
                .padding(.horizontal, 30).padding(.vertical, 18)
                .background(RoundedRectangle(cornerRadius: 24, style: .continuous).fill(.white))
                .padding(5)
                .background(RoundedRectangle(cornerRadius: 28, style: .continuous).fill(.white.opacity(0.35)))
                .scaleEffect(sello ? 1 : 0.4)
                .rotationEffect(.degrees(sello ? -6 : -28))
                .opacity(sello ? 1 : 0)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(conFolio ? "Folio \(r.folio ?? "")" : r.estatusTexto)
            }
            .padding(.top, 60).padding(.bottom, 40)
        }
        .frame(maxWidth: .infinity)
        .background(FondoGuinda())
        .clipShape(UnevenRoundedRectangle(bottomLeadingRadius: 44, bottomTrailingRadius: 44, style: .continuous))
    }

    /// Confeti por encima de todo (no recibe toques).
    private var confeti: some View {
        Progreso(2.6, retraso: 1.1, curva: { $0 }) { t in
            Canvas { ctx, size in
                guard t > 0 && t < 1 else { return }
                let origen = CGPoint(x: size.width / 2, y: size.height * 0.13)
                let escala = size.height * 0.9
                for c in confetis {
                    let x = origen.x + (c.x0 + c.vx * t) * escala * 0.7
                    let y = origen.y + (c.vy * t + 0.5 * 1.9 * t * t) * escala * 0.55
                    let a = 1 - min(max((t - 0.7) / 0.3, 0), 1)
                    let tam = 11 * c.tam
                    var g = ctx
                    g.translateBy(x: x, y: y)
                    g.rotate(by: .degrees(c.giro * t))
                    g.opacity = a
                    switch c.tipo {
                    case 0: dibujarForma(g, FormasCelaya.rama, centro: .zero, ancho: tam, color: Paleta.verdeMenta)
                    case 1: dibujarForma(g, FormasCelaya.piezasC[Int(c.tam * 10) % FormasCelaya.piezasC.count], centro: .zero, ancho: tam * 1.2, color: c.color)
                    case 2: g.fill(Path(ellipseIn: CGRect(x: -tam * 0.32, y: -tam * 0.32, width: tam * 0.64, height: tam * 0.64)), with: .color(c.color))
                    default: g.fill(Path(CGRect(x: -tam / 2, y: -tam / 6, width: tam, height: tam / 3)), with: .color(c.color))
                    }
                }
            }
        }
        .ignoresSafeArea()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

struct GuardadoSinSenal: View {
    let alMisReportes: () -> Void
    let alInicio: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        VStack(spacing: 0) {
            Spacer()
            ZStack {
                Ciclo(9, quieta: 0) { t in
                    Circle().stroke(tema.secundario.opacity(0.6), style: StrokeStyle(lineWidth: 2, dash: [6, 7]))
                        .overlay(alignment: .top) { Circle().fill(tema.secundario).frame(width: 10, height: 10).offset(y: -4) }
                        .rotationEffect(.degrees(t * 360))
                }
                Image(systemName: "icloud.slash.fill").font(.system(size: 46, weight: .semibold)).foregroundStyle(tema.secundario)
                    .frame(width: 106, height: 106)
                    .vidrio(RoundedRectangle(cornerRadius: 36, style: .continuous), tinte: tema.contenedorSecundario)
            }
            .frame(width: 150, height: 150)
            .entrada(0)
            Text("Sin señal, pero no se perdió").estilo(.headlineMedium).foregroundStyle(tema.sobreFondo).multilineTextAlignment(.center).padding(.top, 24).entrada(1)
            Text("Tu reporte quedó guardado en el teléfono. Cuando vuelva el internet lo analizamos y te avisamos para que lo revises y lo envíes.")
                .estilo(.bodyLarge).foregroundStyle(tema.sobreVariante).multilineTextAlignment(.center).padding(.vertical, 12).entrada(2)
            BotonPrincipal("Ver mis reportes", icono: "list.bullet.rectangle.fill", accion: alMisReportes).entrada(3)
            BotonSecundario("Volver al inicio", icono: "house.fill", accion: alInicio).padding(.top, 10).entrada(4)
            Spacer()
        }
        .padding(24)
        .background(FondoSuave())
    }
}
