import Foundation
import Observation
import UIKit

/// Todo lo que el vecino puede ver y EDITAR en la tarjeta "Revisa y envía".
struct Borrador {
    var foto: FotoProcesada?
    var capturadaEn: String?
    var texto = ""
    var punto: Punto?
    var enElLugar = true
    var propuesta: Propuesta?
    var incidencia: IncidenciaDto?
    var calle = ""
    var numero = "S/N"
    var entre1 = ""
    var entre2 = ""
    var colonia: ColoniaSimple?
    var coloniasSugeridas: [ColoniaSimple] = []
    var descripcion = ""
    var contacto = Contacto()
    var enviarContacto = false
    var calleEditada = false
    var idempotencia = UUID().uuidString.lowercased()
    var pendienteId: String?
    /// Fotos ilegibles o dudosas no se adjuntan.
    var usarFoto = true

    var faltante: String? {
        guard let incidencia else { return "Elige qué problema es." }
        if incidencia.canal != "siac" { return "Este problema no lo recibe el sistema del municipio." }
        if !incidencia.disponible { return "El municipio aún no habilita este tipo de reporte." }
        if punto == nil { return "Marca la ubicación en el mapa." }
        if colonia == nil { return "Elige la colonia." }
        if calle.trimmingCharacters(in: .whitespaces).isEmpty { return "Escribe la calle." }
        return nil
    }
}

enum Fase: Equatable {
    case capturando
    case procesandoFoto
    case fotoLista
    case analizando
    case revisando
    case enviando
    case enviado(Reporte)
    case guardadoSinSenal
    case error(String)

    /// Para animar el cambio de pantalla.
    var clave: String {
        switch self {
        case .capturando: "capturando"
        case .procesandoFoto: "procesando"
        case .fotoLista: "foto"
        case .analizando: "analizando"
        case .revisando, .enviando: "revisando"
        case .enviado: "enviado"
        case .guardadoSinSenal: "sinsenal"
        case .error: "error"
        }
    }

    var mensajeError: String? {
        if case .error(let m) = self { return m }
        return nil
    }
}

@MainActor
@Observable
final class ReportarModelo {
    private let c: Contenedor
    var borrador = Borrador()
    var fase: Fase = .capturando
    var colonias: [ColoniaSimple] = []
    var incidencias: [IncidenciaDto] = Incidencias.lista
    /// El GPS está buscando ahora mismo.
    var buscandoUbicacion = false
    /// El GPS terminó sin ubicación (sin permiso o sin señal): se ofrece marcar en el mapa.
    var ubicacionFallida = false
    @ObservationIgnored private var reubicar: Task<Void, Never>?

    init(c: Contenedor) { self.c = c }

    /// Empieza un reporte nuevo.
    func nuevo() {
        borrador = Borrador()
        fase = .capturando
        ubicacionFallida = false
        let ct = c.contacto()
        borrador.contacto = ct
        borrador.enviarContacto = !ct.vacio
        cargarCatalogos()
    }

    func cargarCatalogos() {
        Task {
            guard let cat = try? await c.repo.catalogos() else { return }
            colonias = cat.colonias
            if !cat.incidencias.isEmpty { incidencias = cat.incidencias }
        }
    }

    /// Pide el GPS en cuanto se abre la cámara o el modo texto (corre en paralelo).
    func buscarUbicacion() {
        // Antes: si el primer intento fallaba, nunca se volvía a buscar y la pantalla se quedaba cargando.
        guard !buscandoUbicacion else { return }
        buscandoUbicacion = true
        ubicacionFallida = false
        Task {
            let p = await c.ubicador.actual()
            buscandoUbicacion = false
            if let p {
                if borrador.enElLugar { borrador.punto = p }
            } else if borrador.punto == nil {
                ubicacionFallida = true
            }
        }
    }

    func ponerEnElLugar(_ si: Bool) {
        borrador.enElLugar = si
        if si { buscarUbicacion() }
    }

