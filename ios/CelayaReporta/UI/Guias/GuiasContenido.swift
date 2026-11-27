import Foundation

struct Enlace: Hashable { let texto: String; let url: String }
struct Telefono: Hashable { let texto: String; let numero: String; var nota: String? = nil }

struct Seccion: Hashable {
    let titulo: String
    var puntos: [String] = []
    var telefonos: [Telefono] = []
    var enlaces: [Enlace] = []
}

struct Guia: Identifiable, Hashable {
    let id: String
    let titulo: String
    let resumen: String
    let principal: Telefono?
    let secciones: [Seccion]
    let fuente: String
}

/// Mismo contenido verificado que Android (ui/guias/GuiasContenido.kt).
enum Guias {
    static let emergencias = Guia(
        id: "911",
        titulo: "Emergencias · 911",
        resumen: "Si hay riesgo para alguien, no esperes: llama al 911. Es gratis y atiende las 24 horas.",
        principal: Telefono(texto: "Llamar al 911", numero: "911"),
        secciones: [
            Seccion(titulo: "¿Cuándo llamar al 911?", puntos: ["Incendio o humo", "Persona herida o accidente", "Cable de luz caído echando chispas", "Fuga u olor fuerte a gas", "Un delito que está pasando ahora"]),
            Seccion(titulo: "Qué decir al llamar", puntos: ["Dónde estás: calle, entre qué calles y colonia", "Qué está pasando y si hay personas heridas", "No cuelgues hasta que te lo indiquen"]),
            Seccion(titulo: "Otros números", telefonos: [
                Telefono(texto: "Denuncia anónima", numero: "089", nota: "Para delitos que no están pasando en este momento"),
                Telefono(texto: "Protección Civil y Bomberos Celaya", numero: "4616150911", nota: "Según el directorio municipal"),
            ]),
            Seccion(titulo: "Recuerda", puntos: ["Las llamadas falsas saturan la línea y retrasan la ayuda a quien la necesita."]),
        ],
        fuente: "911 y 089: números nacionales. Protección Civil: directorio de celaya.gob.mx."
    )

    static let cfe = Guia(
        id: "cfe",
        titulo: "Luz de casa · CFE",
        resumen: "Si se fue la luz en tu casa o en tu colonia, o falla un transformador o medidor, lo atiende la CFE, no el municipio. (Las lámparas de la calle sí son del municipio: repórtalas aquí.)",
        principal: Telefono(texto: "Llamar al 071", numero: "071"),
        secciones: [
            Seccion(titulo: "Reportar una falla", puntos: [
                "Llama al 071: gratis, las 24 horas.",
                "Ten a la mano tu número de servicio: está en tu recibo, arriba a la derecha.",
                "Antes, revisa que tu interruptor esté arriba y que no sea solo tu casa.",
                "Te dan un folio para darle seguimiento.",
            ]),
            Seccion(titulo: "App CFE Contigo", puntos: [
                "Instálala desde Play Store o App Store buscando «CFE Contigo».",
                "Al abrirla te pide crear una cuenta; ten tu recibo a la mano.",
                "Sirve para reportar fallas con tu ubicación, consultar y pagar tu recibo.",
            ], enlaces: [Enlace(texto: "Buscar CFE Contigo en el App Store", url: "https://apps.apple.com/mx/search?term=CFE%20Contigo")]),
            Seccion(titulo: "Pagar tu recibo", puntos: ["En la página de la CFE o en la app CFE Contigo", "En cajeros CFEmático", "En tiendas de conveniencia y bancos"],
                    enlaces: [Enlace(texto: "Página oficial de la CFE", url: "https://www.cfe.mx")]),
            Seccion(titulo: "Contratar el servicio", puntos: ["Los requisitos dependen de tu caso: consúltalos en la página de la CFE o llamando al 071."]),
            Seccion(titulo: "Cuidado", puntos: ["La CFE no pide tus datos por WhatsApp. No compartas tu número de servicio en grupos o mensajes de desconocidos."]),
        ],
        fuente: "071, CFE Contigo y pagos: información pública de la CFE (2026)."
    )

