import SwiftUI
import UIKit

/// Las piezas del logo oficial como formas sueltas (misma geometría, solo se recolocan),
/// para usarlas en fondos, confeti y la paloma que acompaña el seguimiento.
enum FormasCelaya {
    struct Forma {
        let trazo: Path
        let ancho: CGFloat
        let alto: CGFloat
    }

    private static func normalizar(_ d: String) -> Forma {
        let p = Path(svg: d)
        let b = p.boundingRect
        return Forma(trazo: p.applying(CGAffineTransform(translationX: -b.minX, y: -b.minY)), ancho: b.width, alto: b.height)
    }

    private static func trazo(_ rol: RolPieza) -> String { LogoCelaya.piezas.first { $0.rol == rol }!.trazo }

    static let ave = normalizar(trazo(.ave))
    static let rama = normalizar(trazo(.rama))
    static let piezasC: [Forma] = LogoCelaya.piezas.filter { $0.rol == .simbolo }.map { normalizar($0.trazo) }

    /// Ave y rama juntas, en su posición del logo: la paloma que lleva la rama.
    struct Paloma {
        let ave: Path
        let rama: Path
        let caja: CGRect
    }

    static let paloma: Paloma = {
        let a = Path(svg: trazo(.ave))
        let r = Path(svg: trazo(.rama))
        let caja = a.boundingRect.union(r.boundingRect)
        let mover = CGAffineTransform(translationX: -caja.minX, y: -caja.minY)
        return Paloma(ave: a.applying(mover), rama: r.applying(mover), caja: CGRect(origin: .zero, size: caja.size))
    }()
}

/// Dibuja `f` con `ancho` puntos, centrada en `centro` y girada `grados`.
func dibujarForma(_ contexto: GraphicsContext, _ f: FormasCelaya.Forma, centro: CGPoint, ancho: CGFloat, color: Color, grados: Double = 0, alpha: Double = 1) {
    var c = contexto
    let k = ancho / f.ancho
    let alto = f.alto * k
    c.translateBy(x: centro.x, y: centro.y)
    c.rotate(by: .degrees(grados))
    c.translateBy(x: -ancho / 2, y: -alto / 2)
    c.scaleBy(x: k, y: k)
    c.opacity = alpha
    c.fill(f.trazo, with: .color(color))
}

/// La paloma oficial (ave dorada + rama verde) con `ancho` puntos, centrada en `centro`.
func dibujarPaloma(
    _ contexto: GraphicsContext,
    centro: CGPoint,
    ancho: CGFloat,
    grados: Double = 0,
    colorAve: Color = Paleta.dorado,
    colorRama: Color = Paleta.olivo,
    alpha: Double = 1,
    espejo: Bool = false
) {
    let p = FormasCelaya.paloma
    var c = contexto
    let k = ancho / p.caja.width
    let alto = p.caja.height * k
    c.translateBy(x: centro.x, y: centro.y)
    c.rotate(by: .degrees(grados))
    if espejo { c.scaleBy(x: -1, y: 1) }
    c.translateBy(x: -ancho / 2, y: -alto / 2)
    c.scaleBy(x: k, y: k)
    c.opacity = alpha
    c.fill(p.ave, with: .color(colorAve))
    c.fill(p.rama, with: .color(colorRama))
}

/// Una "luz" difusa: degradado radial que se desvanece.
func luz(_ contexto: GraphicsContext, centro: CGPoint, radio: CGFloat, color: Color) {
    let caja = CGRect(x: centro.x - radio, y: centro.y - radio, width: radio * 2, height: radio * 2)
    contexto.fill(
        Path(ellipseIn: caja),
        with: .radialGradient(Gradient(colors: [color, color.opacity(0)]), center: centro, startRadius: 0, endRadius: radio)
    )
}

// MARK: - Grano

/// Ruido fino (motas con transparencia al azar): le quita lo "plano" a los fondos.
enum Grano {
    static let imagen: UIImage = {
        let n = 112
        var pixeles = [UInt8](repeating: 0, count: n * n * 4)
        var semilla: UInt64 = 26_11_2026
        for i in 0..<(n * n) {
            semilla = semilla &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
            let a = UInt8(truncatingIfNeeded: semilla >> 56)
            // Blanco con transparencia al azar (premultiplicado).
            pixeles[i * 4] = a; pixeles[i * 4 + 1] = a; pixeles[i * 4 + 2] = a; pixeles[i * 4 + 3] = a
        }
        let proveedor = CGDataProvider(data: Data(pixeles) as CFData)!
        let cg = CGImage(
            width: n, height: n, bitsPerComponent: 8, bitsPerPixel: 32, bytesPerRow: n * 4,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue),
            provider: proveedor, decode: nil, shouldInterpolate: false, intent: .defaultIntent
        )!
        return UIImage(cgImage: cg, scale: 3, orientation: .up)
    }()
}

