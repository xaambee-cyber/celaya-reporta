import Foundation

/// Todo lo que la app le pide al puente. Hay una versión real y una de demostración.
protocol Repositorio: AnyObject {
    var esDemo: Bool { get }
    func clasificar(_ e: EntradaClasificar) async throws -> Propuesta
    func enviar(_ r: NuevoReporte) async throws -> Reporte
    func misReportes() async throws -> [Reporte]
    func reporte(_ id: String) async throws -> Reporte
    func seguir(_ id: String) async throws -> Reporte
    func encuesta(_ id: String, _ e: Encuesta) async throws
    func catalogos() async throws -> Catalogos
    func ubicar(_ lat: Double, _ lng: Double) async throws -> Ubicado
    func buscar(_ q: String) async throws -> [ResultadoBusqueda]
    func cercanos(_ lat: Double, _ lng: Double) async throws -> [CercanoMapa]
    func borrarMisDatos() async throws
}

final class RepositorioRemoto: Repositorio {
    let esDemo = false
    private let api: ApiCliente
    private var catalogosMemoria: Catalogos?

    init(api: ApiCliente) { self.api = api }

    private static var archivoCatalogos: URL { Almacen.carpeta.appendingPathComponent("catalogos.json") }

    func clasificar(_ e: EntradaClasificar) async throws -> Propuesta { try await api.post("/v1/clasificar", e, Propuesta.self) }
    func enviar(_ r: NuevoReporte) async throws -> Reporte { try await api.post("/v1/reportes", r, Reporte.self) }
    func misReportes() async throws -> [Reporte] { try await api.get("/v1/reportes", ListaReportes.self).reportes }
    func reporte(_ id: String) async throws -> Reporte { try await api.get("/v1/reportes/\(codificarParaUrl(id))", Reporte.self) }
    func seguir(_ id: String) async throws -> Reporte { try await api.postVacio("/v1/reportes/\(codificarParaUrl(id))/seguir", Reporte.self) }
    func encuesta(_ id: String, _ e: Encuesta) async throws { try await api.postSinRespuesta("/v1/reportes/\(codificarParaUrl(id))/encuesta", e) }

    /// Catálogos: memoria → servidor → copia guardada (para elegir colonia sin internet).
    func catalogos() async throws -> Catalogos {
        if let catalogosMemoria { return catalogosMemoria }
        do {
            let c = try await api.get("/v1/catalogos", Catalogos.self)
            catalogosMemoria = c
            try? JSONEncoder().encode(c).write(to: Self.archivoCatalogos, options: .atomic)
            return c
        } catch {
            if let d = try? Data(contentsOf: Self.archivoCatalogos), let c = try? JSONDecoder().decode(Catalogos.self, from: d) {
                catalogosMemoria = c
                return c
            }
            throw error
        }
    }

    func ubicar(_ lat: Double, _ lng: Double) async throws -> Ubicado { try await api.get("/v1/geo/ubicar?lat=\(lat)&lng=\(lng)", Ubicado.self) }
    func buscar(_ q: String) async throws -> [ResultadoBusqueda] { try await api.get("/v1/geo/buscar?q=\(codificarParaUrl(q))", ListaBusqueda.self).resultados }
    func cercanos(_ lat: Double, _ lng: Double) async throws -> [CercanoMapa] { try await api.get("/v1/cercanos?lat=\(lat)&lng=\(lng)", ListaCercanos.self).cercanos }

    func borrarMisDatos() async throws {
        try await api.delete("/v1/dispositivos/yo")
        await api.olvidarSesion()
    }
}

/// Modo demostración: la app completa SIN servidor (para presentar sin internet y para las
/// capturas). Clasifica por palabras, como la IA simulada del puente, y los reportes avanzan
/// solos: Recibido → En proceso (1 min) → Resuelto (3 min). Igual que Android.
final class RepositorioDemo: Repositorio {
    let esDemo = true
    private let retraso: UInt64
    private var reportes: [(Reporte, Date)] = []
    private var folio = 49300

    init(retrasoMs: UInt64 = 600) { retraso = retrasoMs }

    let colonias: [ColoniaSimple] = [
        .init(clave: 2, nombre: "ZONA CENTRO"), .init(clave: 3, nombre: "ALAMEDA"), .init(clave: 47, nombre: "10 DE ABRIL"),
        .init(clave: 26, nombre: "CD. INDUSTRIAL CELAYA"), .init(clave: 103, nombre: "ARBOLEDAS"), .init(clave: 131, nombre: "ALAMOS"),
        .init(clave: 42, nombre: "ALFREDO V. BONFIL"), .init(clave: 65, nombre: "AMERICAS DEL BAJIO"), .init(clave: 216, nombre: "ALAMO COUNTRY CLUB"),
        .init(clave: 75, nombre: "1RA. FRACCION DE CRESPO"), .init(clave: 24, nombre: "AMPLIACION EMILIANO ZAPATA"), .init(clave: 152, nombre: "ARBOLEDA DEL PEDREGAL"),
    ]

