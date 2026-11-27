import BackgroundTasks
import Foundation
import UserNotifications

/// Sin cuenta de pago de Apple no hay push, así que las dos apps usan el mismo método:
/// revisar en segundo plano y lanzar AVISOS LOCALES (igual que Android con WorkManager).
enum Avisos {
    static func pedirPermiso() async {
        _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])
    }

    static func mostrar(id: String, titulo: String, texto: String, reporteId: String? = nil, pendienteId: String? = nil) {
        let c = UNMutableNotificationContent()
        c.title = titulo
        c.body = texto
        c.sound = .default
        var info: [String: String] = [:]
        if let reporteId { info["reporteId"] = reporteId }
        if let pendienteId { info["pendienteId"] = pendienteId }
        c.userInfo = info
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: id, content: c, trigger: nil))
    }
}

enum SegundoPlano {
    static let tarea = "mx.celayareporta.app.sincronizar"

    /// Se registra al arrancar (antes de que termine de abrir la app).
    static func registrar(_ c: @escaping @MainActor () -> Contenedor?) {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: tarea, using: nil) { t in
            programar()
            let trabajo = Task { @MainActor in
                if let cont = c() {
                    await analizarPendientes(cont)
                    await sincronizar(cont)
                }
                t.setTaskCompleted(success: true)
            }
            t.expirationHandler = { trabajo.cancel() }
        }
    }

    /// Pide a iOS que vuelva a revisar en ~15 min (iOS decide el momento exacto).
    static func programar() {
        let p = BGAppRefreshTaskRequest(identifier: tarea)
        p.earliestBeginDate = Date(timeIntervalSinceNow: 15 * 60)
        try? BGTaskScheduler.shared.submit(p)
    }

    /// ¿Cambió el estatus de algún reporte mío? Si sí, aviso local.
    @MainActor
    static func sincronizar(_ c: Contenedor) async {
        guard !c.repo.esDemo else { return }
        guard let lista = try? await c.repo.misReportes() else { return }
        for r in lista {
            let antes = c.almacen.uno(r.id)
            let cambio = antes != nil && (antes!.estatus != r.estatus || antes!.eventos < r.eventos.count)
            c.almacen.recordar(r)
            if cambio {
                let que = r.incidencia?.nombre ?? "Tu reporte"
                let obs = r.observaciones.flatMap { $0.isEmpty ? nil : " La cuadrilla escribió: \"\($0)\"." } ?? ""
                Avisos.mostrar(id: "r_\(r.id)_\(r.eventos.count)", titulo: "\(que): \(r.estatusTexto)", texto: "Folio \(r.folio ?? "—").\(obs)", reporteId: r.id)
            }
        }
    }

    /// Reportes guardados SIN SEÑAL: al volver el internet, la IA los analiza y se avisa.
    @MainActor
    static func analizarPendientes(_ c: Contenedor) async {
        for p in c.almacen.porAnalizar {
            let foto = p.fotoRuta.flatMap { try? Data(contentsOf: Almacen.rutaFoto($0)) }
            do {
                let prop = try await c.repo.clasificar(EntradaClasificar(
                    foto: foto?.base64EncodedString(), texto: p.texto, lat: p.lat, lng: p.lng, precisionM: p.precisionM,
                    enElLugar: p.enElLugar, capturadaEn: p.capturadaEn, diferida: true
                ))
                var n = p
                n.estado = "listo_para_revisar"
                n.propuesta = prop
                c.almacen.guardarPendiente(n)
                Avisos.mostrar(id: "p_\(p.id)", titulo: "Tu reporte está listo para revisar", texto: "Volvió la señal y ya lo analizamos. Revísalo y envíalo.", pendienteId: p.id)
            } catch is SinConexion {
                return
            } catch let e as ErrorApi {
                var n = p
                n.estado = "error"
                n.error = e.mensaje
                c.almacen.guardarPendiente(n)
            } catch {
                return
            }
        }
    }
}