    func ponerPunto(_ lat: Double, _ lng: Double) {
        borrador.punto = Punto(lat: lat, lng: lng, precisionM: borrador.punto?.precisionM)
    }

    func ponerTexto(_ t: String) { borrador.texto = String(t.prefix(600)) }

    func procesarFoto(_ img: UIImage) {
        fase = .procesandoFoto
        Task {
            do {
                let f = try await ProcesadorFoto.procesar(img)
                borrador.foto = f
                borrador.capturadaEn = Fechas.isoAhora()
                borrador.usarFoto = true
                fase = .fotoLista
                if !f.calidad.ok { c.decir(f.calidad.mensaje) }
            } catch {
                fase = .error("No pudimos procesar la foto. Intenta de nuevo.")
            }
        }
    }

    /// Para pruebas, capturas y demo: usar una foto ya procesada.
    func ponerFoto(_ f: FotoProcesada) {
        borrador.foto = f
        borrador.capturadaEn = Fechas.isoAhora()
        fase = .fotoLista
    }

    func otraFoto() {
        borrador.foto = nil
        borrador.capturadaEn = nil
        fase = .capturando
    }

    /// "Hacerlo a mano": sin foto (o con una que no se ve), directo a la tarjeta editable.
    func aMano() {
        borrador.usarFoto = false
        fase = .revisando
        if let p = borrador.punto { reubicarAhora(p.lat, p.lng) }
    }

    /// Manda foto/texto + ubicación al puente. Sin señal: se guarda y se analiza al volver.
    func analizar() {
        let b = borrador
        guard let p = b.punto else {
            fase = .error("Aún no tenemos tu ubicación. Activa el GPS o marca el punto en el mapa.")
            return
        }
        fase = .analizando
        Task {
            let fotoB64 = b.usarFoto ? b.foto?.jpeg.base64EncodedString() : nil
            do {
                let prop = try await c.repo.clasificar(EntradaClasificar(
                    foto: fotoB64, texto: b.texto.isEmpty ? nil : b.texto, lat: p.lat, lng: p.lng, precisionM: p.precisionM,
                    enElLugar: b.enElLugar, capturadaEn: fotoB64 != nil ? b.capturadaEn : nil
                ))
                aplicarPropuesta(prop)
                fase = .revisando
                c.decir(prop.mensaje + (prop.incidencia.map { ". \($0.nombre)" } ?? ""))
            } catch is SinConexion {
                guardarSinSenal()
            } catch let e as ErrorApi {
                if e.codigo == "foto_vieja" { borrador.foto = nil }
                fase = .error(e.mensaje)
            } catch {
                fase = .error("Algo falló. Intenta de nuevo.")
            }
        }
    }

    private func aplicarPropuesta(_ prop: Propuesta) {
        let u = prop.ubicacion
        let sugeridas = u.colonias.map { ColoniaSimple(clave: $0.clave, nombre: $0.nombre) }
        var b = borrador
        b.propuesta = prop
        if let i = prop.incidencia, i.canal == "siac" { b.incidencia = i }
        b.calle = u.calle ?? b.calle
        b.numero = u.numero ?? "S/N"
        b.entre1 = u.entre1 ?? ""
        b.entre2 = u.entre2 ?? ""
        b.colonia = sugeridas.first ?? b.colonia
        b.coloniasSugeridas = sugeridas
        if b.descripcion.isEmpty { b.descripcion = b.texto }
        b.usarFoto = prop.fotoAdjunta
        b.calleEditada = false
        borrador = b
    }

    private func guardarSinSenal() {
        let b = borrador
        guard let p = b.punto else { return }
        let id = "p_" + UUID().uuidString.lowercased().prefix(12)
        let ruta = b.usarFoto ? b.foto.flatMap { Almacen.guardarFoto(id, $0.jpeg) } : nil
        c.almacen.guardarPendiente(Pendiente(
            id: id, fotoRuta: ruta, texto: b.texto.isEmpty ? nil : b.texto, lat: p.lat, lng: p.lng, precisionM: p.precisionM,
            enElLugar: b.enElLugar, capturadaEn: b.capturadaEn, creado: Date(), estado: "esperando_senal"
        ))
        SegundoPlano.programar()
        fase = .guardadoSinSenal
        c.decir("Sin señal. Tu reporte quedó guardado y lo analizamos cuando vuelva el internet.")
    }

