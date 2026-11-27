import Foundation
import UIKit

/// Error con mensaje para el vecino, tal como lo manda el puente.
struct ErrorApi: Error, LocalizedError {
    let codigo: String
    let mensaje: String
    let http: Int
    var errorDescription: String? { mensaje }
}

/// No hubo internet o el puente no respondió.
struct SinConexion: Error {}

/// Cliente del puente: token corto y firma del teléfono en cada solicitud.
/// Si el token vence, se renueva solo. Mismo comportamiento que Android (ApiCliente.kt).
actor ApiCliente {
    private let baseUrl: () -> String
    private let firmador: Firmador
    private let versionApp: String
    private var token: String?
    private var expira: Date = .distantPast
    private let sesion: URLSession

    init(baseUrl: @escaping () -> String, firmador: Firmador, versionApp: String) {
        self.baseUrl = baseUrl
        self.firmador = firmador
        self.versionApp = versionApp
        let c = URLSessionConfiguration.ephemeral
        c.timeoutIntervalForRequest = 35
        c.timeoutIntervalForResource = 60
        c.waitsForConnectivity = false
        c.urlCache = nil
        sesion = URLSession(configuration: c)
    }

    static let json: JSONEncoder = {
        let e = JSONEncoder()
        e.outputFormatting = [.withoutEscapingSlashes]
        return e
    }()

    private func asegurarSesion() async throws {
        if token != nil, Date() < expira.addingTimeInterval(-60) { return }
        let modelo = await MainActor.run { UIDevice.current.model }
        let alta = AltaDispositivo(llavePublica: firmador.llavePublica, plataforma: "ios", modelo: String(modelo.prefix(60)), versionApp: versionApp)
        let cuerpo = String(data: try Self.json.encode(alta), encoding: .utf8)!
        let datos = try await crudo("POST", "/v1/dispositivos", cuerpo, conToken: false)
        let reg = try JSONDecoder().decode(RespuestaRegistro.self, from: datos)
        token = reg.token
        expira = Fechas.leer(reg.expira) ?? Date().addingTimeInterval(600)
    }

    private func crudo(_ metodo: String, _ ruta: String, _ cuerpo: String?, conToken: Bool) async throws -> Data {
        let base = baseUrl().trimmingCharacters(in: CharacterSet(charactersIn: "/ "))
        guard let url = URL(string: base + ruta) else { throw ErrorApi(codigo: "url", mensaje: "La dirección del servidor no es válida.", http: 0) }
        let fecha = Fechas.isoAhora()
        let firma = try firmador.firmar(Data(Canonico.texto(metodo: metodo, ruta: ruta, fecha: fecha, cuerpo: cuerpo ?? "").utf8))
        var r = URLRequest(url: url, timeoutInterval: 35)
        r.httpMethod = metodo
        r.setValue(fecha, forHTTPHeaderField: "X-Fecha")
        r.setValue(firma, forHTTPHeaderField: "X-Firma")
        r.setValue("CelayaReporta-iOS/\(versionApp)", forHTTPHeaderField: "User-Agent")
        if conToken, let token { r.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        if let cuerpo, metodo != "GET" {
            r.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            r.httpBody = Data(cuerpo.utf8)
        } else if metodo == "POST" {
            r.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
            r.httpBody = Data()
        }
        let datos: Data
        let resp: URLResponse
        do {
            (datos, resp) = try await sesion.data(for: r)
        } catch {
            throw SinConexion()
        }
        let codigo = (resp as? HTTPURLResponse)?.statusCode ?? 0
        guard (200..<300).contains(codigo) else {
            let err = try? JSONDecoder().decode(CuerpoError.self, from: datos).error
            throw ErrorApi(codigo: err?.codigo ?? "http_\(codigo)", mensaje: err?.mensaje ?? "El servidor respondió \(codigo).", http: codigo)
        }
        return datos
    }

    private func pedir(_ metodo: String, _ ruta: String, _ cuerpo: String?) async throws -> Data {
        try await asegurarSesion()
        do {
            return try await crudo(metodo, ruta, cuerpo, conToken: true)
        } catch let e as ErrorApi where e.http == 401 && ["sesion_vencida", "dispositivo_desconocido"].contains(e.codigo) {
            token = nil
            try await asegurarSesion()
            return try await crudo(metodo, ruta, cuerpo, conToken: true)
        }
    }

    func get<R: Decodable>(_ ruta: String, _ tipo: R.Type) async throws -> R {
        try JSONDecoder().decode(tipo, from: try await pedir("GET", ruta, nil))
    }

    func post<T: Encodable, R: Decodable>(_ ruta: String, _ datos: T, _ tipo: R.Type) async throws -> R {
        let cuerpo = String(data: try Self.json.encode(datos), encoding: .utf8)!
        return try JSONDecoder().decode(tipo, from: try await pedir("POST", ruta, cuerpo))
    }

    func postVacio<R: Decodable>(_ ruta: String, _ tipo: R.Type) async throws -> R {
        try JSONDecoder().decode(tipo, from: try await pedir("POST", ruta, nil))
    }

    func postSinRespuesta<T: Encodable>(_ ruta: String, _ datos: T) async throws {
        let cuerpo = String(data: try Self.json.encode(datos), encoding: .utf8)!
        _ = try await pedir("POST", ruta, cuerpo)
    }

    func delete(_ ruta: String) async throws {
        _ = try await pedir("DELETE", ruta, nil)
    }

    func olvidarSesion() { token = nil }
}
