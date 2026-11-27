import CoreText
import SwiftUI
import UIKit

extension Color {
    /// Color desde 0xRRGGBB (opacidad aparte).
    init(hex: UInt32, alpha: Double = 1) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: alpha
        )
    }
}

/// Identidad "Celaya es la esperanza": los tres colores del logo oficial (guinda #A02241,
/// dorado #C69D57, verde #007435) más el guinda oscuro #611232 de la página del hackathon.
/// Mismos valores que la app de Android (ui/tema/Tema.kt).
enum Paleta {
    static let guinda900 = Color(hex: 0x4A0D24)
    static let guinda700 = Color(hex: 0x611232)
    static let guinda500 = Color(hex: 0xA02241)
    static let guinda100 = Color(hex: 0xF6DCE4)
    static let dorado = Color(hex: 0xC69D57)
    static let doradoTexto = Color(hex: 0x85642A)
    static let doradoClaro = Color(hex: 0xF3E7CF)
    static let doradoSuave = Color(hex: 0xE8CF9C)
    static let olivo = Color(hex: 0x007435)
    static let olivoClaro = Color(hex: 0xD3EBDD)
    static let verdeMenta = Color(hex: 0x8FD3A8)
    static let pizarra = Color(hex: 0x5B6B8C)
    static let pizarraClaro = Color(hex: 0xDDE3EF)
    static let crema = Color(hex: 0xFBF7F1)
    static let tinta = Color(hex: 0x1E1A1B)
    static let gris = Color(hex: 0x6F6A6C)
    static let rojo = Color(hex: 0xB3261E)
    static let rojoClaro = Color(hex: 0xF9DEDC)
}

/// Colores de la app según el tema (claro / oscuro / alto contraste). Equivale al
/// ColorScheme de Material en Android, con los mismos valores.
struct Tema {
    var primario: Color
    var sobrePrimario: Color
    var contenedorPrimario: Color
    var sobreContenedorPrimario: Color
    var secundario: Color
    var contenedorSecundario: Color
    var sobreContenedorSecundario: Color
    var terciario: Color
    var contenedorTerciario: Color
    var sobreContenedorTerciario: Color
    var fondo: Color
    var sobreFondo: Color
    var superficie: Color
    var sobreSuperficie: Color
    var variante: Color
    var sobreVariante: Color
    var contorno: Color
    var contornoSuave: Color
    var error: Color
    var contenedorError: Color
    var sobreContenedorError: Color

    static let claro = Tema(
        primario: Paleta.guinda700, sobrePrimario: .white,
        contenedorPrimario: Paleta.guinda100, sobreContenedorPrimario: Paleta.guinda900,
        secundario: Paleta.doradoTexto, contenedorSecundario: Paleta.doradoClaro, sobreContenedorSecundario: Color(hex: 0x4A3810),
        terciario: Paleta.olivo, contenedorTerciario: Paleta.olivoClaro, sobreContenedorTerciario: Color(hex: 0x1F3612),
        fondo: Paleta.crema, sobreFondo: Paleta.tinta,
        superficie: .white, sobreSuperficie: Paleta.tinta,
        variante: Color(hex: 0xF1EAE0), sobreVariante: Color(hex: 0x5E5759),
        contorno: Color(hex: 0xD9CFC2), contornoSuave: Color(hex: 0xE8DFD2),
        error: Paleta.rojo, contenedorError: Paleta.rojoClaro, sobreContenedorError: Color(hex: 0x410E0B)
    )

    static let oscuro = Tema(
        primario: Color(hex: 0xF0A9BD), sobrePrimario: Paleta.guinda900,
        contenedorPrimario: Color(hex: 0x5C1530), sobreContenedorPrimario: Color(hex: 0xFFD9E3),
        secundario: Color(hex: 0xE2C68A), contenedorSecundario: Color(hex: 0x574416), sobreContenedorSecundario: Color(hex: 0xF7E3B8),
        terciario: Color(hex: 0xA9D38E), contenedorTerciario: Color(hex: 0x2F4F1E), sobreContenedorTerciario: Color(hex: 0xC6EFAA),
        fondo: Color(hex: 0x1A1214), sobreFondo: Color(hex: 0xF1E6E8),
        superficie: Color(hex: 0x231A1C), sobreSuperficie: Color(hex: 0xF1E6E8),
        variante: Color(hex: 0x3A2E31), sobreVariante: Color(hex: 0xD7C5C9),
        contorno: Color(hex: 0x5A4B4F), contornoSuave: Color(hex: 0x44383B),
        error: Color(hex: 0xF2B8B5), contenedorError: Color(hex: 0x8C1D18), sobreContenedorError: Color(hex: 0xF9DEDC)
    )