struct CapaGrano: View {
    var color: Color
    var opacidad: Double

    var body: some View {
        Image(uiImage: Grano.imagen)
            .resizable(resizingMode: .tile)
            .renderingMode(.template)
            .foregroundStyle(color)
            .opacity(opacidad)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

// MARK: - Fondos de pantalla

enum Fondo {
    /// Crema con luz dorada y una trama de palomas que viaja muy despacio (inicio, bienvenida).
    case palomas
    /// Las calles reales del centro de Celaya, que se revelan desde el Jardín (reportes, cerca).
    case ciudad
    /// Solo luz y grano (pantallas de trabajo: revisar, escribir, guías).
    case suave
}

/// Base común: color de fondo + dos luces + grano. Con alto contraste queda liso.
struct FondoSuave: View {
    var tinte: Color?
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema

    var body: some View {
        ZStack {
            tema.fondo
            if !acc.altoContraste {
                Canvas { ctx, size in
                    let r = max(size.width, size.height)
                    luz(ctx, centro: CGPoint(x: size.width * 0.05, y: -size.height * 0.02), radio: r * 0.75, color: Paleta.dorado.opacity(acc.oscuro ? 0.10 : 0.22))
                    luz(ctx, centro: CGPoint(x: size.width * 1.05, y: size.height * 0.98), radio: r * 0.7, color: Paleta.guinda500.opacity(acc.oscuro ? 0.20 : 0.09))
                    if let tinte {
                        luz(ctx, centro: CGPoint(x: size.width * 0.85, y: size.height * 0.05), radio: r * 0.55, color: tinte.opacity(acc.oscuro ? 0.16 : 0.18))
                    }
                }
                CapaGrano(color: acc.oscuro ? .white : .black, opacidad: acc.oscuro ? 0.05 : 0.045)
            }
        }
        .ignoresSafeArea()
        .accessibilityHidden(true)
    }
}

extension View {
    func fondoSuave(tinte: Color? = nil) -> some View {
        background(FondoSuave(tinte: tinte))
    }
}

/// Pantalla completa con el fondo de la app debajo del contenido.
struct FondoCelaya<Contenido: View>: View {
    var fondo: Fondo
    var tinte: Color?
    @ViewBuilder var contenido: () -> Contenido
    @Environment(\.acc) private var acc

    init(_ fondo: Fondo, tinte: Color? = nil, @ViewBuilder contenido: @escaping () -> Contenido) {
        self.fondo = fondo
        self.tinte = tinte
        self.contenido = contenido
    }

    var body: some View {
        ZStack {
            FondoSuave(tinte: tinte)
            if !acc.altoContraste {
                switch fondo {
                case .palomas: CapaPalomas().ignoresSafeArea()
                case .ciudad: CapaCiudad().ignoresSafeArea()
                case .suave: EmptyView()
                }
            }
            contenido()
        }
    }
}

/// Trama de palomas y ramas en diagonal. Se dibuja UNA vez y solo se desplaza la capa,
/// así que la deriva no cuesta redibujar cada cuadro.
struct CapaPalomas: View {
    var color: Color?
    var densidad: CGFloat = 1
    @Environment(\.acc) private var acc
    @State private var deriva: CGFloat = 0

    var body: some View {
        let celdaW = 136 / densidad
        let celdaH = 116 / densidad
        let tono = color ?? (acc.oscuro ? Paleta.dorado.opacity(0.07) : Paleta.doradoTexto.opacity(0.085))
        let tonoRama = acc.oscuro ? Paleta.olivoClaro.opacity(0.05) : Paleta.olivo.opacity(0.06)
        GeometryReader { geo in
            Canvas { ctx, size in
                let filas = Int(size.height / celdaH) + 4
                let cols = Int(size.width / celdaW) + 3
                for f in -1...filas {
                    for c in -1...cols {
                        let x = CGFloat(c) * celdaW + (f % 2 == 0 ? 0 : celdaW / 2)
                        let y = CGFloat(f) * celdaH
                        if (f * 7 + c * 3) % 5 == 0 {
                            dibujarForma(ctx, FormasCelaya.rama, centro: CGPoint(x: x, y: y), ancho: 16, color: tonoRama, grados: 24)
                        } else {
                            dibujarPaloma(ctx, centro: CGPoint(x: x, y: y), ancho: 34, grados: -10, colorAve: tono, colorRama: tono)
                        }
                    }
                }
            }
            .frame(width: geo.size.width + celdaW * 2, height: geo.size.height + celdaH * 4)
            .offset(x: -deriva * celdaW, y: -deriva * celdaH * 2)
        }
        .clipped()
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear {
            guard !acc.reducirMovimiento else { return }
            withAnimation(.linear(duration: 70).repeatForever(autoreverses: false)) { deriva = 1 }
        }
    }
}

/// Calles del centro de Celaya (OpenStreetMap), 1000 × 1750 unidades, Jardín al centro.
enum MapaCentro {
    static let ancho: CGFloat = 1000
    static let alto: CGFloat = 1750
    static let trazo: Path = {
        guard let url = Bundle.main.url(forResource: "centro_celaya", withExtension: "txt"),
              let texto = try? String(contentsOf: url, encoding: .ascii) else { return Path() }
        return Path(svg: texto)
    }()
}

struct CapaCiudad: View {
    var revelar = true
    var color: Color?
    var centroY: CGFloat = 0.42
    @Environment(\.acc) private var acc

    var body: some View {
        let linea = color ?? (acc.oscuro ? Color.white.opacity(0.075) : Paleta.guinda700.opacity(0.085))
        let anillo = Paleta.dorado.opacity(acc.oscuro ? 0.22 : 0.45)
        Progreso(revelar ? 1.6 : 0.001) { revela in
        Canvas { ctx, size in
            let k = max(size.width / MapaCentro.ancho, size.height / MapaCentro.alto) * 1.05
            let jardin = CGPoint(x: size.width / 2, y: size.height * centroY)
            let radio = hypot(size.width, size.height) * revela
            var c = ctx
            c.clip(to: Path(ellipseIn: CGRect(x: jardin.x - radio, y: jardin.y - radio, width: radio * 2, height: radio * 2)))
            c.translateBy(x: jardin.x - MapaCentro.ancho / 2 * k, y: jardin.y - MapaCentro.alto / 2 * k)
            c.scaleBy(x: k, y: k)
            c.stroke(MapaCentro.trazo, with: .color(linea), style: StrokeStyle(lineWidth: 1.1 / k, lineCap: .round, lineJoin: .round))
            // El Jardín Principal: tres anillos dorados.
            for i in 1...3 {
                let r = CGFloat(5 + i * 9) * revela
                ctx.stroke(Path(ellipseIn: CGRect(x: jardin.x - r, y: jardin.y - r, width: r * 2, height: r * 2)), with: .color(anillo.opacity(0.55 / Double(i))), lineWidth: 1)
            }
            ctx.fill(Path(ellipseIn: CGRect(x: jardin.x - 3, y: jardin.y - 3, width: 6, height: 6)), with: .color(anillo))
        }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

// MARK: - Guinda (tarjetas héroe)

/// Degradado guinda con luz dorada, arcos concéntricos y grano. Para tarjetas héroe.
struct FondoGuinda: View {
    var arcos = true

    var body: some View {
        ZStack {
            LinearGradient(colors: [Paleta.guinda500, Paleta.guinda700, Paleta.guinda900], startPoint: .topLeading, endPoint: .bottomTrailing)
            Canvas { ctx, size in
                let r = max(size.width, size.height)
                luz(ctx, centro: CGPoint(x: size.width * 0.12, y: size.height * 0.05), radio: r * 0.6, color: Paleta.dorado.opacity(0.26))
                if arcos {
                    let c = CGPoint(x: size.width * 1.02, y: size.height * 1.05)
                    for i in 1...7 {
                        let ri = r * 0.13 * CGFloat(i)
                        ctx.stroke(Path(ellipseIn: CGRect(x: c.x - ri, y: c.y - ri, width: ri * 2, height: ri * 2)),
                                   with: .color(Paleta.dorado.opacity(0.16 - Double(i) * 0.016)), lineWidth: 1)
                    }
                }
            }
            CapaGrano(color: .white, opacidad: 0.06)
        }
        .accessibilityHidden(true)
    }
}

extension View {
    func fondoGuinda(arcos: Bool = true) -> some View { background(FondoGuinda(arcos: arcos)) }
}

// MARK: - Tiempo para animaciones continuas

/// Da la fase (0…1) de un ciclo que se repite sin fin. Con "reducir movimiento" se queda quieta.
struct Ciclo<Contenido: View>: View {
    var periodo: Double
    var quieta: Double = 0.35
    @ViewBuilder var contenido: (Double) -> Contenido
    @Environment(\.acc) private var acc

    init(_ periodo: Double, quieta: Double = 0.35, @ViewBuilder contenido: @escaping (Double) -> Contenido) {
        self.periodo = periodo
        self.quieta = quieta
        self.contenido = contenido
    }

    var body: some View {
        if acc.reducirMovimiento {
            contenido(quieta)
        } else {
            TimelineView(.animation) { linea in
                let t = linea.date.timeIntervalSinceReferenceDate
                contenido(t.truncatingRemainder(dividingBy: periodo) / periodo)
            }
        }
    }
}
