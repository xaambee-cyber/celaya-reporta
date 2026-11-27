import SwiftUI

/// Ícono vectorial (SF Symbols) de cada problema. Nada de emojis.
func iconoDe(_ id: String?) -> String {
    switch id {
    case "lampara_apagada", "circuito_apagado", "lampara_encendida_dia", "lampara_intermitente", "lampara_por_caer": "lightbulb.fill"
    case "poste_danado": "wrench.and.screwdriver.fill"
    case "cable_alumbrado_colgando": "cable.connector"
    case "bache": "hammer.fill"
    case "arbol_caido", "arbol_riesgo", "arbol_visibilidad": "tree.fill"
    case "poda_tirada", "area_verde_descuidada": "leaf.fill"
    case "juegos_danados": "figure.play"
    case "graffiti_puente": "paintbrush.fill"
    case "enjambre_abejas": "ladybug.fill"
    case "basura_via_publica", "lote_baldio": "trash.fill"
    case "calle_sucia": "bubbles.and.sparkles.fill"
    case "no_paso_camion": "truck.box.fill"
    case "animal_muerto": "pawprint.fill"
    case "camion_no_para", "camion_maltrato", "camion_manejo", "camion_cobro", "camion_ruta": "bus.fill"
    case "agua_fuga_o_falta": "drop.fill"
    case "sin_luz_domicilio": "bolt.fill"
    case "emergencia": "flame.fill"
    default: "exclamationmark.bubble.fill"
    }
}

func colorGrupo(_ grupo: String?, tema: Tema) -> Color {
    switch grupo {
    case "Alumbrado": Paleta.dorado
    case "Calles": Paleta.gris
    case "Árboles y áreas verdes": Paleta.olivo
    case "Basura y limpieza": Paleta.pizarra
    case "Camión urbano": Paleta.guinda500
    case "Fuera del municipio": Paleta.rojo
    default: tema.primario
    }
}

struct IconoIncidencia: View {
    let id: String?
    let grupo: String?
    var tam: CGFloat = 48
    @Environment(\.tema) private var tema

    var body: some View {
        let c = colorGrupo(grupo, tema: tema)
        Image(systemName: iconoDe(id))
            .font(.system(size: tam * 0.46, weight: .semibold))
            .foregroundStyle(c)
            .frame(width: tam, height: tam)
            .background(RoundedRectangle(cornerRadius: tam / 3, style: .continuous).fill(c.opacity(0.16)))
            .accessibilityHidden(true)
    }
}
