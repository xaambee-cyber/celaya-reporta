import SwiftUI
import UIKit

/// Capturas automáticas: `-captura <nombre>` deja la app en esa pantalla con datos de ejemplo,
/// sin servidor ni permisos. El script `ios/scripts/capturas.sh` toma la foto del simulador.
/// Son las mismas pantallas que las capturas de Android (docs/capturas).
@MainActor
enum Capturas {
    static let todas = [
        "01-intro", "02-bienvenida", "03-inicio", "04-inicio-guia-activa", "05-foto-no-se-ve", "06-foto-lista", "07-analizando",
        "08-revisar-propuesta", "09-revisar-pregunta", "10-revisar-jumapa", "11-enviado", "12-mis-reportes", "13-detalle",
        "14-modo-texto", "15-guia-jumapa", "16-ajustes", "17-inicio-facil-contraste", "18-inicio-oscuro", "19-revisar-modo-facil",
        "20-detalle-resuelto", "21-cerca-de-ti", "22-guias", "27-guia-cfe",
        "24-enviado-anim", "25-seguimiento-anim", "26-inicio-anim",
    ]

    static func preparar(_ nombre: String, c: Contenedor, reportar: ReportarModelo, seguimiento: SeguimientoModelo,
                         aplicar: @escaping (Raiz.Etapa, [Ruta], Bool) -> Void) {
        let animada = nombre.hasSuffix("-anim") || nombre == "01-intro"
        c.prefs.cambiar {
            $0.onboardingVisto = true
            $0.guiaInicioVista = true
            $0.reducirMovimiento = !animada
            $0.tema = nombre == "18-inicio-oscuro" ? "oscuro" : "claro"
            $0.modoFacil = ["16-ajustes", "17-inicio-facil-contraste", "19-revisar-modo-facil"].contains(nombre)
            $0.altoContraste = nombre == "17-inicio-facil-contraste"
            $0.leerEnVoz = nombre == "16-ajustes"
        }
        switch nombre {
        case "01-intro": aplicar(.intro, [], false)
        case "02-bienvenida": aplicar(.bienvenida, [], false)
        case "03-inicio", "17-inicio-facil-contraste", "18-inicio-oscuro", "26-inicio-anim":
            sembrarInicio(c)
            Task { await seguimiento.refrescar() }
            aplicar(.app, [], false)
        case "04-inicio-guia-activa": aplicar(.app, [], true)
        case "05-foto-no-se-ve":
            reportar.nuevo()
            reportar.ponerPunto(centroCelaya.lat, centroCelaya.lng)
            if let f = fotoFalsa(oscura: true) { reportar.ponerFoto(f) }
            aplicar(.app, [.camara], false)
        case "06-foto-lista":
            reportar.nuevo()
            reportar.ponerPunto(centroCelaya.lat, centroCelaya.lng)
            if let f = fotoFalsa(oscura: false) { reportar.ponerFoto(f) }
            aplicar(.app, [.camara], false)
        case "07-analizando":
            reportar.nuevo()
            if let f = fotoFalsa(oscura: false) { reportar.ponerFoto(f) }
            reportar.fase = .analizando
            aplicar(.app, [.camara], false)
        case "08-revisar-propuesta":
            revisar(reportar, "La lámpara de la esquina no prende y está bien oscuro", conFoto: true)
            aplicar(.app, [.camara], false)
        case "09-revisar-pregunta":
            revisar(reportar, "", conFoto: true)
            aplicar(.app, [.camara], false)
        case "10-revisar-jumapa":
            revisar(reportar, "Hay una fuga de agua enorme en la esquina", conFoto: false)
            aplicar(.app, [.texto], false)
        case "19-revisar-modo-facil":
            revisar(reportar, "Hay un bache enorme frente a la escuela", conFoto: false)
            aplicar(.app, [.texto], false)
        case "11-enviado", "24-enviado-anim":
            reportar.fase = .enviado(reporteEjemplo(1, haceHoras: 0))
            aplicar(.app, [.camara], false)
        case "12-mis-reportes":
            sembrarInicio(c)
            aplicar(.app, [.reportes], false)
        case "13-detalle":
            c.demo.sembrar(reporteEjemplo(1), haceSegundos: 120)
            aplicar(.app, [.reporte("r_ej_1")], false)
        case "20-detalle-resuelto", "25-seguimiento-anim":
            c.demo.sembrar(reporteEjemplo(1), haceSegundos: 200)
            aplicar(.app, [.reporte("r_ej_1")], false)
        case "14-modo-texto":
            reportar.nuevo()
            reportar.ponerEnElLugar(false)
            reportar.ponerTexto("Ya van tres días que no pasa el camión de la basura")
            aplicar(.app, [.texto], false)
        case "15-guia-jumapa": aplicar(.app, [.guia("jumapa")], false)
        case "27-guia-cfe": aplicar(.app, [.guia("cfe")], false)
        case "16-ajustes":
            c.guardarContacto(Contacto(nombre: "Vecina de Celaya", telefono: "461 000 0000"))
            aplicar(.app, [.ajustes], false)
        case "21-cerca-de-ti": aplicar(.app, [.cerca], false)
        case "22-guias": aplicar(.app, [.guias], false)
        default: aplicar(.app, [], false)
        }
    }