    private let reglas: [(String, String)] = [
        ("fuga|sin agua|drenaje|coladera", "agua_fuga_o_falta"),
        ("incendio|fuego|herid|chispa|gas", "emergencia"),
        ("se fue la luz|transformador", "sin_luz_domicilio"),
        ("lámpara|lampara|luminaria|oscur", "lampara_apagada"),
        ("bache|hoyo|hundi", "bache"),
        ("árbol|arbol|rama", "arbol_riesgo"),
        ("no pas[oó].*(cami[oó]n|basura)", "no_paso_camion"),
        ("basura|escombro|cascajo", "basura_via_publica"),
        ("perro|gato|animal", "animal_muerto"),
    ]

    private func esperar() async { try? await Task.sleep(nanoseconds: retraso * 1_000_000) }

    func clasificar(_ e: EntradaClasificar) async throws -> Propuesta {
        await esperar()
        let texto = e.texto ?? ""
        let id = reglas.first { texto.range(of: $0.0, options: [.regularExpression, .caseInsensitive]) != nil }?.1
        let inc = Incidencias.porId(id)
        let externo = inc != nil && inc!.canal != "siac"
        let tipo = externo ? "externo" : (inc != nil ? "propuesta" : "pregunta")
        let ub = ubicarLocal(e.lat, e.lng)
        let mensaje: String
        switch tipo {
        case "propuesta": mensaje = "Listo. Revisa y envía."
        case "externo":
            switch inc?.canal {
            case "jumapa": mensaje = "Esto lo atiende JUMAPA (agua y drenaje). Te mostramos cómo reportarlo."
            case "cfe": mensaje = "La luz de tu casa la atiende CFE. Te mostramos cómo reportarlo."
            default: mensaje = "Si hay riesgo para alguien, llama al 911 ahora."
            }
        default: mensaje = "¿Cuál de estas es?"
        }
        let guia: String?
        switch inc?.canal {
        case "jumapa": guia = "jumapa"
        case "cfe": guia = "cfe"
        case "emergencia": guia = "911"
        default: guia = nil
        }
        return Propuesta(
            borradorId: "b_demo_\(UUID().uuidString)",
            tipo: tipo,
            mensaje: mensaje,
            incidencia: tipo == "pregunta" ? nil : inc,
            alternativas: tipo == "pregunta" ? ["lampara_apagada", "bache", "basura_via_publica"].compactMap { Incidencias.porId($0) } : [],
            confianza: inc != nil ? 0.94 : 0.5,
            urgencia: "media",
            prioridad: id == "arbol_riesgo" ? "alta" : "media",
            riesgos: id == "lampara_apagada" ? ["de_noche_sin_luz"] : [],
            motivo: inc != nil ? "Poste con la lámpara apagada en una calle sin otra luz" : "No se distingue el problema",
            resumenCuadrilla: inc?.nombre ?? "Reporte ciudadano",
            guia: guia,
            alertaEmergencia: id == "emergencia",
            requiereConfirmacion: tipo != "propuesta",
            fotoAdjunta: e.foto != nil,
            ubicacion: UbicacionPropuesta(lat: e.lat, lng: e.lng, precisionM: e.precisionM, calle: ub.calle, numero: "S/N", entre1: ub.entre1, entre2: ub.entre2, colonias: ub.colonias, mapsUrl: ligaMaps(e.lat, e.lng)),
            cercanos: [],
            ia: InfoIa(proveedor: "demo", modelo: "palabras-clave", latenciaMs: Int(retraso), degradada: false, simulada: true)
        )
    }

    func enviar(_ r: NuevoReporte) async throws -> Reporte {
        await esperar()
        let inc = Incidencias.porId(r.incidenciaId)
        let ahora = Fechas.isoAhora()
        let f = String(folio)
        folio += 1
        let rep = Reporte(
            id: "r_demo_\(UUID().uuidString)", folio: f, estado: "enviado", estatus: 1, estatusTexto: "Recibido",
            incidencia: inc, prioridad: "media", plazoDias: inc?.plazoDias,
            ubicacion: UbicacionReporte(lat: r.lat, lng: r.lng, calle: r.calle, numero: r.numero, entre1: r.entre1, entre2: r.entre2,
                                        coloniaClave: r.coloniaClave, colonia: colonias.first { $0.clave == r.coloniaClave }?.nombre, mapsUrl: ligaMaps(r.lat, r.lng)),
            descripcion: r.descripcion, creado: ahora, actualizado: ahora,
            eventos: [Evento(origen: "app", texto: "Enviado desde la app", fecha: ahora), Evento(origen: "siac", estatus: 1, texto: "Recibido por el municipio · folio \(f)", fecha: ahora)]
        )
        reportes.append((rep, Date()))
        return rep
    }