    static func de(oscuro: Bool, altoContraste: Bool) -> Tema {
        var t = oscuro ? Tema.oscuro : Tema.claro
        guard altoContraste else { return t }
        // Alto contraste: negro sobre blanco (o al revés), bordes marcados, sin grises tenues.
        if oscuro {
            t.primario = Color(hex: 0xFFD6E2); t.fondo = .black; t.superficie = .black
            t.sobreSuperficie = .white; t.sobreFondo = .white; t.sobreVariante = .white
            t.variante = Color(hex: 0x1C1C1C); t.contorno = .white; t.contornoSuave = Color(hex: 0xBBBBBB)
        } else {
            t.primario = Paleta.guinda900; t.contenedorPrimario = Color(hex: 0xFFE3EC); t.sobreContenedorPrimario = .black
            t.secundario = Color(hex: 0x5E4410); t.fondo = .white; t.superficie = .white
            t.sobreSuperficie = .black; t.sobreFondo = .black; t.sobreVariante = .black
            t.variante = Color(hex: 0xF2F2F2); t.contorno = .black; t.contornoSuave = Color(hex: 0x444444)
        }
        return t
    }
}

/// Ajustes de accesibilidad disponibles en toda la app.
struct Accesibilidad {
    var modoFacil = false
    var altoContraste = false
    var reducirMovimiento = false
    var leerEnVoz = false
    var oscuro = false
    var decir: @MainActor (String) -> Void = { _ in }

    /// Alto mínimo de un botón principal.
    var botonAlto: CGFloat { modoFacil ? 76 : 62 }
    var toque: CGFloat { modoFacil ? 56 : 48 }
    var borde: CGFloat { altoContraste ? 2 : 1 }
    var escala: CGFloat { modoFacil ? 1.18 : 1 }
}

private struct ClaveAccesibilidad: EnvironmentKey { static let defaultValue = Accesibilidad() }
private struct ClaveTema: EnvironmentKey { static let defaultValue = Tema.claro }

extension EnvironmentValues {
    var acc: Accesibilidad {
        get { self[ClaveAccesibilidad.self] }
        set { self[ClaveAccesibilidad.self] = newValue }
    }
    var tema: Tema {
        get { self[ClaveTema.self] }
        set { self[ClaveTema.self] = newValue }
    }
}

// MARK: - Tipografía

/// La misma escala que Android: títulos en Montserrat (la del logotipo), texto corrido
/// en la letra del sistema. Con "modo fácil" todo crece 18 %.
enum Estilo {
    case displayLarge, displayMedium, displaySmall
    case headlineLarge, headlineMedium, headlineSmall
    case titleLarge, titleMedium, titleSmall
    case bodyLarge, bodyMedium, bodySmall
    case labelLarge, labelMedium, labelSmall

    var tamano: CGFloat {
        switch self {
        case .displayLarge: 44
        case .displayMedium: 36
        case .displaySmall: 30
        case .headlineLarge: 28
        case .headlineMedium: 24
        case .headlineSmall: 21
        case .titleLarge: 19
        case .titleMedium: 17
        case .titleSmall: 15
        case .bodyLarge: 17
        case .bodyMedium: 15
        case .bodySmall: 13
        case .labelLarge: 16
        case .labelMedium: 13
        case .labelSmall: 12
        }
    }

    /// Peso en Montserrat (nil = letra del sistema).
    var pesoMontserrat: CGFloat? {
        switch self {
        case .displayLarge, .displayMedium, .displaySmall, .headlineLarge: 800
        case .headlineMedium, .headlineSmall, .titleLarge, .titleMedium, .titleSmall, .labelLarge: 700
        case .labelMedium, .labelSmall: 600
        case .bodyLarge, .bodyMedium, .bodySmall: nil
        }
    }

    var espacio: CGFloat {
        switch self {
        case .displayLarge: -0.8
        case .displayMedium: -0.6
        case .displaySmall: -0.4
        case .headlineLarge: -0.3
        case .headlineMedium: -0.2
        case .labelMedium: 0.4
        case .labelSmall: 0.6
        default: 0
        }
    }

