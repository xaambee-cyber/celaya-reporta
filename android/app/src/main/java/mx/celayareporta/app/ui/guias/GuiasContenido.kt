package mx.celayareporta.app.ui.guias

/**
 * Mini guías de lo que NO atiende el sistema del municipio (agua, luz de casa,
 * emergencias) y de cómo usar la app. Datos tomados de los sitios oficiales el
 * 26-nov-2026; pueden cambiar. Solo se ponen datos verificados: lo que no se pudo
 * confirmar se manda a la página oficial en vez de inventarlo.
 */
data class Enlace(val texto: String, val url: String)
data class Telefono(val texto: String, val numero: String, val nota: String? = null)
data class Seccion(val titulo: String, val puntos: List<String> = emptyList(), val telefonos: List<Telefono> = emptyList(), val enlaces: List<Enlace> = emptyList())

data class Guia(
    val id: String,
    val titulo: String,
    val resumen: String,
    val principal: Telefono?,
    val secciones: List<Seccion>,
    val fuente: String,
)

object Guias {
    val emergencias = Guia(
        id = "911",
        titulo = "Emergencias · 911",
        resumen = "Si hay riesgo para alguien, no esperes: llama al 911. Es gratis y atiende las 24 horas.",
        principal = Telefono("Llamar al 911", "911"),
        secciones = listOf(
            Seccion(
                "¿Cuándo llamar al 911?",
                listOf("Incendio o humo", "Persona herida o accidente", "Cable de luz caído echando chispas", "Fuga u olor fuerte a gas", "Un delito que está pasando ahora"),
            ),
            Seccion(
                "Qué decir al llamar",
                listOf("Dónde estás: calle, entre qué calles y colonia", "Qué está pasando y si hay personas heridas", "No cuelgues hasta que te lo indiquen"),
            ),
            Seccion(
                "Otros números",
                telefonos = listOf(
                    Telefono("Denuncia anónima", "089", "Para delitos que no están pasando en este momento"),
                    Telefono("Protección Civil y Bomberos Celaya", "4616150911", "Según el directorio municipal"),
                ),
            ),
            Seccion("Recuerda", listOf("Las llamadas falsas saturan la línea y retrasan la ayuda a quien la necesita.")),
        ),
        fuente = "911 y 089: números nacionales. Protección Civil: directorio de celaya.gob.mx.",
    )

    val cfe = Guia(
        id = "cfe",
        titulo = "Luz de casa · CFE",
        resumen = "Si se fue la luz en tu casa o en tu colonia, o falla un transformador o medidor, lo atiende la CFE, no el municipio. (Las lámparas de la calle sí son del municipio: repórtalas aquí.)",
        principal = Telefono("Llamar al 071", "071"),
        secciones = listOf(
            Seccion(
                "Reportar una falla",
                listOf(
                    "Llama al 071: gratis, las 24 horas.",
                    "Ten a la mano tu número de servicio: está en tu recibo, arriba a la derecha.",
                    "Antes, revisa que tu interruptor esté arriba y que no sea solo tu casa.",
                    "Te dan un folio para darle seguimiento.",
                ),
            ),
            Seccion(
                "App CFE Contigo",
                listOf(
                    "Instálala desde Play Store o App Store buscando «CFE Contigo».",
                    "Al abrirla te pide crear una cuenta; ten tu recibo a la mano.",
                    "Sirve para reportar fallas con tu ubicación, consultar y pagar tu recibo.",
                ),
                enlaces = listOf(Enlace("Buscar CFE Contigo en Play Store", "https://play.google.com/store/search?q=CFE%20Contigo&c=apps")),
            ),
            Seccion(
                "Pagar tu recibo",
                listOf("En la página de la CFE o en la app CFE Contigo", "En cajeros CFEmático", "En tiendas de conveniencia y bancos"),
                enlaces = listOf(Enlace("Página oficial de la CFE", "https://www.cfe.mx")),
            ),
            Seccion("Contratar el servicio", listOf("Los requisitos dependen de tu caso: consúltalos en la página de la CFE o llamando al 071.")),
            Seccion("Cuidado", listOf("La CFE no pide tus datos por WhatsApp. No compartas tu número de servicio en grupos o mensajes de desconocidos.")),
        ),
        fuente = "071, CFE Contigo y pagos: información pública de la CFE (2026).",
    )

