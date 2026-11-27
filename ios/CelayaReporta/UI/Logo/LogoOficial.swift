import SwiftUI

/// Cuánto se ve de cada parte del logo (0 = nada, 1 = completo).
struct AnimLogo: Equatable {
    var ave: CGFloat = 1
    var simbolo: CGFloat = 1
    var rama: CGFloat = 1
    var texto: CGFloat = 1
    var lema: CGFloat = 1
    var gobierno: CGFloat = 1

    static let completo = AnimLogo()
}

/// Las piezas del logo ya convertidas a Path (se leen una sola vez).
enum PiezasLogo {
    struct Lista {
        let pieza: PiezaLogo
        let trazo: Path
        let caja: CGRect
        let indiceSimbolo: Int
    }

    static let lista: [Lista] = {
        var n = 0
        return LogoCelaya.piezas.map { p in
            let path = Path(svg: p.trazo)
            var i = -1
            if p.rol == .simbolo { i = n; n += 1 }
            return Lista(pieza: p, trazo: path, caja: path.boundingRect, indiceSimbolo: i)
        }
    }()
}

/// Rebote al final (easeOutBack): las piezas llegan, se pasan un poco y se acomodan.
func rebote(_ t: CGFloat) -> CGFloat {
    if t <= 0 { return 0 }
    if t >= 1 { return 1 }
    let c1: CGFloat = 1.70158
    let c3 = c1 + 1
    let x = t - 1
    return 1 + c3 * x * x * x + c1 * x * x
}

func suave(_ t: CGFloat) -> CGFloat {
    let x = min(max(t, 0), 1)
    return 1 - (1 - x) * (1 - x) * (1 - x)
}

/// El logo OFICIAL de Celaya, dibujado con sus trazos originales.
///  - soloSimbolo: ave + C + rama, sin texto (para espacios chicos).
///  - monocromo: un solo color (por ejemplo, blanco sobre guinda).
struct LogoOficial: View {
    var anim: AnimLogo = .completo
    var soloSimbolo = false
    var monocromo: Color?

    var body: some View {
        let ancho = soloSimbolo ? LogoCelaya.anchoSimbolo : LogoCelaya.ancho
        Canvas { ctx, size in
            let k = size.width / ancho
            ctx.scaleBy(x: k, y: k)
            for p in PiezasLogo.lista {
                if soloSimbolo, [.textoCelaya, .lema, .gobierno].contains(p.pieza.rol) { continue }
                dibujar(p, en: ctx)
            }
        }
        .aspectRatio(ancho / LogoCelaya.alto, contentMode: .fit)
        .accessibilityElement()
        .accessibilityLabel("Logo del Gobierno Municipal de Celaya 2024–2027, es la esperanza")
    }

    private func dibujar(_ p: PiezasLogo.Lista, en contexto: GraphicsContext) {
        var c = contexto
        let color = monocromo ?? p.pieza.color
        let caja = p.caja
        switch p.pieza.rol {
        case .ave:
            // El ave dorada aparece como una pincelada de izquierda a derecha.
            let t = suave(anim.ave)
            guard t > 0 else { return }
            c.clip(to: Path(CGRect(x: caja.minX - 2, y: caja.minY - 2, width: (caja.width + 4) * t, height: caja.height + 4)))
            c.fill(p.trazo, with: .color(color))
        case .simbolo:
            // Las 5 piezas guinda de la C llegan escalonadas, con rebote.
            let t = rebote(min(max(anim.simbolo * 6 - CGFloat(p.indiceSimbolo), 0), 1))
            guard t > 0 else { return }
            escalar(&c, t, en: CGPoint(x: caja.midX, y: caja.midY))
            c.opacity = min(max(t, 0), 1)
            c.fill(p.trazo, with: .color(color))
        case .rama:
            // La rama brota desde su base (abajo a la derecha) y se endereza.
            let t = rebote(anim.rama)
            guard t > 0 else { return }
            let base = CGPoint(x: caja.maxX, y: caja.maxY)
            c.translateBy(x: base.x, y: base.y)
            c.rotate(by: .degrees(Double(-28 * (1 - t))))
            c.scaleBy(x: t, y: t)
            c.translateBy(x: -base.x, y: -base.y)
            c.fill(p.trazo, with: .color(color))
        case .textoCelaya:
            // "Celaya" se escribe de izquierda a derecha.
            let t = suave(anim.texto)
            guard t > 0 else { return }
            c.clip(to: Path(CGRect(x: caja.minX - 2, y: caja.minY - 2, width: (caja.width + 4) * t, height: caja.height + 4)))
            c.fill(p.trazo, with: .color(color))
        case .lema:
            // "es la esperanza" sube y aparece.
            let t = suave(anim.lema)
            guard t > 0 else { return }
            c.translateBy(x: 0, y: 14 * (1 - t))
            c.opacity = t
            c.fill(p.trazo, with: .color(color))
        case .gobierno:
            let t = suave(anim.gobierno)
            guard t > 0 else { return }
            c.opacity = t
            c.fill(p.trazo, with: .color(color))
        }
    }

