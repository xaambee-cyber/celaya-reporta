import CryptoKit
import SwiftUI
import XCTest
@testable import CelayaReporta

/// Las mismas reglas que prueba Android (LogicaTest.kt): si una cambia aquí y no allá, falla.
final class LogicaTests: XCTestCase {
    func testFotoOscuraSeDetecta() {
        let r = CalidadFoto.evaluar([UInt8](repeating: 10, count: 64 * 64), ancho: 64, alto: 64)
        XCTAssertEqual(r.problema, .oscura)
    }

    func testFotoPlanaEsBorrosaYConDetalleEsNitida() {
        let plana = CalidadFoto.evaluar([UInt8](repeating: 128, count: 64 * 64), ancho: 64, alto: 64)
        XCTAssertEqual(plana.problema, .borrosa)
        var tablero = [UInt8](repeating: 0, count: 64 * 64)
        for y in 0..<64 { for x in 0..<64 { tablero[y * 64 + x] = (x / 4 + y / 4) % 2 == 0 ? 40 : 220 } }
        XCTAssertTrue(CalidadFoto.evaluar(tablero, ancho: 64, alto: 64).ok)
    }

    func testPlacas() {
        XCTAssertTrue(Placas.pareceplaca("GTO-123-A"))
        XCTAssertTrue(Placas.pareceplaca("ABC 1234"))
        XCTAssertFalse(Placas.pareceplaca("ALTO"))
        XCTAssertFalse(Placas.pareceplaca("12345"))
    }

    func testEtiquetaDePrivacidadConcuerda() {
        XCTAssertEqual(etiquetaPrivacidad(1, 0), "1 rostro difuminado")
        XCTAssertEqual(etiquetaPrivacidad(2, 0), "2 rostros difuminados")
        XCTAssertEqual(etiquetaPrivacidad(0, 1), "1 placa difuminada")
        XCTAssertEqual(etiquetaPrivacidad(0, 3), "3 placas difuminadas")
        XCTAssertEqual(etiquetaPrivacidad(1, 1), "1 rostro y 1 placa difuminados")
        XCTAssertEqual(etiquetaPrivacidad(0, 0), "Revisada: sin rostros ni placas")
    }

    /// El texto canónico es el MISMO que firma Android y verifica el puente (src/seguridad/firma.ts).
    func testTextoCanonico() {
        let t = Canonico.texto(metodo: "post", ruta: "/v1/reportes", fecha: "2026-11-27T10:00:00.000Z", cuerpo: "")
        XCTAssertEqual(t, "POST\n/v1/reportes\n2026-11-27T10:00:00.000Z\ne3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
    }

    func testFirmaDerSeVerificaConLaLlavePublicaSpki() throws {
        let f = FirmadorMemoria()
        let datos = Data("GET\n/v1/reportes\n2026-11-27T10:00:00.000Z\nabc".utf8)
        let firma = try f.firmar(datos)
        let pub = try P256.Signing.PublicKey(derRepresentation: Data(base64Encoded: f.llavePublica)!)
        let sig = try P256.Signing.ECDSASignature(derRepresentation: Data(base64Encoded: firma)!)
        XCTAssertTrue(pub.isValidSignature(sig, for: datos))
        // SPKI de P-256: 91 bytes (el puente rechaza tamaños fuera de 60–200).
        XCTAssertEqual(Data(base64Encoded: f.llavePublica)!.count, 91)
    }

    func testDomicilioYTelefono() {
        XCTAssertEqual(domicilio("Portal Independencia", "Calle Hidalgo", "Calle Manuel Doblado", "ZONA CENTRO"),
                       "Portal Independencia, entre Calle Hidalgo y Calle Manuel Doblado, Col. Zona Centro")
        XCTAssertEqual(domicilio("Av. Juárez", "Allende", nil, nil), "Av. Juárez, esq. Allende")
        XCTAssertEqual(telefono10("+52 1 461 123 4567"), "4611234567")
        XCTAssertEqual(telefono10("123"), "")
    }

    func testPlazoYHaceCuanto() {
        let ahora = Date()
        let hace30h = Fechas.iso(ahora.addingTimeInterval(-30 * 3600))
        let a = avancePlazo(hace30h, 5, ahora: ahora)
        XCTAssertEqual(a?.dia, 2)
        XCTAssertEqual(a?.vencido, false)
        XCTAssertEqual(haceCuanto(hace30h, ahora: ahora), "ayer")
        XCTAssertEqual(textoPlazo(1), "Se atiende en ~1 día")
    }

    func testFechasConMicrosegundos() {
        XCTAssertNotNil(Fechas.leer("2026-11-26T20:58:19.894Z"))
        XCTAssertNotNil(Fechas.leer("2026-11-26T20:58:19Z"))
        XCTAssertNotNil(Fechas.leer("2026-11-26T20:58:19.123456Z"))
        XCTAssertNil(Fechas.leer("ayer"))
    }

    /// Un reporte al que le faltan campos opcionales se lee con sus valores por defecto.
    func testReporteSinCamposOpcionales() throws {
        let json = #"{"id":"r1","estado":"enviado","estatusTexto":"Recibido","ubicacion":{"lat":20.5,"lng":-100.8,"mapsUrl":"x"}}"#
        let r = try JSONDecoder().decode(Reporte.self, from: Data(json.utf8))
        XCTAssertEqual(r.vecinosSumados, 0)
        XCTAssertTrue(r.soyDueno)
        XCTAssertEqual(r.eventos.count, 0)
        XCTAssertFalse(r.cerrado)
    }

    /// El lector de SVG dibuja el logo oficial completo (mismo tamaño que el viewBox del municipio).
    func testLogoOficialSeLeeCompleto() {
        var caja = CGRect.null
        for p in LogoCelaya.piezas { caja = caja.union(Path(svg: p.trazo).boundingRect) }
        XCTAssertLessThan(caja.minX, 10)
        XCTAssertEqual(caja.maxX, LogoCelaya.ancho, accuracy: 12)
        XCTAssertLessThanOrEqual(caja.maxY, LogoCelaya.alto + 1)
        XCTAssertFalse(MapaCentro.trazo.isEmpty)
    }

    func testDemoClasificaPorPalabras() async throws {
        let demo = RepositorioDemo(retrasoMs: 0)
        let p = try await demo.clasificar(EntradaClasificar(texto: "hay una fuga de agua", lat: 20.5, lng: -100.8, enElLugar: true))
        XCTAssertEqual(p.tipo, "externo")
        XCTAssertEqual(p.guia, "jumapa")
        let q = try await demo.clasificar(EntradaClasificar(texto: "lámpara apagada", lat: 20.5, lng: -100.8, enElLugar: true))
        XCTAssertEqual(q.incidencia?.id, "lampara_apagada")
    }
}