    static let jumapa = Guia(
        id: "jumapa",
        titulo: "Agua y drenaje · JUMAPA",
        resumen: "Fugas, falta de agua, coladeras y drenaje los atiende JUMAPA, el organismo del agua de Celaya. Así lo indica el manual del sistema del municipio.",
        principal: Telefono(texto: "Llamar a JUMAPA", numero: "4611597100"),
        secciones: [
            Seccion(titulo: "Reportar una fuga o falta de agua",
                    puntos: ["Por la Ventanilla Virtual de JUMAPA, en la sección de reportes.", "Por WhatsApp o Telegram: 461 300 6340.", "Por teléfono: 461 159 7100."],
                    telefonos: [Telefono(texto: "WhatsApp / Telegram", numero: "4613006340"), Telefono(texto: "Atención telefónica", numero: "4611597100")],
                    enlaces: [
                        Enlace(texto: "Reportar falta de agua", url: "http://ventanillavirtual.jumapacelaya.gob.mx/noagua"),
                        Enlace(texto: "Ventanilla Virtual", url: "https://ventanillavirtual.jumapacelaya.gob.mx/"),
                    ]),
            Seccion(titulo: "Pagar el agua", puntos: ["En línea con tarjeta (todas excepto American Express)", "Por transferencia", "En las sucursales de JUMAPA"],
                    enlaces: [Enlace(texto: "Pagar en línea", url: "https://ventanillavirtual.jumapacelaya.gob.mx/pago")]),
            Seccion(titulo: "Contrato y otros trámites",
                    puntos: ["Contrato de agua habitacional o comercial", "Cambio de titular del recibo", "Descuento INAPAM para adultos mayores", "Constancia de no adeudo"],
                    enlaces: [Enlace(texto: "Trámites y requisitos", url: "https://ventanillavirtual.jumapacelaya.gob.mx/tramites"),
                              Enlace(texto: "Página de JUMAPA", url: "https://www.jumapacelaya.gob.mx")]),
            Seccion(titulo: "Oficinas generales", puntos: ["División del Norte 134, Col. El Vergel, Celaya."]),
        ],
        fuente: "jumapacelaya.gob.mx (consultado el 26-nov-2026) y manual del SIAC."
    )

    static let app = Guia(
        id: "app",
        titulo: "Cómo usar Celaya Reporta",
        resumen: "Reportar toma menos de un minuto. Así funciona.",
        principal: nil,
        secciones: [
            Seccion(titulo: "1. Toma la foto", puntos: ["Toca «Reportar con foto» y apunta al problema.", "Solo se puede usar la cámara en ese momento: así sabemos que la foto es de ahí y de ahora.", "Tu teléfono difumina rostros y placas antes de enviarla."]),
            Seccion(titulo: "2. Revisa", puntos: ["La app reconoce el problema, la calle y la colonia.", "Todo se puede cambiar: toca cualquier dato para editarlo.", "Si la foto no se ve bien, te avisamos y lo puedes hacer a mano."]),
            Seccion(titulo: "3. Envía y sigue tu folio", puntos: ["Recibes un folio del sistema del municipio.", "Te avisamos cuando va en proceso y cuando se resuelve.", "Al terminar, cuéntanos cómo te atendieron."]),
            Seccion(titulo: "¿Sin foto o ya no estás ahí?", puntos: ["Toca «Escribir o dictar».", "Describe el problema con tus palabras o díctalo.", "Elige «Ya no estoy ahí» y marca el lugar en el mapa."]),
            Seccion(titulo: "¿Sin internet?", puntos: ["Tu reporte se guarda en el teléfono.", "Cuando vuelva la señal lo analizamos y te avisamos para que lo envíes."]),
            Seccion(titulo: "Accesibilidad", puntos: ["En Ajustes: modo fácil (letra grande), leer en voz alta, alto contraste y tema oscuro.", "La app funciona con el lector de pantalla del iPhone (VoiceOver)."]),
        ],
        fuente: ""
    )

    static let todas = [emergencias, cfe, jumapa, app]
    static func porId(_ id: String?) -> Guia? { todas.first { $0.id == id } }
}

func formatoTel(_ n: String) -> String {
    guard n.count == 10 else { return n }
    let a = Array(n)
    return "\(String(a[0..<3])) \(String(a[3..<6])) \(String(a[6...]))"
}
