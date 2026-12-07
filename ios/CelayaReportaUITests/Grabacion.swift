import XCTest

/// Recorridos para el VIDEO demostrativo. No son pruebas de lógica: manejan la app como una
/// persona (con pausas para que se lea) mientras el simulador graba la pantalla
/// (.github/workflows/grabar-ios.yml). Usan el servidor oficial; los envíos al SIAC van marcados
/// como "PRUEBA TECNICA - NO ATENDER".
final class Grabacion: XCTestCase {
    let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = true
    }

    private func pausa(_ s: Double) { Thread.sleep(forTimeInterval: s) }

    private func boton(_ texto: String) -> XCUIElement {
        let b = app.buttons.matching(NSPredicate(format: "label CONTAINS[c] %@", texto)).firstMatch
        if b.exists { return b }
        return app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS[c] %@", texto)).firstMatch
    }

    private func tocar(_ texto: String, espera: Double = 20) {
        let b = boton(texto)
        XCTAssertTrue(b.waitForExistence(timeout: espera), "no apareció \(texto)")
        b.tap()
    }

    /// Primera vez: bienvenida y guía de botones, fuera de cuadro.
    private func pasarBienvenida() {
        for _ in 0..<12 {
            if app.buttons["Saltar"].exists { app.buttons["Saltar"].tap(); pausa(1); continue }
            if app.buttons["Saltar guía"].exists { app.buttons["Saltar guía"].tap(); pausa(1); continue }
            if app.buttons["¡Entendido!"].exists { app.buttons["¡Entendido!"].tap(); pausa(1); continue }
            if boton("Escribir o dictar").exists { pausa(1.5); if !app.buttons["Saltar guía"].exists { return } }
            pausa(1)
        }
    }

    private func escribir(_ texto: String) {
        let campo = app.textViews.firstMatch.exists ? app.textViews.firstMatch : app.textFields.firstMatch
        XCTAssertTrue(campo.waitForExistence(timeout: 10))
        campo.tap()
        pausa(0.6)
        for ch in texto { campo.typeText(String(ch)); pausa(0.045) }
    }

    /// Prepara la app (bienvenida vista) sin grabar.
    func test0Preparar() {
        app.launch()
        pausa(4)
        pasarBienvenida()
        pausa(1)
    }

    /// Escena 4: sin foto, en iPhone. Texto con faltas, como lo escribe un vecino.
    func test1Texto() {
        app.launch()
        pausa(3.5)
        pasarBienvenida()
        tocar("Escribir o dictar")
        pausa(1.2)
        escribir("no a pasado el camion de la basura en mi calle desde el martes")
        pausa(0.8)
        if app.keyboards.firstMatch.exists { app.swipeDown() }
        pausa(0.8)
        tocar("Analizar y continuar")
        XCTAssertTrue(boton("Enviar reporte").waitForExistence(timeout: 60))
        pausa(4)
        app.swipeUp(velocity: .slow)
        pausa(3)
    }

    /// Escena 7: otro vecino reporta lo mismo en el mismo lugar y se suma al folio.
    func test2Sumarse() {
        app.launch()
        pausa(3.5)
        pasarBienvenida()
        tocar("Escribir o dictar")
        pausa(1.2)
        escribir("la lampara de la calle no prende")
        pausa(0.8)
        if app.keyboards.firstMatch.exists { app.swipeDown() }
        pausa(0.8)
        tocar("Analizar y continuar")
        let sumar = boton("Sumarme a ese reporte")
        if sumar.waitForExistence(timeout: 60) {
            pausa(3)
            sumar.tap()
            pausa(5)
        } else {
            pausa(4)
        }
    }
}
