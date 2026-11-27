import Foundation

// Mismo formato que el contrato del puente (contrato/openapi.yaml) y que la app de Android
// (datos/red/Modelos.kt). Los campos con valor por defecto se aceptan aunque no vengan.

private extension KeyedDecodingContainer {
    func v<T: Decodable>(_ k: Key, _ porDefecto: T) throws -> T { try decodeIfPresent(T.self, forKey: k) ?? porDefecto }
}

struct RespuestaRegistro: Codable { let dispositivoId: String; let token: String; let expira: String }

struct AltaDispositivo: Codable {
    let llavePublica: String
    var plataforma = "ios"
    var modelo: String?
    var versionApp: String?
}

struct IncidenciaDto: Codable, Hashable, Identifiable {
    var id: String
    var nombre: String
    var grupo: String
    var canal: String = "siac"
    var areaClave: Int?
    var area: String?
    var servicioClave: Int?
    var servicio: String?
    var plazoDias: Int?
    var porConfirmar = false
    var disponible = true
}

extension IncidenciaDto {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        nombre = try c.decode(String.self, forKey: .nombre)
        grupo = try c.v(.grupo, "")
        canal = try c.v(.canal, "siac")
        areaClave = try c.decodeIfPresent(Int.self, forKey: .areaClave)
        area = try c.decodeIfPresent(String.self, forKey: .area)
        servicioClave = try c.decodeIfPresent(Int.self, forKey: .servicioClave)
        servicio = try c.decodeIfPresent(String.self, forKey: .servicio)
        plazoDias = try c.decodeIfPresent(Int.self, forKey: .plazoDias)
        porConfirmar = try c.v(.porConfirmar, false)
        disponible = try c.v(.disponible, true)
    }
}

struct ColoniaCandidata: Codable, Hashable {
    var clave: Int
    var nombre: String
    var puntaje: Double = 0
}

extension ColoniaCandidata {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        clave = try c.decode(Int.self, forKey: .clave)
        nombre = try c.decode(String.self, forKey: .nombre)
        puntaje = try c.v(.puntaje, 0)
    }
}

struct UbicacionPropuesta: Codable, Hashable {
    var lat: Double
    var lng: Double
    var precisionM: Double?
    var calle: String?
    var numero: String?
    var entre1: String?
    var entre2: String?
    var colonias: [ColoniaCandidata] = []
    var mapsUrl: String
}

extension UbicacionPropuesta {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        lat = try c.decode(Double.self, forKey: .lat)
        lng = try c.decode(Double.self, forKey: .lng)
        precisionM = try c.decodeIfPresent(Double.self, forKey: .precisionM)
        calle = try c.decodeIfPresent(String.self, forKey: .calle)
        numero = try c.decodeIfPresent(String.self, forKey: .numero)
        entre1 = try c.decodeIfPresent(String.self, forKey: .entre1)
        entre2 = try c.decodeIfPresent(String.self, forKey: .entre2)
        colonias = try c.v(.colonias, [])
        mapsUrl = try c.v(.mapsUrl, ligaMaps(lat, lng))
    }
}

struct Cercano: Codable, Hashable {
    var reporteId: String
    var folio: String?
    var distanciaM: Int
    var estatus: Int?
    var incidencia: String
}

struct InfoIa: Codable, Hashable {
    var proveedor: String
    var modelo: String
    var latenciaMs: Int = 0
    var degradada = false
    var simulada = false
}

extension InfoIa {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        proveedor = try c.v(.proveedor, "")
        modelo = try c.v(.modelo, "")
        latenciaMs = try c.v(.latenciaMs, 0)
        degradada = try c.v(.degradada, false)
        simulada = try c.v(.simulada, false)
    }
}

/// Lo que propone la IA. `tipo`: propuesta | pregunta | foto_ilegible | foto_dudosa | externo | no_incidencia
struct Propuesta: Codable, Hashable {
    var borradorId: String
    var tipo: String
    var mensaje: String
    var incidencia: IncidenciaDto?
    var alternativas: [IncidenciaDto] = []
    var confianza: Double = 0
    var urgencia = "media"
    var prioridad = "media"
    var riesgos: [String] = []
    var motivo = ""
    var resumenCuadrilla = ""
    var guia: String?
    var alertaEmergencia = false
    var requiereConfirmacion = false
    var fotoAdjunta = false
    var ubicacion: UbicacionPropuesta
    var cercanos: [Cercano] = []
    var ia: InfoIa
}