    /// Abre un reporte que se guardó sin señal y ya fue analizado.
    func cargarPendiente(_ id: String) {
        guard let p = c.almacen.pendiente(id) else { return }
        var foto: FotoProcesada?
        if let ruta = p.fotoRuta, let d = try? Data(contentsOf: Almacen.rutaFoto(ruta)), let img = UIImage(data: d) {
            foto = FotoProcesada(jpeg: d, vista: img, rostros: 0, placas: 0, calidad: .buena)
        }
        let ct = c.contacto()
        borrador = Borrador(foto: foto, capturadaEn: p.capturadaEn, texto: p.texto ?? "", punto: Punto(lat: p.lat, lng: p.lng, precisionM: p.precisionM),
                            enElLugar: p.enElLugar, contacto: ct, enviarContacto: !ct.vacio, pendienteId: p.id)
        if let prop = p.propuesta { aplicarPropuesta(prop) }
        cargarCatalogos()
        fase = p.propuesta != nil ? .revisando : .error("Este reporte aún espera señal para analizarse.")
    }

    // MARK: Edición de la tarjeta

    func elegirIncidencia(_ i: IncidenciaDto) { borrador.incidencia = i }
    func ponerCalle(_ v: String) { borrador.calle = String(v.prefix(120)); borrador.calleEditada = true }
    func ponerNumero(_ v: String) { borrador.numero = String(v.prefix(20)) }
    func ponerEntre1(_ v: String) { borrador.entre1 = String(v.prefix(120)); borrador.calleEditada = true }
    func ponerEntre2(_ v: String) { borrador.entre2 = String(v.prefix(120)); borrador.calleEditada = true }
    func elegirColonia(_ cl: ColoniaSimple) { borrador.colonia = cl }
    func ponerDescripcion(_ v: String) { borrador.descripcion = String(v.prefix(600)) }

    /// Al mover el pin, se vuelven a calcular calle, entre calles y colonia (si no las editó a mano).
    func moverPin(_ lat: Double, _ lng: Double) {
        let actual = borrador.punto
        if let actual, abs(actual.lat - lat) < 1e-5, abs(actual.lng - lng) < 1e-5 { return }
        borrador.punto = Punto(lat: lat, lng: lng, precisionM: nil)
        if actual != nil { borrador.enElLugar = false }
        reubicar?.cancel()
        reubicar = Task {
            try? await Task.sleep(nanoseconds: 450_000_000)
            guard !Task.isCancelled else { return }
            reubicarAhora(lat, lng)
        }
    }

    private func reubicarAhora(_ lat: Double, _ lng: Double) {
        Task {
            guard let u = try? await c.repo.ubicar(lat, lng) else { return }
            let sugeridas = u.colonias.map { ColoniaSimple(clave: $0.clave, nombre: $0.nombre) }
            if borrador.calleEditada {
                if !sugeridas.isEmpty { borrador.coloniasSugeridas = sugeridas }
            } else {
                borrador.calle = u.calle ?? borrador.calle
                borrador.entre1 = u.entre1 ?? ""
                borrador.entre2 = u.entre2 ?? ""
                borrador.colonia = sugeridas.first ?? borrador.colonia
                borrador.coloniasSugeridas = sugeridas
            }
        }
    }

    var mapsUrl: String? { borrador.punto.map { ligaMaps($0.lat, $0.lng) } }