    private static func revisar(_ vm: ReportarModelo, _ texto: String, conFoto: Bool) {
        vm.nuevo()
        vm.ponerPunto(centroCelaya.lat, centroCelaya.lng)
        vm.ponerTexto(texto)
        if conFoto, let f = fotoFalsa(oscura: false) { vm.ponerFoto(f) }
        vm.analizar()
    }

    private static func sembrarInicio(_ c: Contenedor) {
        c.demo.sembrar(reporteEjemplo(1).conId("c", incidencia: "arbol_riesgo", folio: "49270"), haceSegundos: 400)
        c.demo.sembrar(reporteEjemplo(1).conId("b", incidencia: "bache", folio: "49288"), haceSegundos: 120)
        c.demo.sembrar(reporteEjemplo(1, haceHoras: 0).conId("a", incidencia: "lampara_apagada", folio: "49301"), haceSegundos: 10)
        c.almacen.guardarPendiente(Pendiente(id: "p_ej", fotoRuta: nil, texto: "Basura en el camellón de la avenida", lat: centroCelaya.lat, lng: centroCelaya.lng,
                                             precisionM: 8, enElLugar: true, capturadaEn: nil, creado: Date(), estado: "listo_para_revisar"))
    }

    /// Foto sintética (cielo, poste y lámpara) como en las pruebas de Android.
    static func fotoFalsa(oscura: Bool) -> FotoProcesada? {
        let formato = UIGraphicsImageRendererFormat()
        formato.scale = 1
        let img = UIGraphicsImageRenderer(size: CGSize(width: 800, height: 600), format: formato).image { r in
            let ctx = r.cgContext
            if oscura {
                UIColor(red: 14 / 255, green: 14 / 255, blue: 18 / 255, alpha: 1).setFill()
                ctx.fill(CGRect(x: 0, y: 0, width: 800, height: 600))
                return
            }
            UIColor(red: 46 / 255, green: 58 / 255, blue: 92 / 255, alpha: 1).setFill()
            ctx.fill(CGRect(x: 0, y: 0, width: 800, height: 600))
            ctx.setLineWidth(26)
            UIColor(white: 120 / 255, alpha: 1).setStroke()
            ctx.move(to: CGPoint(x: 400, y: 600)); ctx.addLine(to: CGPoint(x: 400, y: 120)); ctx.strokePath()
            ctx.move(to: CGPoint(x: 400, y: 120)); ctx.addLine(to: CGPoint(x: 520, y: 150)); ctx.strokePath()
            UIColor(white: 60 / 255, alpha: 1).setFill()
            ctx.fill(CGRect(x: 500, y: 140, width: 80, height: 35))
            UIColor(white: 80 / 255, alpha: 1).setFill()
            ctx.fill(CGRect(x: 0, y: 520, width: 800, height: 80))
        }
        // Sin Vision a propósito: en el simulador cargar sus modelos tarda y la captura salía en blanco.
        guard let cg = img.cgImage else { return nil }
        let calidad = oscura ? ProcesadorFoto.evaluarCalidad(cg) : .buena
        return FotoProcesada(jpeg: ProcesadorFoto.comprimir(cg), vista: img, rostros: 0, placas: 0, calidad: calidad)
    }

    static func reporteEjemplo(_ estatus: Int, haceHoras: Double = 30) -> Reporte {
        let creado = Fechas.iso(Date().addingTimeInterval(-haceHoras * 3600))
        var eventos = [Evento(origen: "app", texto: "Enviado desde la app", fecha: creado),
                       Evento(origen: "siac", estatus: 1, texto: "Recibido por el municipio · folio 49301", fecha: creado)]
        if estatus >= 2 { eventos.append(Evento(origen: "siac", estatus: 2, texto: "En proceso", observaciones: "CUADRILLA ASIGNADA, SE CAMBIA FOTOCELDA MAÑANA", fecha: Fechas.iso(Date().addingTimeInterval(-4 * 3600)))) }
        if estatus >= 3 { eventos.append(Evento(origen: "siac", estatus: 3, texto: "Resuelto", observaciones: "SE REPARÓ LUMINARIA Y SE PROBÓ FOTOCELDA", fecha: Fechas.iso(Date().addingTimeInterval(-600)))) }
        var inc = Incidencias.porId("lampara_apagada")!
        inc.area = "Alumbrado Público"
        inc.plazoDias = 5
        return Reporte(
            id: "r_ej_\(estatus)", folio: "49301", estado: "enviado", estatus: estatus, estatusTexto: ["", "Recibido", "En proceso", "Resuelto"][estatus],
            incidencia: inc, plazoDias: 5,
            ubicacion: UbicacionReporte(lat: 20.5222, lng: -100.8122, calle: "Portal Independencia", numero: "S/N", entre1: "Calle Hidalgo", entre2: "Calle Manuel Doblado",
                                        coloniaClave: 2, colonia: "ZONA CENTRO", mapsUrl: ligaMaps(20.5222, -100.8122)),
            descripcion: "Frente al jardín, el poste de concreto", vecinosSumados: 2, creado: creado, eventos: eventos
        )
    }
}

private extension Reporte {
    func conId(_ id: String, incidencia: String, folio: String) -> Reporte {
        var r = self
        r.id = id
        r.folio = folio
        if var i = Incidencias.porId(incidencia) {
            i.area = i.area ?? (i.grupo == "Alumbrado" ? "Alumbrado Público" : i.grupo)
            r.incidencia = i
        }
        return r
    }
}