extension Propuesta {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        borradorId = try c.decode(String.self, forKey: .borradorId)
        tipo = try c.decode(String.self, forKey: .tipo)
        mensaje = try c.v(.mensaje, "")
        incidencia = try c.decodeIfPresent(IncidenciaDto.self, forKey: .incidencia)
        alternativas = try c.v(.alternativas, [])
        confianza = try c.v(.confianza, 0)
        urgencia = try c.v(.urgencia, "media")
        prioridad = try c.v(.prioridad, "media")
        riesgos = try c.v(.riesgos, [])
        motivo = try c.v(.motivo, "")
        resumenCuadrilla = try c.v(.resumenCuadrilla, "")
        guia = try c.decodeIfPresent(String.self, forKey: .guia)
        alertaEmergencia = try c.v(.alertaEmergencia, false)
        requiereConfirmacion = try c.v(.requiereConfirmacion, false)
        fotoAdjunta = try c.v(.fotoAdjunta, false)
        ubicacion = try c.decode(UbicacionPropuesta.self, forKey: .ubicacion)
        cercanos = try c.v(.cercanos, [])
        ia = try c.v(.ia, InfoIa(proveedor: "", modelo: ""))
    }
}

struct EntradaClasificar: Codable {
    var foto: String?
    var texto: String?
    var lat: Double
    var lng: Double
    var precisionM: Double?
    var enElLugar: Bool
    var capturadaEn: String?
    var diferida: Bool?
}

struct Contacto: Codable, Hashable {
    var nombre: String?
    var domicilio: String?
    var telefono: String?
    var correo: String?

    var vacio: Bool { [nombre, domicilio, telefono, correo].allSatisfy { ($0 ?? "").trimmingCharacters(in: .whitespaces).isEmpty } }
}

struct NuevoReporte: Codable {
    var idempotencia: String
    var borradorId: String?
    var incidenciaId: String
    var coloniaClave: Int
    var calle: String
    var numero: String?
    var entre1: String?
    var entre2: String?
    var descripcion: String?
    var lat: Double
    var lng: Double
    var precisionM: Double?
    var enElLugar: Bool
    var contacto: Contacto?
}

struct UbicacionReporte: Codable, Hashable {
    var lat: Double
    var lng: Double
    var calle: String?
    var numero: String?
    var entre1: String?
    var entre2: String?
    var coloniaClave: Int?
    var colonia: String?
    var mapsUrl: String
}

extension UbicacionReporte {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        lat = try c.decode(Double.self, forKey: .lat)
        lng = try c.decode(Double.self, forKey: .lng)
        calle = try c.decodeIfPresent(String.self, forKey: .calle)
        numero = try c.decodeIfPresent(String.self, forKey: .numero)
        entre1 = try c.decodeIfPresent(String.self, forKey: .entre1)
        entre2 = try c.decodeIfPresent(String.self, forKey: .entre2)
        coloniaClave = try c.decodeIfPresent(Int.self, forKey: .coloniaClave)
        colonia = try c.decodeIfPresent(String.self, forKey: .colonia)
        mapsUrl = try c.v(.mapsUrl, ligaMaps(lat, lng))
    }
}

struct Evento: Codable, Hashable {
    var origen: String
    var estatus: Int?
    var texto: String
    var observaciones: String?
    var fecha: String?
}

struct Reporte: Codable, Hashable, Identifiable {
    var id: String
    var folio: String?
    var estado: String
    var estatus: Int?
    var estatusTexto: String
    var observaciones: String?
    var incidencia: IncidenciaDto?
    var prioridad = "media"
    var plazoDias: Int?
    var venceEstimado: String?
    var vencido = false
    var ubicacion: UbicacionReporte
    var descripcion: String?
    var confianzaIa: Double?
    var soyDueno = true
    var vecinosSumados = 0
    var fotoUrl: String?
    var paginaPublica: String?
    var encuestaRespondida = false
    var creado: String?
    var actualizado: String?
    var eventos: [Evento] = []

    var cerrado: Bool { (estatus ?? 0) >= 3 }
}

