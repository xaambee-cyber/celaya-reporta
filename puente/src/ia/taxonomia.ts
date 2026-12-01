// Taxonomía: las incidencias como las dice la gente, y a qué servicio del SIAC
// van. La IA elige entre estas ~30, nunca entre las 147 claves crudas. Si el
// municipio cambia su catálogo, se edita ESTA tabla, no las instrucciones de la IA.
//
// Claves tomadas del SIAC de pruebas (25-nov-2026). `porConfirmar` = preguntado
// a los organizadores; puede cambiar.

export type Canal = "siac" | "jumapa" | "cfe" | "emergencia" | "no_incidencia";
export type Urgencia = "baja" | "media" | "alta";

export interface Incidencia {
  id: string;
  nombre: string;
  grupo: "Alumbrado" | "Calles" | "Árboles y áreas verdes" | "Basura y limpieza" | "Camión urbano" | "Otros servicios" | "Fuera del municipio";
  /** Pista para la IA: qué se ve o qué se dice. */
  pista: string;
  canal: Canal;
  areaClave: number | null;
  servicioClave: number | null;
  urgenciaBase: Urgencia;
  /** Si el catálogo no trae plazo. */
  plazoDias: number | null;
  porConfirmar?: boolean;
}

export const TAXONOMIA: Incidencia[] = [
  // ── Alumbrado (área 109)
  { id: "lampara_apagada", nombre: "Lámpara apagada", grupo: "Alumbrado", pista: "una luminaria pública que no prende de noche", canal: "siac", areaClave: 109, servicioClave: 15, urgenciaBase: "media", plazoDias: 5 },
  { id: "circuito_apagado", nombre: "Varias lámparas seguidas apagadas", grupo: "Alumbrado", pista: "tres o más lámparas consecutivas apagadas, calle o tramo entero a oscuras", canal: "siac", areaClave: 109, servicioClave: 3, urgenciaBase: "alta", plazoDias: 1 },
  { id: "lampara_encendida_dia", nombre: "Lámpara prendida de día", grupo: "Alumbrado", pista: "luminaria encendida en pleno día", canal: "siac", areaClave: 109, servicioClave: 17, urgenciaBase: "baja", plazoDias: 2 },
  { id: "lampara_intermitente", nombre: "Lámpara que prende y apaga", grupo: "Alumbrado", pista: "luminaria que parpadea o se apaga sola", canal: "siac", areaClave: 109, servicioClave: 18, urgenciaBase: "baja", plazoDias: 5 },
  { id: "lampara_por_caer", nombre: "Lámpara a punto de caer", grupo: "Alumbrado", pista: "luminaria colgando, suelta o inclinada en el poste", canal: "siac", areaClave: 109, servicioClave: 27, urgenciaBase: "alta", plazoDias: 2 },
  { id: "poste_danado", nombre: "Poste de alumbrado dañado", grupo: "Alumbrado", pista: "poste chocado, doblado, ladeado o roto", canal: "siac", areaClave: 109, servicioClave: 21, urgenciaBase: "alta", plazoDias: 2 },
  { id: "cable_alumbrado_colgando", nombre: "Cable de alumbrado colgando", grupo: "Alumbrado", pista: "línea de alumbrado público colgada o baja (si echa chispas es emergencia)", canal: "siac", areaClave: 109, servicioClave: 31, urgenciaBase: "alta", plazoDias: 5 },

  // ── Calles
  { id: "bache", nombre: "Bache", grupo: "Calles", pista: "hoyo, hundimiento o daño en el pavimento o la cinta asfáltica", canal: "siac", areaClave: 157, servicioClave: null, urgenciaBase: "media", plazoDias: null, porConfirmar: true },

  // ── Árboles y áreas verdes (área 105)
  { id: "arbol_caido", nombre: "Árbol caído", grupo: "Árboles y áreas verdes", pista: "árbol o rama grande ya caída sobre la calle, banqueta o cables", canal: "siac", areaClave: 105, servicioClave: 50, urgenciaBase: "alta", plazoDias: 1 },
  { id: "arbol_riesgo", nombre: "Árbol o rama en riesgo de caer", grupo: "Árboles y áreas verdes", pista: "árbol inclinado, rama rota o colgando que todavía no cae", canal: "siac", areaClave: 105, servicioClave: 42, urgenciaBase: "alta", plazoDias: 2 },
  { id: "arbol_visibilidad", nombre: "Árbol que tapa la visibilidad", grupo: "Árboles y áreas verdes", pista: "ramas que tapan señales, semáforos o la vista de los autos", canal: "siac", areaClave: 105, servicioClave: 43, urgenciaBase: "baja", plazoDias: 15 },
  { id: "poda_tirada", nombre: "Ramas o poda tiradas", grupo: "Árboles y áreas verdes", pista: "montón de ramas o pasto cortado en área verde común", canal: "siac", areaClave: 105, servicioClave: 46, urgenciaBase: "baja", plazoDias: 5 },
  { id: "juegos_danados", nombre: "Juegos infantiles dañados", grupo: "Árboles y áreas verdes", pista: "columpios, resbaladillas o juegos de parque rotos", canal: "siac", areaClave: 105, servicioClave: 52, urgenciaBase: "media", plazoDias: 5 },
  { id: "graffiti_puente", nombre: "Graffiti en puente", grupo: "Árboles y áreas verdes", pista: "pintas o graffiti en un puente", canal: "siac", areaClave: 105, servicioClave: 48, urgenciaBase: "baja", plazoDias: 15 },
  { id: "enjambre_abejas", nombre: "Enjambre de abejas", grupo: "Árboles y áreas verdes", pista: "enjambre o panal de abejas en vía o zona pública", canal: "siac", areaClave: 105, servicioClave: 149, urgenciaBase: "alta", plazoDias: 10 },
  { id: "area_verde_descuidada", nombre: "Área verde descuidada", grupo: "Árboles y áreas verdes", pista: "jardín, camellón o parque público con hierba crecida o abandonado", canal: "siac", areaClave: 105, servicioClave: 45, urgenciaBase: "baja", plazoDias: 30 },

  // ── Basura y limpieza (área 106)
  { id: "basura_via_publica", nombre: "Basura o escombro en la calle", grupo: "Basura y limpieza", pista: "bolsas acumuladas, cascajo, muebles o tiradero en la vía pública", canal: "siac", areaClave: 106, servicioClave: 60, urgenciaBase: "media", plazoDias: 2, porConfirmar: true },
  { id: "calle_sucia", nombre: "Calle sucia", grupo: "Basura y limpieza", pista: "calle o banqueta con tierra, hojas o basura suelta que requiere barrido", canal: "siac", areaClave: 106, servicioClave: 61, urgenciaBase: "baja", plazoDias: 1 },
  { id: "lote_baldio", nombre: "Lote baldío con basura", grupo: "Basura y limpieza", pista: "terreno baldío con basura o maleza", canal: "siac", areaClave: 106, servicioClave: 57, urgenciaBase: "baja", plazoDias: 5 },
  { id: "no_paso_camion", nombre: "No pasó el camión de la basura", grupo: "Basura y limpieza", pista: "la ruta de recolección no pasó en el día u horario de la colonia", canal: "siac", areaClave: 106, servicioClave: 155, urgenciaBase: "media", plazoDias: 10 },
  { id: "animal_muerto", nombre: "Animal muerto", grupo: "Basura y limpieza", pista: "perro, gato u otro animal sin vida en la vía pública", canal: "siac", areaClave: 106, servicioClave: 62, urgenciaBase: "alta", plazoDias: 1, porConfirmar: true },

  // ── Camión urbano (área 14)
  { id: "camion_no_para", nombre: "El camión no hace parada", grupo: "Camión urbano", pista: "el transporte público no sube o baja pasaje en la parada autorizada", canal: "siac", areaClave: 14, servicioClave: 63, urgenciaBase: "media", plazoDias: 10 },
  { id: "camion_maltrato", nombre: "Maltrato del conductor", grupo: "Camión urbano", pista: "el chofer del camión urbano trata mal al usuario", canal: "siac", areaClave: 14, servicioClave: 64, urgenciaBase: "media", plazoDias: 10 },
  { id: "camion_manejo", nombre: "El camión maneja mal o rápido", grupo: "Camión urbano", pista: "exceso de velocidad o manejo peligroso del camión urbano", canal: "siac", areaClave: 14, servicioClave: 66, urgenciaBase: "alta", plazoDias: 10 },
  { id: "camion_cobro", nombre: "Cobro incorrecto en el camión", grupo: "Camión urbano", pista: "tarifa mal cobrada, no dan cambio o no respetan pago preferencial", canal: "siac", areaClave: 14, servicioClave: 68, urgenciaBase: "baja", plazoDias: 10 },
  { id: "camion_ruta", nombre: "El camión cambió la ruta", grupo: "Camión urbano", pista: "el camión urbano no sigue su ruta", canal: "siac", areaClave: 14, servicioClave: 74, urgenciaBase: "media", plazoDias: 10 },

  // ── Fuera del SIAC
  { id: "agua_fuga_o_falta", nombre: "Fuga, falta de agua o drenaje", grupo: "Fuera del municipio", pista: "fuga de agua, coladera, drenaje tapado o sin servicio de agua (lo atiende JUMAPA)", canal: "jumapa", areaClave: null, servicioClave: null, urgenciaBase: "media", plazoDias: null },
  { id: "sin_luz_domicilio", nombre: "Se fue la luz en casa o la colonia", grupo: "Fuera del municipio", pista: "falla del servicio eléctrico domiciliario, transformador o medidor (lo atiende CFE)", canal: "cfe", areaClave: null, servicioClave: null, urgenciaBase: "media", plazoDias: null },
  { id: "emergencia", nombre: "Emergencia", grupo: "Fuera del municipio", pista: "incendio, persona herida o desmayada, choque, cable eléctrico caído con chispas, fuga de gas, robo en curso, violencia o alguien que no puede salir o pide ayuda: riesgo de vida o seguridad", canal: "emergencia", areaClave: null, servicioClave: null, urgenciaBase: "alta", plazoDias: null },
];

/** Valores especiales que también puede responder la IA. */
export const NO_INCIDENCIA = "no_incidencia";
export const NO_IDENTIFICADO = "no_identificado";

export const IDS_TAXONOMIA = TAXONOMIA.map((t) => t.id);
const porId = new Map(TAXONOMIA.map((t) => [t.id, t]));

export function incidencia(id: string): Incidencia | undefined {
  return porId.get(id);
}

/** Resuelve la clave real: baches depende de la configuración porque el catálogo no la trae. */
export function servicioDe(inc: Incidencia, servicioBaches?: string | null): number | null {
  if (inc.id === "bache") return servicioBaches ? Number(servicioBaches) : null;
  return inc.servicioClave;
}
