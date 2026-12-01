import SwiftUI

/// Aviso de privacidad DENTRO de la app (funciona sin internet). El mismo texto vive en
/// Android (PrivacidadScreen.kt) y en la página /privacidad del puente: si cambias uno,
/// cambia los tres. Es una PROPUESTA para que el municipio la revise y la adopte.
enum AvisoPrivacidad {
    static let version = "1.0 · diciembre de 2026"

    struct Seccion: Identifiable {
        let id = UUID()
        let icono: String
        let titulo: String
        let parrafos: [String]
    }

    static let resumen = "Usamos lo mínimo para que tu reporte llegue a quien lo arregla. Tus datos de contacto son opcionales, viajan cifrados y se borran en cuanto hay folio."

    static let secciones: [Seccion] = [
        Seccion(icono: "building.columns.fill", titulo: "Quién es el responsable", parrafos: [
            "El Municipio de Celaya, Guanajuato, a través de la dependencia que opere el Sistema de Atención Ciudadana (SIAC), es responsable del tratamiento de los datos que se registran con esta app.",
        ]),
        Seccion(icono: "tray.full.fill", titulo: "Qué datos usamos", parrafos: [
            "La foto del problema. Antes de salir del teléfono se difuminan los rostros y las placas.",
            "La ubicación del problema y la descripción que escribes o dictas.",
            "Solo si tú lo decides: nombre, domicilio, teléfono y correo.",
            "Un identificador técnico del teléfono para que solo tú veas tus reportes. No pedimos CURP, INE ni ningún documento.",
        ]),
        Seccion(icono: "target", titulo: "Para qué", parrafos: [
            "Registrar tu reporte en el SIAC y enviarlo a la dependencia que corresponde.",
            "Que la cuadrilla llegue al punto exacto y vea la foto.",
            "Avisarte cómo va tu reporte y preguntarte, al final, cómo te atendieron.",
            "Con datos sin nombre, sacar estadísticas para mejorar los servicios.",
        ]),
        Seccion(icono: "sparkles", titulo: "Inteligencia artificial", parrafos: [
            "La foto y la descripción se envían a un servicio de inteligencia artificial (Google Gemini) solo para saber qué problema es y a quién le toca. Nunca recibe tus datos de contacto.",
            "La IA propone y tú decides: puedes cambiar cualquier dato antes de enviar.",
        ]),
        Seccion(icono: "arrow.left.arrow.right", titulo: "Con quién se comparte", parrafos: [
            "Solo con el SIAC del Municipio de Celaya. No se venden ni se ceden a nadie más. La página que abre la cuadrilla muestra la foto y el lugar, sin tus datos.",
        ]),
        Seccion(icono: "clock.fill", titulo: "Cuánto tiempo", parrafos: [
            "Tus datos de contacto se borran del servidor en cuanto el SIAC da el folio.",
            "Las fotos se borran a los 120 días.",
            "El reporte registrado en el SIAC se conserva según las reglas del municipio.",
        ]),
        Seccion(icono: "person.badge.shield.checkmark.fill", titulo: "Tus derechos", parrafos: [
            "Puedes pedir acceso, corrección, cancelación u oposición (derechos ARCO) ante la Unidad de Transparencia del Municipio de Celaya.",
            "Desde Ajustes → Borrar mis datos desvinculas este teléfono de tus reportes y se borran tus fotos.",
        ]),
        Seccion(icono: "doc.text.fill", titulo: "Fundamento", parrafos: [
            "Ley General de Protección de Datos Personales en Posesión de Sujetos Obligados (DOF 20-mar-2025) y Ley de Protección de Datos Personales en Posesión de Sujetos Obligados para el Estado de Guanajuato.",
            "Si este aviso cambia, te lo diremos en la app.",
        ]),
    ]
}

struct PrivacidadView: View {
    @Environment(\.tema) private var tema

    var body: some View {
        FondoCelaya(.suave) {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Tarjeta {
                        Label("En corto", systemImage: "hand.raised.fill")
                            .estilo(.titleMedium).foregroundStyle(tema.primario)
                        Text(AvisoPrivacidad.resumen)
                            .estilo(.bodyLarge).foregroundStyle(tema.sobreSuperficie).padding(.top, 4)
                    }
                    .entrada(0)
                    ForEach(Array(AvisoPrivacidad.secciones.enumerated()), id: \.element.id) { i, s in
                        Tarjeta {
                            Label(s.titulo, systemImage: s.icono)
                                .estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                            ForEach(s.parrafos, id: \.self) { p in
                                Text(p).estilo(.bodyMedium).foregroundStyle(tema.sobreVariante)
                                    .fixedSize(horizontal: false, vertical: true).padding(.top, 4)
                            }
                        }
                        .entrada(min(i + 1, 6))
                    }
                    Text("Versión \(AvisoPrivacidad.version). Texto propuesto por el equipo de Celaya Reporta para que el municipio lo revise y lo adopte.")
                        .estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.vertical, 8)
                }
                .padding(16)
            }
        }
        .navigationTitle("Aviso de privacidad")
        .navigationBarTitleDisplayMode(.inline)
    }
}