    var estiloSistema: Font.TextStyle {
        switch self {
        case .displayLarge, .displayMedium, .displaySmall: .largeTitle
        case .headlineLarge, .headlineMedium: .title
        case .headlineSmall: .title2
        case .titleLarge: .title3
        case .titleMedium, .titleSmall: .headline
        case .bodyLarge, .bodyMedium: .body
        case .bodySmall: .footnote
        case .labelLarge: .headline
        case .labelMedium, .labelSmall: .caption
        }
    }
}

enum Tipografia {
    private static var cache: [String: UIFont] = [:]

    /// Montserrat variable con el peso exacto (eje "wght"). Si no carga, letra del sistema.
    static func montserrat(_ tam: CGFloat, peso: CGFloat) -> UIFont {
        let clave = "\(tam)-\(peso)"
        if let f = cache[clave] { return f }
        let wght = 0x7767_6874 // 'wght'
        let base = UIFontDescriptor(fontAttributes: [.family: "Montserrat"])
        let conPeso = base.addingAttributes([
            UIFontDescriptor.AttributeName(rawValue: kCTFontVariationAttribute as String): [wght: peso],
        ])
        var fuente = UIFont(descriptor: conPeso, size: tam)
        if fuente.familyName != "Montserrat" {
            fuente = UIFont.systemFont(ofSize: tam, weight: peso >= 800 ? .heavy : peso >= 700 ? .bold : .semibold)
        }
        cache[clave] = fuente
        return fuente
    }

    static func fuente(_ e: Estilo, escala: CGFloat) -> Font {
        let tam = e.tamano * escala
        let metrica = UIFontMetrics(forTextStyle: e.estiloSistema.uiTextStyle)
        if let peso = e.pesoMontserrat {
            return Font(metrica.scaledFont(for: montserrat(tam, peso: peso)))
        }
        return Font(metrica.scaledFont(for: UIFont.systemFont(ofSize: tam)))
    }
}

extension Font.TextStyle {
    var uiTextStyle: UIFont.TextStyle {
        switch self {
        case .largeTitle: .largeTitle
        case .title: .title1
        case .title2: .title2
        case .title3: .title3
        case .headline: .headline
        case .subheadline: .subheadline
        case .callout: .callout
        case .footnote: .footnote
        case .caption: .caption1
        case .caption2: .caption2
        default: .body
        }
    }
}

private struct ModificadorEstilo: ViewModifier {
    let estilo: Estilo
    @Environment(\.acc) private var acc

    func body(content: Content) -> some View {
        content
            .font(Tipografia.fuente(estilo, escala: acc.escala))
            .tracking(estilo.espacio)
    }
}

extension View {
    /// Aplica un estilo de texto de la app (`.estilo(.titleLarge)`).
    func estilo(_ e: Estilo) -> some View { modifier(ModificadorEstilo(estilo: e)) }
}

/// Colores de estatus (nunca solo color: siempre van con texto e ícono).
enum ColoresEstatus {
    static func fondo(_ estatus: Int?, estado: String = "", tema t: Tema, oscuro: Bool) -> Color {
        if estado == "fallido" { return t.contenedorError }
        switch estatus {
        case 1: return oscuro ? Color(hex: 0x2E3850) : Paleta.pizarraClaro
        case 2: return t.contenedorSecundario
        case 3: return t.contenedorTerciario
        default: return t.variante
        }
    }

    static func texto(_ estatus: Int?, estado: String = "", tema t: Tema, oscuro: Bool) -> Color {
        if estado == "fallido" { return t.sobreContenedorError }
        switch estatus {
        case 1: return oscuro ? Color(hex: 0xD5DEF5) : Color(hex: 0x2B3753)
        case 2: return t.sobreContenedorSecundario
        case 3: return t.sobreContenedorTerciario
        default: return t.sobreVariante
        }
    }
}

/// Color de cada paso del seguimiento (Recibido, En proceso, Resuelto, No procede).
func colorPaso(_ estatus: Int) -> Color {
    switch estatus {
    case 1: Paleta.pizarra
    case 2: Paleta.dorado
    case 3: Paleta.olivo
    default: Paleta.gris
    }
}