    private func avanzar(_ r: Reporte, _ t: Date) -> Reporte {
        let edad = Date().timeIntervalSince(t)
        var eventos = r.eventos.filter { $0.origen != "siac" || $0.estatus == 1 }
        var estatus = 1
        if edad > 60 {
            estatus = 2
            eventos.append(Evento(origen: "siac", estatus: 2, texto: "En proceso", observaciones: "CUADRILLA ASIGNADA", fecha: Fechas.iso(t.addingTimeInterval(60))))
        }
        if edad > 180 {
            estatus = 3
            eventos.append(Evento(origen: "siac", estatus: 3, texto: "Resuelto", observaciones: "SE ATENDIÓ EL REPORTE", fecha: Fechas.iso(t.addingTimeInterval(180))))
        }
        var n = r
        n.estatus = estatus
        n.estatusTexto = ["", "Recibido", "En proceso", "Resuelto"][estatus]
        n.eventos = eventos
        n.observaciones = eventos.last?.observaciones
        return n
    }

    func misReportes() async throws -> [Reporte] { reportes.reversed().map { avanzar($0.0, $0.1) } }

    func reporte(_ id: String) async throws -> Reporte {
        guard let par = reportes.first(where: { $0.0.id == id }) else { throw ErrorApi(codigo: "no_existe", mensaje: "No encontramos ese reporte.", http: 404) }
        return avanzar(par.0, par.1)
    }

    func seguir(_ id: String) async throws -> Reporte {
        if let r = try? await reporte(id) {
            var n = r
            n.vecinosSumados = 1
            return n
        }
        // Reporte de un vecino (el de "Cerca de ti"): se suma y se sigue aquí.
        let ahora = Fechas.isoAhora()
        let rep = Reporte(id: id, folio: "49288", estado: "enviado", estatus: 2, estatusTexto: "En proceso", incidencia: Incidencias.porId("bache"),
                          ubicacion: UbicacionReporte(lat: centroCelaya.lat, lng: centroCelaya.lng, calle: "Portal Independencia", mapsUrl: ligaMaps(centroCelaya.lat, centroCelaya.lng)),
                          soyDueno: false, vecinosSumados: 1, creado: ahora, eventos: [Evento(origen: "app", texto: "Te sumaste al reporte", fecha: ahora)])
        reportes.append((rep, Date().addingTimeInterval(-90)))
        return rep
    }

    func encuesta(_ id: String, _ e: Encuesta) async throws {
        if let i = reportes.firstIndex(where: { $0.0.id == id }) { reportes[i].0.encuestaRespondida = true }
    }

    func catalogos() async throws -> Catalogos { Catalogos(version: "demo", incidencias: Incidencias.lista, colonias: colonias) }

    private func ubicarLocal(_ lat: Double, _ lng: Double) -> Ubicado {
        Ubicado(lat: lat, lng: lng, calle: "Portal Independencia", numero: "S/N", entre1: "Calle Hidalgo", entre2: "Calle Manuel Doblado",
                colonias: [ColoniaCandidata(clave: 2, nombre: "ZONA CENTRO", puntaje: 0.93), ColoniaCandidata(clave: 3, nombre: "ALAMEDA", puntaje: 0.79),
                           ColoniaCandidata(clave: 47, nombre: "10 DE ABRIL", puntaje: 0.6)],
                distanciaCalleM: 6, mapsUrl: ligaMaps(lat, lng))
    }

    func ubicar(_ lat: Double, _ lng: Double) async throws -> Ubicado { ubicarLocal(lat, lng) }

    func buscar(_ q: String) async throws -> [ResultadoBusqueda] {
        [ResultadoBusqueda(nombre: "Avenida Irrigación", tipo: "calle", lat: 20.5405, lng: -100.8165),
         ResultadoBusqueda(nombre: "Eje Manuel J. Clouthier", tipo: "calle", lat: 20.5301, lng: -100.7902)]
            .filter { $0.nombre.range(of: q, options: [.caseInsensitive, .diacriticInsensitive]) != nil }
    }

    func cercanos(_ lat: Double, _ lng: Double) async throws -> [CercanoMapa] {
        [CercanoMapa(reporteId: "r_demo_vecino", folio: "49288", incidencia: Incidencias.porId("bache"), estatus: 2, distanciaM: 120, lat: lat + 0.001, lng: lng,
                     creado: Fechas.iso(Date().addingTimeInterval(-86_400))),
         CercanoMapa(reporteId: "r_demo_vecino2", folio: "49291", incidencia: Incidencias.porId("lampara_apagada"), estatus: 1, distanciaM: 260, lat: lat, lng: lng + 0.002,
                     creado: Fechas.iso(Date().addingTimeInterval(-7_200)))]
    }

    func borrarMisDatos() async throws { reportes.removeAll() }

    /// Para las capturas: un reporte ya avanzado.
    func sembrar(_ r: Reporte, haceSegundos: Double) { reportes.append((r, Date().addingTimeInterval(-haceSegundos))) }
}