    /// Enviar al municipio. Solo se dice "enviado" cuando hay folio (o el puente lo tiene en cola).
    func enviar() {
        let b = borrador
        if let f = b.faltante {
            fase = .error(f)
            return
        }
        guard let p = b.punto, let inc = b.incidencia, let col = b.colonia else { return }
        fase = .enviando
        Task {
            if b.enviarContacto { c.guardarContacto(b.contacto) }
            let repo = c.repo
            do {
                let r = try await repo.enviar(NuevoReporte(
                    idempotencia: b.idempotencia,
                    borradorId: b.propuesta?.borradorId,
                    incidenciaId: inc.id,
                    coloniaClave: col.clave,
                    calle: b.calle.trimmingCharacters(in: .whitespaces),
                    numero: b.numero.trimmingCharacters(in: .whitespaces).isEmpty ? "S/N" : b.numero.trimmingCharacters(in: .whitespaces),
                    entre1: b.entre1.trimmingCharacters(in: .whitespaces).isEmpty ? nil : b.entre1.trimmingCharacters(in: .whitespaces),
                    entre2: b.entre2.trimmingCharacters(in: .whitespaces).isEmpty ? nil : b.entre2.trimmingCharacters(in: .whitespaces),
                    descripcion: b.descripcion.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? nil : b.descripcion.trimmingCharacters(in: .whitespacesAndNewlines),
                    lat: p.lat, lng: p.lng, precisionM: p.precisionM, enElLugar: b.enElLugar,
                    contacto: b.enviarContacto && !b.contacto.vacio ? b.contacto : nil
                ))
                let fotoLocal = b.usarFoto ? b.foto.flatMap { Almacen.guardarFoto(r.id, $0.jpeg) } : nil
                if !repo.esDemo { c.almacen.recordar(r, fotoLocal: fotoLocal) }
                if let pid = b.pendienteId { c.almacen.borrarPendiente(pid) }
                fase = .enviado(r)
                c.decir(r.folio.map { "Listo. Tu folio es \($0.map(String.init).joined(separator: " "))." } ?? r.estatusTexto)
            } catch is SinConexion {
                // La propuesta ya existe: se guarda lista para enviar cuando haya señal.
                let id = b.pendienteId ?? ("p_" + UUID().uuidString.lowercased().prefix(12))
                let ruta = b.usarFoto ? b.foto.flatMap { Almacen.guardarFoto(id, $0.jpeg) } : nil
                c.almacen.guardarPendiente(Pendiente(
                    id: id, fotoRuta: ruta, texto: b.texto.isEmpty ? nil : b.texto, lat: p.lat, lng: p.lng, precisionM: p.precisionM,
                    enElLugar: b.enElLugar, capturadaEn: b.capturadaEn, creado: Date(), estado: "listo_para_revisar", propuesta: b.propuesta
                ))
                borrador.pendienteId = id
                fase = .error("Sin conexión. Tu reporte quedó guardado en Mis reportes; envíalo cuando tengas señal.")
            } catch let e as ErrorApi {
                fase = .error(e.mensaje)
            } catch {
                fase = .error("Algo falló al enviar. Intenta de nuevo.")
            }
        }
    }

    /// "Ya hay un reporte igual aquí": sumarse en vez de crear otro.
    func sumarme(_ reporteId: String) {
        fase = .enviando
        Task {
            do {
                let r = try await c.repo.seguir(reporteId)
                if !c.repo.esDemo { c.almacen.recordar(r) }
                if let pid = borrador.pendienteId { c.almacen.borrarPendiente(pid) }
                fase = .enviado(r)
            } catch {
                fase = .error((error as? ErrorApi)?.mensaje ?? "No se pudo sumar. Intenta de nuevo.")
            }
        }
    }

    /// Después de un error, volver a la pantalla correcta.
    func cerrarError() {
        if borrador.propuesta != nil || borrador.incidencia != nil { fase = .revisando }
        else if borrador.foto != nil { fase = .fotoLista }
        else { fase = .capturando }
    }

    /// "Atrás" desde la revisión: a la foto tomada (cámara) o al texto (modo sin foto).
    func volverAtras(esTexto: Bool) {
        fase = !esTexto && borrador.foto != nil ? .fotoLista : .capturando
    }
}
