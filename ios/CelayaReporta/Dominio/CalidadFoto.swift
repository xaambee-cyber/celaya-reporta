import Foundation

/// ¿Se ve la foto? Revisión en el teléfono, sin internet, antes de mandarla:
///  - brillo promedio (muy oscura),
///  - varianza del laplaciano (muy borrosa o movida).
/// Trabaja sobre la luminancia de una versión chica (≈256 px). Mismos umbrales que Android.
enum CalidadFoto {
    enum Problema { case ninguno, oscura, borrosa, sobreexpuesta }

    struct Resultado {
        let problema: Problema
        let brillo: Double
        let nitidez: Double

        var ok: Bool { problema == .ninguno }
        var mensaje: String {
            switch problema {
            case .oscura: "La foto salió muy oscura y no se distingue el problema."
            case .borrosa: "La foto salió movida o borrosa y no se distingue el problema."
            case .sobreexpuesta: "La foto salió demasiado clara (con mucho brillo)."
            case .ninguno: "La foto se ve bien."
            }
        }

        static let buena = Resultado(problema: .ninguno, brillo: 128, nitidez: 100)
    }

    static let minBrillo = 28.0
    static let maxBrillo = 245.0
    static let minNitidez = 18.0

    /// `luma`: valores 0–255 en filas de `ancho`.
    static func evaluar(_ luma: [UInt8], ancho: Int, alto: Int) -> Resultado {
        precondition(luma.count == ancho * alto && ancho >= 3 && alto >= 3)
        var suma = 0
        for v in luma { suma += Int(v) }
        let brillo = Double(suma) / Double(luma.count)

        var n = 0
        var media = 0.0
        var m2 = 0.0
        for y in 1..<(alto - 1) {
            for x in 1..<(ancho - 1) {
                let i = y * ancho + x
                let lap = Double(4 * Int(luma[i]) - Int(luma[i - 1]) - Int(luma[i + 1]) - Int(luma[i - ancho]) - Int(luma[i + ancho]))
                n += 1
                let d = lap - media
                media += d / Double(n)
                m2 += d * (lap - media)
            }
        }
        let nitidez = n > 1 ? m2 / Double(n - 1) : 0
        let problema: Problema
        if brillo < minBrillo { problema = .oscura }
        else if brillo > maxBrillo { problema = .sobreexpuesta }
        else if nitidez < minNitidez { problema = .borrosa }
        else { problema = .ninguno }
        return Resultado(problema: problema, brillo: brillo, nitidez: nitidez)
    }
}

/// Placas mexicanas típicas: "ABC-123-D", "GTO 1234", "123-ABC". Solo para difuminarlas.
enum Placas {
    private static let patron = try! NSRegularExpression(pattern: #"^(?=.*\d)(?=.*[A-Z])[A-Z0-9]{2,4}[- ·.]?[A-Z0-9]{2,4}([- ·.]?[A-Z0-9]{1,2})?$"#)

    static func pareceplaca(_ texto: String) -> Bool {
        let t = texto.uppercased().trimmingCharacters(in: .whitespaces)
            .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
        guard (5...11).contains(t.count) else { return false }
        return patron.firstMatch(in: t, range: NSRange(t.startIndex..., in: t)) != nil
    }
}
