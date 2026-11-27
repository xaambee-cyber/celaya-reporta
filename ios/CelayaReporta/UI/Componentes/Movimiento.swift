import SwiftUI

extension Animation {
    /// La curva de la app: arranca rápido y se posa suave (igual que en Android).
    static func enfatizada(_ duracion: Double = 0.52) -> Animation { .timingCurve(0.05, 0.7, 0.1, 1, duration: duracion) }
    static func estandar(_ duracion: Double = 0.3) -> Animation { .timingCurve(0.2, 0, 0, 1, duration: duracion) }
}

/// Curva Bézier cúbica (x1, y1, x2, y2) evaluada en x ∈ [0, 1]: la misma de Android.
func curvaBezier(_ x: Double, _ x1: Double, _ y1: Double, _ x2: Double, _ y2: Double) -> Double {
    let x = min(max(x, 0), 1)
    if x == 0 || x == 1 { return x }
    func bx(_ t: Double) -> Double { 3 * (1 - t) * (1 - t) * t * x1 + 3 * (1 - t) * t * t * x2 + t * t * t }
    func by(_ t: Double) -> Double { 3 * (1 - t) * (1 - t) * t * y1 + 3 * (1 - t) * t * t * y2 + t * t * t }
    // Bisección: suficiente y estable para 60 cuadros por segundo.
    var lo = 0.0, hi = 1.0, t = x
    for _ in 0..<24 {
        t = (lo + hi) / 2
        if bx(t) < x { lo = t } else { hi = t }
    }
    return by(t)
}

func curvaEnfatizada(_ x: Double) -> Double { curvaBezier(x, 0.05, 0.7, 0.1, 1) }

/// Progreso 0→1 de una animación dibujada a mano (Canvas): avanza con el reloj desde que
/// aparece y deja de redibujar al terminar. Con "reducir movimiento" entrega 1 de inmediato.
struct Progreso<Contenido: View>: View {
    let duracion: Double
    var retraso: Double = 0
    var curva: (Double) -> Double = curvaEnfatizada
    @ViewBuilder var contenido: (Double) -> Contenido
    @Environment(\.acc) private var acc
    @State private var inicio = Date()
    @State private var terminado = false

    init(_ duracion: Double, retraso: Double = 0, curva: @escaping (Double) -> Double = curvaEnfatizada, @ViewBuilder contenido: @escaping (Double) -> Contenido) {
        self.duracion = duracion
        self.retraso = retraso
        self.curva = curva
        self.contenido = contenido
    }

    var body: some View {
        let quieto = acc.reducirMovimiento
        TimelineView(.animation(paused: quieto || terminado)) { linea in
            let s = linea.date.timeIntervalSince(inicio) - retraso
            contenido(quieto || terminado ? 1 : curva(min(max(s / duracion, 0), 1)))
        }
        .onAppear { inicio = Date() }
        .task {
            guard !quieto else { return }
            try? await Task.sleep(nanoseconds: UInt64((duracion + retraso + 0.05) * 1_000_000_000))
            terminado = true
        }
    }
}

/// Recuerda qué elementos de una lista ya hicieron su entrada (no repetirla al volver a verlos).
final class Entradas {
    var vistos = Set<String>()
}

private struct ModificadorEntrada: ViewModifier {
    let indice: Int
    let entradas: Entradas?
    let clave: String?
    let retraso: Double
    let distancia: CGFloat
    @Environment(\.acc) private var acc
    @State private var visible = false

    func body(content: Content) -> some View {
        let yaVisto = entradas != nil && clave != nil && entradas!.vistos.contains(clave!)
        let quieto = acc.reducirMovimiento || yaVisto
        content
            .opacity(quieto || visible ? 1 : 0)
            .offset(y: quieto || visible ? 0 : distancia)
            .onAppear {
                guard !quieto, !visible else { return }
                let espera = retraso + Double(min(indice, 8)) * 0.055
                withAnimation(.enfatizada().delay(espera)) { visible = true }
                if let entradas, let clave { entradas.vistos.insert(clave) }
            }
    }
}

extension View {
    /// Entrada escalonada: sube 24 pt y aparece. `indice` reparte el retraso (tope de 8 para
    /// que una lista larga no tarde). Con "reducir movimiento" no hace nada.
    func entrada(_ indice: Int = 0, entradas: Entradas? = nil, clave: String? = nil, retraso: Double = 0, distancia: CGFloat = 24) -> some View {
        modifier(ModificadorEntrada(indice: indice, entradas: entradas, clave: clave, retraso: retraso, distancia: distancia))
    }
}

/// Escala al presionar (resorte), para tarjetas y botones.
struct EstiloPresionable: ButtonStyle {
    var escala: CGFloat = 0.975
    @Environment(\.acc) private var acc

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !acc.reducirMovimiento ? escala : 1)
            .animation(.spring(response: 0.3, dampingFraction: 0.55), value: configuration.isPressed)
    }
}