    val jumapa = Guia(
        id = "jumapa",
        titulo = "Agua y drenaje · JUMAPA",
        resumen = "Fugas, falta de agua, coladeras y drenaje los atiende JUMAPA, el organismo del agua de Celaya. Así lo indica el manual del sistema del municipio.",
        principal = Telefono("Llamar a JUMAPA", "4611597100"),
        secciones = listOf(
            Seccion(
                "Reportar una fuga o falta de agua",
                listOf("Por la Ventanilla Virtual de JUMAPA, en la sección de reportes.", "Por WhatsApp o Telegram: 461 300 6340.", "Por teléfono: 461 159 7100."),
                telefonos = listOf(Telefono("WhatsApp / Telegram", "4613006340"), Telefono("Atención telefónica", "4611597100")),
                enlaces = listOf(
                    Enlace("Reportar falta de agua", "http://ventanillavirtual.jumapacelaya.gob.mx/noagua"),
                    Enlace("Ventanilla Virtual", "https://ventanillavirtual.jumapacelaya.gob.mx/"),
                ),
            ),
            Seccion(
                "Pagar el agua",
                listOf("En línea con tarjeta (todas excepto American Express)", "Por transferencia", "En las sucursales de JUMAPA"),
                enlaces = listOf(Enlace("Pagar en línea", "https://ventanillavirtual.jumapacelaya.gob.mx/pago")),
            ),
            Seccion(
                "Contrato y otros trámites",
                listOf("Contrato de agua habitacional o comercial", "Cambio de titular del recibo", "Descuento INAPAM para adultos mayores", "Constancia de no adeudo"),
                enlaces = listOf(Enlace("Trámites y requisitos", "https://ventanillavirtual.jumapacelaya.gob.mx/tramites"), Enlace("Página de JUMAPA", "https://www.jumapacelaya.gob.mx")),
            ),
            Seccion("Oficinas generales", listOf("División del Norte 134, Col. El Vergel, Celaya.")),
        ),
        fuente = "jumapacelaya.gob.mx (consultado el 26-nov-2026) y manual del SIAC.",
    )

    val app = Guia(
        id = "app",
        titulo = "Cómo usar Celaya Reporta",
        resumen = "Reportar toma menos de un minuto. Así funciona.",
        principal = null,
        secciones = listOf(
            Seccion("1. Toma la foto", listOf("Toca «Reportar con foto» y apunta al problema.", "Solo se puede usar la cámara en ese momento: así sabemos que la foto es de ahí y de ahora.", "Tu teléfono difumina rostros y placas antes de enviarla.")),
            Seccion("2. Revisa", listOf("La app reconoce el problema, la calle y la colonia.", "Todo se puede cambiar: toca cualquier dato para editarlo.", "Si la foto no se ve bien, te avisamos y lo puedes hacer a mano.")),
            Seccion("3. Envía y sigue tu folio", listOf("Recibes un folio del sistema del municipio.", "Te avisamos cuando va en proceso y cuando se resuelve.", "Al terminar, cuéntanos cómo te atendieron.")),
            Seccion("¿Sin foto o ya no estás ahí?", listOf("Toca «Escribir o dictar».", "Describe el problema con tus palabras o díctalo.", "Elige «Ya no estoy ahí» y marca el lugar en el mapa.")),
            Seccion("¿Sin internet?", listOf("Tu reporte se guarda en el teléfono.", "Cuando vuelva la señal lo analizamos y te avisamos para que lo envíes.")),
            Seccion("Accesibilidad", listOf("En Ajustes: modo fácil (letra grande), leer en voz alta, alto contraste y tema oscuro.", "La app funciona con el lector de pantalla del teléfono (TalkBack).")),
        ),
        fuente = "",
    )

    val todas = listOf(emergencias, cfe, jumapa, app)
    fun porId(id: String?) = todas.firstOrNull { it.id == id }
}
