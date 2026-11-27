import Foundation
import Observation

struct ResumenInicio: Equatable {
    var abiertos = 0
    var resueltos = 0
    var sinSenal = 0
    var listos = 0
    var demo = false
}

/// Mis reportes, detalle, cerca de ti y encuesta (port de SeguimientoViewModel).
@MainActor
@Observable
final class SeguimientoModelo {
    private let c: Contenedor
    private var demoLista: [Reporte] = []
    var cargando = false
    var aviso: String?
    var detalle: Reporte?
    var cercanos: [CercanoMapa]?

    init(c: Contenedor) { self.c = c }

    var reportes: [Reporte] { c.modoDemo ? demoLista : c.almacen.reportes.map(\.reporte) }
    var pendientes: [Pendiente] { c.almacen.pendientes }

    var fotosLocales: [String: String] {
        var m: [String: String] = [:]
        for r in c.almacen.reportes { if let f = r.fotoLocal { m[r.id] = f } }
        return m
    }

    var resumen: ResumenInicio {
        let r = reportes
        let p = pendientes
        return ResumenInicio(
            abiertos: r.filter { ($0.estatus ?? 1) < 3 }.count,
            resueltos: r.filter { ($0.estatus ?? 0) >= 3 }.count,
            sinSenal: p.filter { $0.estado == "esperando_senal" }.count,
            listos: p.filter { $0.estado == "listo_para_revisar" }.count,
            demo: c.modoDemo
        )
    }

    func refrescar() async {
        cargando = true
        defer { cargando = false }
        let repo = c.repo
        do {
            let lista = try await repo.misReportes()
            if repo.esDemo { demoLista = lista } else { lista.forEach { c.almacen.recordar($0) } }
            aviso = nil
        } catch is SinConexion {
            aviso = "Sin conexión: te mostramos lo último que guardamos."
        } catch let e as ErrorApi {
            aviso = e.mensaje
        } catch {
            aviso = "No pudimos actualizar tus reportes."
        }
    }

    func abrir(_ id: String) async {
        detalle = reportes.first { $0.id == id } ?? c.almacen.uno(id)?.reporte
        let repo = c.repo
        do {
            let r = try await repo.reporte(id)
            if !repo.esDemo { c.almacen.recordar(r) }
            detalle = r
            aviso = nil
        } catch is SinConexion {
            aviso = "Sin conexión: este es el último estado que guardamos."
        } catch {
            if detalle == nil { aviso = (error as? ErrorApi)?.mensaje ?? "No pudimos cargar el reporte." }
        }
    }

    func responderEncuesta(_ id: String, _ e: Encuesta) async -> Bool {
        do {
            try await c.repo.encuesta(id, e)
            detalle?.encuestaRespondida = true
            if let i = demoLista.firstIndex(where: { $0.id == id }) { demoLista[i].encuestaRespondida = true }
            return true
        } catch {
            aviso = (error as? ErrorApi)?.mensaje ?? "No se pudo enviar la encuesta. Intenta de nuevo."
            return false
        }
    }

    func buscarCercanos() async {
        cercanos = nil
        let p = await c.ubicador.actual() ?? centroCelaya
        do {
            cercanos = try await c.repo.cercanos(p.lat, p.lng)
        } catch {
            aviso = (error as? ErrorApi)?.mensaje ?? "Sin conexión."
            cercanos = []
        }
    }

    func sumarme(_ id: String) async {
        let repo = c.repo
        do {
            let r = try await repo.seguir(id)
            if !repo.esDemo { c.almacen.recordar(r) }
            cercanos = cercanos?.map { var x = $0; if x.reporteId == id { x.loSigo = true }; return x }
            aviso = "Listo: te avisaremos de ese reporte."
        } catch {
            aviso = (error as? ErrorApi)?.mensaje ?? "No se pudo. Intenta de nuevo."
        }
    }

    func descartarPendiente(_ id: String) { c.almacen.borrarPendiente(id) }

    /// Para las capturas: lista de ejemplo sin servidor.
    func ponerLista(_ l: [Reporte]) { demoLista = l }
}