    private func escalar(_ c: inout GraphicsContext, _ s: CGFloat, en pivote: CGPoint) {
        c.translateBy(x: pivote.x, y: pivote.y)
        c.scaleBy(x: s, y: s)
        c.translateBy(x: -pivote.x, y: -pivote.y)
    }
}

/// Intro de ~2.6 s con el logo oficial animado por partes:
///   0.0 pincelada dorada del ave → 0.45 llegan las piezas guinda → 1.0 brota la rama
///   → 1.25 se escribe "Celaya" → 1.75 "es la esperanza" → 1.95 "Gobierno 2024–2027"
///   → 2.15 nombre de la app. Un toque la salta. Respeta "reducir movimiento".
struct IntroLogo: View {
    var reducirMovimiento: Bool
    var alTerminar: () -> Void
    @State private var inicio = Date()
    @State private var terminado = false
    private let total: Double = 2600

    var body: some View {
        TimelineView(.animation(paused: reducirMovimiento || terminado)) { linea in
            let ms = reducirMovimiento ? total : min(total, linea.date.timeIntervalSince(inicio) * 1000)
            contenido(ms)
        }
        .onAppear {
            inicio = Date()
            DispatchQueue.main.asyncAfter(deadline: .now() + (reducirMovimiento ? 0.7 : (total + 250) / 1000)) { terminar() }
        }
    }

    private func contenido(_ ms: Double) -> some View {
        func tramo(_ desde: Double, _ dura: Double) -> CGFloat { CGFloat(min(max((ms - desde) / dura, 0), 1)) }
        let anim = AnimLogo(
            ave: tramo(0, 600), simbolo: tramo(450, 700), rama: tramo(1000, 450),
            texto: tramo(1250, 550), lema: tramo(1750, 400), gobierno: tramo(1950, 350)
        )
        let nombre = suave(tramo(2150, 400))
        return ZStack {
            Color(hex: 0xFFFDF9).ignoresSafeArea()
            VStack(spacing: 0) {
                LogoOficial(anim: anim).padding(.horizontal, 28)
                Text("Celaya Reporta")
                    .font(Font(Tipografia.montserrat(30, peso: 800)))
                    .foregroundStyle(Paleta.guinda700)
                    .padding(.top, 36 + (1 - nombre) * 10)
                    .opacity(nombre)
                Text("Reporte ciudadano inteligente")
                    .font(.system(size: 16))
                    .foregroundStyle(Paleta.doradoTexto)
                    .opacity(nombre)
            }
            VStack {
                Spacer()
                Text("Hackathon Celaya Innova 2026")
                    .font(.system(size: 13))
                    .foregroundStyle(Paleta.gris.opacity(nombre))
                    .padding(.bottom, 28)
            }
        }
        .contentShape(Rectangle())
        .onTapGesture { terminar() }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Celaya Reporta. Toca para continuar.")
        .accessibilityAddTraits(.isButton)
    }

    private func terminar() {
        guard !terminado else { return }
        terminado = true
        alTerminar()
    }
}
