import Foundation

/// Copia local de la taxonomía (la misma del puente, src/ia/taxonomia.ts, y de Android).
/// Sirve para elegir a mano sin internet; en cuanto hay señal se usa el catálogo del servidor.
enum Incidencias {
    private static func i(_ id: String, _ nombre: String, _ grupo: String, _ area: Int, _ servicio: Int?, _ plazo: Int?, porConfirmar: Bool = false) -> IncidenciaDto {
        IncidenciaDto(id: id, nombre: nombre, grupo: grupo, canal: "siac", areaClave: area, area: nil, servicioClave: servicio, servicio: nil,
                      plazoDias: plazo, porConfirmar: porConfirmar, disponible: servicio != nil || id == "bache")
    }

    static let lista: [IncidenciaDto] = [
        i("lampara_apagada", "Lámpara apagada", "Alumbrado", 109, 15, 5),
        i("circuito_apagado", "Varias lámparas seguidas apagadas", "Alumbrado", 109, 3, 1),
        i("lampara_encendida_dia", "Lámpara prendida de día", "Alumbrado", 109, 17, 2),
        i("lampara_intermitente", "Lámpara que prende y apaga", "Alumbrado", 109, 18, 5),
        i("lampara_por_caer", "Lámpara a punto de caer", "Alumbrado", 109, 27, 2),
        i("poste_danado", "Poste de alumbrado dañado", "Alumbrado", 109, 21, 2),
        i("cable_alumbrado_colgando", "Cable de alumbrado colgando", "Alumbrado", 109, 31, 5),
        i("bache", "Bache", "Calles", 157, nil, nil, porConfirmar: true),
        i("arbol_caido", "Árbol caído", "Árboles y áreas verdes", 105, 50, 1),
        i("arbol_riesgo", "Árbol o rama en riesgo de caer", "Árboles y áreas verdes", 105, 42, 2),
        i("arbol_visibilidad", "Árbol que tapa la visibilidad", "Árboles y áreas verdes", 105, 43, 15),
        i("poda_tirada", "Ramas o poda tiradas", "Árboles y áreas verdes", 105, 46, 5),
        i("juegos_danados", "Juegos infantiles dañados", "Árboles y áreas verdes", 105, 52, 5),
        i("graffiti_puente", "Graffiti en puente", "Árboles y áreas verdes", 105, 48, 15),
        i("enjambre_abejas", "Enjambre de abejas", "Árboles y áreas verdes", 105, 149, 10),
        i("area_verde_descuidada", "Área verde descuidada", "Árboles y áreas verdes", 105, 45, 30),
        i("basura_via_publica", "Basura o escombro en la calle", "Basura y limpieza", 106, 60, 2, porConfirmar: true),
        i("calle_sucia", "Calle sucia", "Basura y limpieza", 106, 61, 1),
        i("lote_baldio", "Lote baldío con basura", "Basura y limpieza", 106, 57, 5),
        i("no_paso_camion", "No pasó el camión de la basura", "Basura y limpieza", 106, 155, 10),
        i("animal_muerto", "Animal muerto", "Basura y limpieza", 106, 62, 1, porConfirmar: true),
        i("camion_no_para", "El camión no hace parada", "Camión urbano", 14, 63, 10),
        i("camion_maltrato", "Maltrato del conductor", "Camión urbano", 14, 64, 10),
        i("camion_manejo", "El camión maneja mal o rápido", "Camión urbano", 14, 66, 10),
        i("camion_cobro", "Cobro incorrecto en el camión", "Camión urbano", 14, 68, 10),
        i("camion_ruta", "El camión cambió la ruta", "Camión urbano", 14, 74, 10),
        IncidenciaDto(id: "agua_fuga_o_falta", nombre: "Fuga, falta de agua o drenaje", grupo: "Fuera del municipio", canal: "jumapa"),
        IncidenciaDto(id: "sin_luz_domicilio", nombre: "Se fue la luz en casa o la colonia", grupo: "Fuera del municipio", canal: "cfe"),
        IncidenciaDto(id: "emergencia", nombre: "Emergencia", grupo: "Fuera del municipio", canal: "emergencia"),
    ]

    static func porId(_ id: String?) -> IncidenciaDto? { lista.first { $0.id == id } }
}
