import Foundation

let zonaCelaya = TimeZone(identifier: "America/Mexico_City")!
let esMX = Locale(identifier: "es_MX")

struct Punto: Codable, Hashable {
    var lat: Double
    var lng: Double
    var precisionM: Double?
}

/// Jardín Principal de Celaya.
let centroCelaya = Punto(lat: 20.5222, lng: -100.8122, precisionM: nil)

enum Fechas {
    private static let conFraccion: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return f
    }()
    private static let sinFraccion: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime]
        return f
    }()

    static func isoAhora() -> String { conFraccion.string(from: Date()) }
    static func iso(_ d: Date) -> String { conFraccion.string(from: d) }

    /// Acepta "2026-11-26T20:58:19Z", con milisegundos o con microsegundos (Android).
    static func leer(_ s: String?) -> Date? {
        guard var s, !s.isEmpty else { return nil }
        if let d = conFraccion.date(from: s) ?? sinFraccion.date(from: s) { return d }
        // Más de 3 decimales: se recortan a milisegundos.
        if let punto = s.firstIndex(of: "."), let fin = s[punto...].firstIndex(where: { $0 == "Z" || $0 == "+" || $0 == "-" }) {
            let frac = s[s.index(after: punto)..<fin]
            if frac.count > 3 { s = String(s[..<s.index(after: punto)]) + frac.prefix(3) + s[fin...] }
            return conFraccion.date(from: s)
        }
        return nil
    }
}

/// Liga que abre el punto exacto en Google Maps (o en cualquier mapa del teléfono).
func ligaMaps(_ lat: Double, _ lng: Double) -> String {
    String(format: "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", locale: Locale(identifier: "en_US_POSIX"), lat, lng)
}

func distanciaM(_ lat1: Double, _ lng1: Double, _ lat2: Double, _ lng2: Double) -> Double {
    let r = 6_371_000.0
    let rad = Double.pi / 180
    let dLat = (lat2 - lat1) * rad
    let dLng = (lng2 - lng1) * rad
    let a = pow(sin(dLat / 2), 2) + cos(lat1 * rad) * cos(lat2 * rad) * pow(sin(dLng / 2), 2)
    return 2 * r * asin(min(1, sqrt(a)))
}

/// Teléfono mexicano a 10 dígitos; "" si no sirve.
func telefono10(_ s: String?) -> String {
    let d = (s ?? "").filter(\.isNumber)
    if d.count == 10 { return d }
    if d.count == 12, d.hasPrefix("52") { return String(d.dropFirst(2)) }
    if d.count == 13, d.hasPrefix("521") { return String(d.dropFirst(3)) }
    return ""
}

func fechaLegible(_ iso: String?) -> String {
    guard let d = Fechas.leer(iso) else { return "" }
    let f = DateFormatter()
    f.locale = esMX
    f.timeZone = zonaCelaya
    f.dateFormat = "d 'de' MMM · HH:mm"
    return f.string(from: d).replacingOccurrences(of: ".", with: "")
}

func haceCuanto(_ iso: String?, ahora: Date = Date()) -> String {
    guard let t = Fechas.leer(iso) else { return "" }
    let min = Int(ahora.timeIntervalSince(t) / 60)
    switch min {
    case ..<1: return "hace un momento"
    case ..<60: return "hace \(min) min"
    case ..<(60 * 24): return "hace \(min / 60) h"
    case ..<(60 * 24 * 2): return "ayer"
    default: return "hace \(min / (60 * 24)) días"
    }
}

/// "día 2 de ~5" para la barra del plazo.
struct AvancePlazo { let dia: Int; let de: Int; let fraccion: Double; let vencido: Bool }

func avancePlazo(_ creadoIso: String?, _ plazoDias: Int?, ahora: Date = Date()) -> AvancePlazo? {
    guard let plazoDias, plazoDias > 0, let t = Fechas.leer(creadoIso) else { return nil }
    let dias = Double(Int(ahora.timeIntervalSince(t) / 3600)) / 24
    let dia = max(1, Int(dias) + 1)
    return AvancePlazo(dia: dia, de: plazoDias, fraccion: min(max(dias / Double(plazoDias), 0), 1), vencido: dias > Double(plazoDias))
}

func textoPlazo(_ dias: Int?) -> String {
    guard let dias else { return "Plazo por confirmar" }
    return dias == 1 ? "Se atiende en ~1 día" : "Se atiende en ~\(dias) días"
}

/// "FRACC. EL VERGEL" → "Fracc. El Vergel"
func nombreBonito(_ s: String) -> String {
    s.lowercased(with: esMX).split(separator: " ").map { $0.prefix(1).uppercased(with: esMX) + $0.dropFirst() }.joined(separator: " ")
}

/// Domicilio corto: "Calle X, entre A y B, Col. C".
func domicilio(_ calle: String?, _ entre1: String?, _ entre2: String?, _ colonia: String?) -> String {
    var partes: [String] = []
    if let calle, !calle.trimmingCharacters(in: .whitespaces).isEmpty { partes.append(calle) }
    let e1 = entre1?.trimmingCharacters(in: .whitespaces) ?? ""
    let e2 = entre2?.trimmingCharacters(in: .whitespaces) ?? ""
    if !e1.isEmpty && !e2.isEmpty { partes.append("entre \(e1) y \(e2)") } else if !e1.isEmpty { partes.append("esq. \(e1)") }
    if let colonia, !colonia.trimmingCharacters(in: .whitespaces).isEmpty { partes.append("Col. \(nombreBonito(colonia))") }
    return partes.joined(separator: ", ")
}

func domicilio(_ u: UbicacionReporte) -> String { domicilio(u.calle, u.entre1, u.entre2, u.colonia) }

/// Concordancia: "1 rostro difuminado", "2 placas difuminadas", "1 rostro y 1 placa difuminados".
func etiquetaPrivacidad(_ rostros: Int, _ placas: Int) -> String {
    var partes: [String] = []
    if rostros > 0 { partes.append(rostros == 1 ? "1 rostro" : "\(rostros) rostros") }
    if placas > 0 { partes.append(placas == 1 ? "1 placa" : "\(placas) placas") }
    if partes.isEmpty { return "Revisada: sin rostros ni placas" }
    let participio: String
    if placas == 0 { participio = rostros == 1 ? "difuminado" : "difuminados" }
    else if rostros == 0 { participio = placas == 1 ? "difuminada" : "difuminadas" }
    else { participio = "difuminados" }
    return partes.joined(separator: " y ") + " " + participio
}

func codificarParaUrl(_ s: String) -> String {
    var permitidos = CharacterSet.alphanumerics
    permitidos.insert(charactersIn: "-._~")
    return s.addingPercentEncoding(withAllowedCharacters: permitidos) ?? s
}
