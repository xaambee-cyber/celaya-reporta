import Foundation
import Observation

/// Accesibilidad y tema. Todo se puede cambiar en Ajustes. Mismos campos que Android.
struct Ajustes: Equatable {
    var modoFacil = false
    var altoContraste = false
    var leerEnVoz = false
    var reducirMovimiento = false
    /// sistema | claro | oscuro
    var tema = "sistema"
    var onboardingVisto = false
    var guiaInicioVista = false
    var servidorUrl = ""
    var modoDemo = false
}

@MainActor
@Observable
final class Preferencias {
    private let d: UserDefaults
    private(set) var ajustes: Ajustes

    init(_ defaults: UserDefaults = .standard) {
        d = defaults
        ajustes = Ajustes(
            modoFacil: defaults.bool(forKey: "modo_facil"),
            altoContraste: defaults.bool(forKey: "alto_contraste"),
            leerEnVoz: defaults.bool(forKey: "leer_en_voz"),
            reducirMovimiento: defaults.bool(forKey: "reducir_movimiento"),
            tema: defaults.string(forKey: "tema") ?? "sistema",
            onboardingVisto: defaults.bool(forKey: "onboarding_visto"),
            guiaInicioVista: defaults.bool(forKey: "guia_inicio_vista"),
            servidorUrl: defaults.string(forKey: "servidor_url") ?? "",
            modoDemo: defaults.bool(forKey: "modo_demo")
        )
    }

    /// Cambia los ajustes y los guarda.
    func cambiar(_ f: (inout Ajustes) -> Void) {
        var a = ajustes
        f(&a)
        guard a != ajustes else { return }
        ajustes = a
        escribir()
    }

    private func escribir() {
        let a = ajustes
        d.set(a.modoFacil, forKey: "modo_facil")
        d.set(a.altoContraste, forKey: "alto_contraste")
        d.set(a.leerEnVoz, forKey: "leer_en_voz")
        d.set(a.reducirMovimiento, forKey: "reducir_movimiento")
        d.set(a.tema, forKey: "tema")
        d.set(a.onboardingVisto, forKey: "onboarding_visto")
        d.set(a.guiaInicioVista, forKey: "guia_inicio_vista")
        d.set(a.servidorUrl, forKey: "servidor_url")
        d.set(a.modoDemo, forKey: "modo_demo")
    }

    var contactoCifrado: String? {
        get { d.string(forKey: "contacto_cifrado") }
        set { if let newValue { d.set(newValue, forKey: "contacto_cifrado") } else { d.removeObject(forKey: "contacto_cifrado") } }
    }

    /// La intro completa se ve una vez al día; después es instantánea.
    func introVistaHoy(_ hoy: String) -> Bool { d.string(forKey: "intro_dia") == hoy }
    func marcarIntro(_ hoy: String) { d.set(hoy, forKey: "intro_dia") }
}
