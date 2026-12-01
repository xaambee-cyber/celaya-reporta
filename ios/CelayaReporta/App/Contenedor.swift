import Foundation
import Observation
import UIKit

/// Dependencias de la app, armadas a mano (sin librerías de inyección). Igual que Android.
@MainActor
@Observable
final class Contenedor {
    let prefs: Preferencias
    let almacen: Almacen
    let demo: RepositorioDemo
    @ObservationIgnored private let remoto: RepositorioRemoto
    @ObservationIgnored let ubicador: Ubicador
    @ObservationIgnored let lector = Lector()
    /// Pantalla a abrir al tocar un aviso ("reporte/ID" o "pendiente/ID").
    var destino: String?
    /// Modo de capturas automáticas (`-captura <nombre>` al lanzar la app).
    let captura: String?

    static let versionApp = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.1.0"
    /// Servidor oficial (Info.plist → PuenteURL). En Ajustes → Pruebas se puede cambiar por otro.
    static let servidorOficial = (Bundle.main.object(forInfoDictionaryKey: "PuenteURL") as? String)
        .flatMap { $0.isEmpty ? nil : $0 } ?? "https://celaya-reporta.72-60-117-132.sslip.io"

    static let compartido: Contenedor = {
        let args = ProcessInfo.processInfo.arguments
        let captura = args.firstIndex(of: "-captura").flatMap { args.indices.contains($0 + 1) ? args[$0 + 1] : nil }
        if captura != nil {
            let suite = UserDefaults(suiteName: "capturas")!
            suite.removePersistentDomain(forName: "capturas")
            return Contenedor(prefs: Preferencias(suite), almacen: Almacen(enMemoria: true), demo: RepositorioDemo(retrasoMs: 0), captura: captura)
        }
        return Contenedor(prefs: Preferencias(), almacen: Almacen(), demo: RepositorioDemo(), captura: nil)
    }()

    init(prefs: Preferencias, almacen: Almacen, demo: RepositorioDemo, captura: String?) {
        self.prefs = prefs
        self.almacen = almacen
        self.demo = demo
        self.captura = captura
        ubicador = Ubicador()
        let api = ApiCliente(
            // UserDefaults se puede leer desde cualquier hilo (el cliente corre fuera del hilo principal).
            baseUrl: {
                let propio = (captura == nil ? UserDefaults.standard : UserDefaults(suiteName: "capturas")!)
                    .string(forKey: "servidor_url")?.trimmingCharacters(in: .whitespaces) ?? ""
                return propio.isEmpty ? Contenedor.servidorOficial : propio
            },
            firmador: FirmadorSeguro(),
            versionApp: Self.versionApp
        )
        remoto = RepositorioRemoto(api: api)
        if captura != nil { ubicador.fijo = centroCelaya }
    }

    /// En modo demostración todo funciona sin servidor (para presentar sin internet).
    /// Sin dirección escrita se usa el servidor oficial: la app funciona tal cual sale de la caja.
    var modoDemo: Bool { captura != nil || prefs.ajustes.modoDemo }
    var servidorActual: String {
        let propio = prefs.ajustes.servidorUrl.trimmingCharacters(in: .whitespaces)
        return propio.isEmpty ? Self.servidorOficial : propio
    }
    var repo: Repositorio { modoDemo ? demo : remoto }

    func contacto() -> Contacto {
        guard let c = prefs.contactoCifrado, let texto = CifradoLocal.descifrar(c),
              let ct = try? JSONDecoder().decode(Contacto.self, from: Data(texto.utf8)) else { return Contacto() }
        return ct
    }

    func guardarContacto(_ c: Contacto) {
        if c.vacio {
            prefs.contactoCifrado = nil
        } else if let d = try? JSONEncoder().encode(c), let texto = String(data: d, encoding: .utf8) {
            prefs.contactoCifrado = CifradoLocal.cifrar(texto)
        }
    }

    func decir(_ texto: String) {
        if prefs.ajustes.leerEnVoz { lector.decir(texto) }
    }

    /// "Borrar mis datos": servidor, teléfono, fotos y llaves.
    func borrarMisDatos() async {
        try? await repo.borrarMisDatos()
        almacen.borrarTodo()
        prefs.contactoCifrado = nil
        CifradoLocal.olvidar()
    }
}
