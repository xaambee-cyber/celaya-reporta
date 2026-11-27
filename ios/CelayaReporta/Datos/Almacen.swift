import Foundation
import Observation

/// Copia local de cada reporte (para verlo sin internet y detectar cambios de estatus).
struct ReporteLocal: Codable, Identifiable {
    var id: String
    /// El reporte completo tal como lo mandó el puente.
    var reporte: Reporte
    var estatus: Int?
    var eventos: Int
    var actualizado: Date
    /// Foto procesada guardada en el teléfono (para verla en el detalle).
    var fotoLocal: String?
}

/// Reporte guardado SIN SEÑAL. Estados:
///  esperando_senal → (vuelve el internet, la IA lo analiza) → listo_para_revisar → (el vecino lo envía) se borra.
struct Pendiente: Codable, Identifiable, Hashable {
    var id: String
    var fotoRuta: String?
    var texto: String?
    var lat: Double
    var lng: Double
    var precisionM: Double?
    var enElLugar: Bool
    var capturadaEn: String?
    var creado: Date
    var estado: String
    var propuesta: Propuesta?
    var error: String?
}

/// Lo que se guarda en el teléfono (equivale a la base Room de Android): archivos JSON
/// en la carpeta privada de la app, protegidos con la protección de datos de iOS.
@MainActor
@Observable
final class Almacen {
    private(set) var reportes: [ReporteLocal] = []
    private(set) var pendientes: [Pendiente] = []

    nonisolated static var carpeta: URL {
        let u = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0].appendingPathComponent("CelayaReporta", isDirectory: true)
        try? FileManager.default.createDirectory(at: u, withIntermediateDirectories: true)
        return u
    }

    private let archivoReportes: URL
    private let archivoPendientes: URL
    private let enMemoria: Bool

    init(enMemoria: Bool = false) {
        self.enMemoria = enMemoria
        archivoReportes = Self.carpeta.appendingPathComponent("reportes.json")
        archivoPendientes = Self.carpeta.appendingPathComponent("pendientes.json")
        guard !enMemoria else { return }
        if let d = try? Data(contentsOf: archivoReportes), let l = try? JSONDecoder().decode([ReporteLocal].self, from: d) { reportes = l }
        if let d = try? Data(contentsOf: archivoPendientes), let l = try? JSONDecoder().decode([Pendiente].self, from: d) { pendientes = l }
        ordenar()
    }

    private func ordenar() {
        reportes.sort { $0.actualizado > $1.actualizado }
        pendientes.sort { $0.creado > $1.creado }
    }

    private func guardar() {
        guard !enMemoria else { return }
        try? JSONEncoder().encode(reportes).write(to: archivoReportes, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
        try? JSONEncoder().encode(pendientes).write(to: archivoPendientes, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }

    // MARK: Reportes

    func uno(_ id: String) -> ReporteLocal? { reportes.first { $0.id == id } }

    /// Guarda la última versión de un reporte.
    func recordar(_ r: Reporte, fotoLocal: String? = nil) {
        let previo = uno(r.id)
        let nuevo = ReporteLocal(id: r.id, reporte: r, estatus: r.estatus, eventos: r.eventos.count, actualizado: Date(), fotoLocal: fotoLocal ?? previo?.fotoLocal)
        if let i = reportes.firstIndex(where: { $0.id == r.id }) { reportes[i] = nuevo } else { reportes.append(nuevo) }
        ordenar()
        guardar()
    }

    // MARK: Pendientes

    func pendiente(_ id: String) -> Pendiente? { pendientes.first { $0.id == id } }
    var porAnalizar: [Pendiente] { pendientes.filter { $0.estado == "esperando_senal" }.sorted { $0.creado < $1.creado } }

    func guardarPendiente(_ p: Pendiente) {
        if let i = pendientes.firstIndex(where: { $0.id == p.id }) { pendientes[i] = p } else { pendientes.append(p) }
        ordenar()
        guardar()
    }

    func borrarPendiente(_ id: String) {
        pendientes.removeAll { $0.id == id }
        guardar()
    }

    func borrarTodo() {
        reportes = []
        pendientes = []
        guardar()
        try? FileManager.default.removeItem(at: Self.carpeta.appendingPathComponent("fotos"))
        try? FileManager.default.removeItem(at: Self.carpeta.appendingPathComponent("catalogos.json"))
    }

    /// Guarda la foto procesada (para la cola sin señal y para verla en el detalle).
    nonisolated static func guardarFoto(_ nombre: String, _ jpeg: Data) -> String? {
        let dir = carpeta.appendingPathComponent("fotos", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let f = dir.appendingPathComponent("\(nombre).jpg")
        do {
            try jpeg.write(to: f, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
            return f.lastPathComponent
        } catch {
            return nil
        }
    }

    nonisolated static func rutaFoto(_ nombre: String) -> URL {
        carpeta.appendingPathComponent("fotos", isDirectory: true).appendingPathComponent(nombre)
    }
}