extension Reporte {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        folio = try c.decodeIfPresent(String.self, forKey: .folio)
        estado = try c.v(.estado, "")
        estatus = try c.decodeIfPresent(Int.self, forKey: .estatus)
        estatusTexto = try c.v(.estatusTexto, "")
        observaciones = try c.decodeIfPresent(String.self, forKey: .observaciones)
        incidencia = try c.decodeIfPresent(IncidenciaDto.self, forKey: .incidencia)
        prioridad = try c.v(.prioridad, "media")
        plazoDias = try c.decodeIfPresent(Int.self, forKey: .plazoDias)
        venceEstimado = try c.decodeIfPresent(String.self, forKey: .venceEstimado)
        vencido = try c.v(.vencido, false)
        ubicacion = try c.decode(UbicacionReporte.self, forKey: .ubicacion)
        descripcion = try c.decodeIfPresent(String.self, forKey: .descripcion)
        confianzaIa = try c.decodeIfPresent(Double.self, forKey: .confianzaIa)
        soyDueno = try c.v(.soyDueno, true)
        vecinosSumados = try c.v(.vecinosSumados, 0)
        fotoUrl = try c.decodeIfPresent(String.self, forKey: .fotoUrl)
        paginaPublica = try c.decodeIfPresent(String.self, forKey: .paginaPublica)
        encuestaRespondida = try c.v(.encuestaRespondida, false)
        creado = try c.decodeIfPresent(String.self, forKey: .creado)
        actualizado = try c.decodeIfPresent(String.self, forKey: .actualizado)
        eventos = try c.v(.eventos, [])
    }
}

struct ListaReportes: Codable { let reportes: [Reporte] }

struct ColoniaSimple: Codable, Hashable, Identifiable {
    var clave: Int
    var nombre: String
    var id: Int { clave }
}

struct Catalogos: Codable {
    let version: String
    let incidencias: [IncidenciaDto]
    let colonias: [ColoniaSimple]
}

struct Ubicado: Codable {
    var lat: Double
    var lng: Double
    var calle: String?
    var numero: String?
    var entre1: String?
    var entre2: String?
    var colonias: [ColoniaCandidata] = []
    var distanciaCalleM: Int?
    var mapsUrl: String
}

extension Ubicado {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        lat = try c.decode(Double.self, forKey: .lat)
        lng = try c.decode(Double.self, forKey: .lng)
        calle = try c.decodeIfPresent(String.self, forKey: .calle)
        numero = try c.decodeIfPresent(String.self, forKey: .numero)
        entre1 = try c.decodeIfPresent(String.self, forKey: .entre1)
        entre2 = try c.decodeIfPresent(String.self, forKey: .entre2)
        colonias = try c.v(.colonias, [])
        distanciaCalleM = try c.decodeIfPresent(Int.self, forKey: .distanciaCalleM)
        mapsUrl = try c.v(.mapsUrl, ligaMaps(lat, lng))
    }
}

struct ResultadoBusqueda: Codable, Hashable { let nombre: String; let tipo: String; let lat: Double; let lng: Double }
struct ListaBusqueda: Codable { let resultados: [ResultadoBusqueda] }

struct CercanoMapa: Codable, Hashable, Identifiable {
    var reporteId: String
    var folio: String?
    var incidencia: IncidenciaDto?
    var estatus: Int?
    var distanciaM: Int
    var lat: Double
    var lng: Double
    var creado: String
    var loSigo = false
    var id: String { reporteId }
}

extension CercanoMapa {
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        reporteId = try c.decode(String.self, forKey: .reporteId)
        folio = try c.decodeIfPresent(String.self, forKey: .folio)
        incidencia = try c.decodeIfPresent(IncidenciaDto.self, forKey: .incidencia)
        estatus = try c.decodeIfPresent(Int.self, forKey: .estatus)
        distanciaM = try c.v(.distanciaM, 0)
        lat = try c.decode(Double.self, forKey: .lat)
        lng = try c.decode(Double.self, forKey: .lng)
        creado = try c.v(.creado, "")
        loSigo = try c.v(.loSigo, false)
    }
}

struct ListaCercanos: Codable { let cercanos: [CercanoMapa] }
struct Encuesta: Codable { let rapidez: String; let calidad: String; let atencion: String }
struct DetalleError: Codable { let codigo: String; let mensaje: String }
struct CuerpoError: Codable { let error: DetalleError }