/// Número que rueda hasta su valor al aparecer y cada vez que cambia.
struct NumeroAnimado: View {
    let valor: Int
    var estilo: Estilo = .displaySmall
    var color: Color?
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema
    @State private var mostrado = 0

    var body: some View {
        Text("\(mostrado)")
            .estilo(estilo)
            .foregroundStyle(color ?? tema.sobreSuperficie)
            .contentTransition(.numericText(value: Double(mostrado)))
            .onAppear { mover() }
            .onChange(of: valor) { _, _ in mover() }
    }

    private func mover() {
        if acc.reducirMovimiento {
            mostrado = valor
        } else {
            withAnimation(.spring(response: 0.7, dampingFraction: 0.8).delay(0.15)) { mostrado = valor }
        }
    }
}

/// Brillo que recorre un elemento (esqueletos de carga y botones principales).
struct Brillo: ViewModifier {
    var color: Color = .white
    var intensidad: Double = 0.35
    var duracion: Double = 1.5
    var pausa: Double = 0
    @Environment(\.acc) private var acc

    func body(content: Content) -> some View {
        if acc.reducirMovimiento {
            content
        } else {
            content.overlay(
                Ciclo(duracion + pausa) { fase in
                    GeometryReader { geo in
                        let avance = min(fase * (duracion + pausa) / duracion, 1.2)
                        let ancho = geo.size.width * 0.45
                        let x = -ancho + (geo.size.width + ancho * 2) * avance
                        LinearGradient(colors: [color.opacity(0), color.opacity(intensidad), color.opacity(0)], startPoint: .leading, endPoint: .trailing)
                            .frame(width: ancho)
                            .rotationEffect(.degrees(18))
                            .offset(x: x - ancho / 2)
                            .frame(maxHeight: .infinity)
                    }
                }
                .allowsHitTesting(false)
            )
        }
    }
}

extension View {
    func brillo(color: Color = .white, intensidad: Double = 0.35, duracion: Double = 1.5, pausa: Double = 0) -> some View {
        modifier(Brillo(color: color, intensidad: intensidad, duracion: duracion, pausa: pausa))
    }
}

/// Tarjeta "fantasma" mientras carga una lista.
struct TarjetaFantasma: View {
    @Environment(\.tema) private var tema

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            RoundedRectangle(cornerRadius: 16).fill(tema.variante).frame(width: 48, height: 48).brillo(intensidad: 0.5)
            VStack(alignment: .leading, spacing: 10) {
                RoundedRectangle(cornerRadius: 8).fill(tema.variante).frame(height: 16).padding(.trailing, 60).brillo(intensidad: 0.5)
                RoundedRectangle(cornerRadius: 6).fill(tema.variante).frame(height: 12).padding(.trailing, 20).brillo(intensidad: 0.5)
                RoundedRectangle(cornerRadius: 12).fill(tema.variante).frame(width: 96, height: 24).brillo(intensidad: 0.5)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .accessibilityLabel("Cargando")
    }
}

/// Indicador de carga con la paloma oficial: planea (sube y baja), y debajo tres puntos
/// dorados que se encienden en ola. Reemplaza al círculo genérico.
struct PalomaCargando: View {
    var texto: String?
    var tam: CGFloat = 76
    var colorTexto: Color?
    @Environment(\.tema) private var tema

    var body: some View {
        VStack(spacing: 0) {
            Ciclo(1.6, quieta: 0.25) { t in
                VStack(spacing: 6) {
                    Canvas { ctx, size in
                        let ola = sin(t * 2 * .pi)
                        dibujarPaloma(ctx, centro: CGPoint(x: size.width / 2, y: size.height * 0.45 + ola * size.height * 0.06), ancho: size.width * 0.86, grados: ola * 4)
                    }
                    .frame(width: tam, height: tam * 0.8)
                    HStack(spacing: 6) {
                        ForEach(0..<3, id: \.self) { i in
                            let fase = ((t - Double(i) * 0.18).truncatingRemainder(dividingBy: 1) + 1).truncatingRemainder(dividingBy: 1)
                            let a = 0.25 + 0.75 * max(0, sin(fase * .pi))
                            Circle().fill(Paleta.dorado).frame(width: 7, height: 7).opacity(a).scaleEffect(0.7 + a * 0.3)
                        }
                    }
                }
            }
            if let texto {
                Text(texto)
                    .estilo(.bodyLarge)
                    .foregroundStyle(colorTexto ?? tema.sobreVariante)
                    .multilineTextAlignment(.center)
                    .padding(.top, 14)
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel(texto ?? "Cargando")
    }
}
