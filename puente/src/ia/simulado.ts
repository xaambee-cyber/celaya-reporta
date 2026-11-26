// IA SIMULADA: permite probar todo el sistema sin llave de Gemini.
// Clasifica por palabras clave del texto. Con solo foto y sin texto NO inventa:
// devuelve confianza baja y tres alternativas, para ejercitar la pregunta de un toque.
// La app y el panel muestran claramente "IA simulada".
import type { SalidaIa } from "./esquema.js";
import type { EntradaIa, ProveedorIa, RespuestaIa } from "./proveedor.js";

const REGLAS: [RegExp, string, SalidaIa["urgencia"], SalidaIa["riesgos"]][] = [
  [/incendi|fuego|herid|choque|lesionad|fuga de gas|(huele|olor) a gas|chispa|explot/i, "emergencia", "alta", ["peligro_peatones"]],
  [/fuga|sin agua|no hay agua|no tenemos agua|drenaje|coladera|alcantarill|jumapa/i, "agua_fuga_o_falta", "media", []],
  [/se fue la luz|sin luz en (mi )?casa|transformador|medidor|cfe/i, "sin_luz_domicilio", "media", []],
  [/licencia|predial|tr[aá]mite|m[uú]sica (muy )?fuerte|mi vecino/i, "no_incidencia", "baja", []],
  [/(varias|todas|tres|cinco|[3-9]|toda la calle).*(l[aá]mparas|luminarias|postes)|(l[aá]mparas|luminarias).*seguidas|calle (est[aá] )?(a oscuras|oscura)|ninguna luminaria/i, "circuito_apagado", "alta", ["de_noche_sin_luz"]],
  [/abeja|enjambre|panal/i, "enjambre_abejas", "alta", ["peligro_peatones"]],
  [/se cay[oó] (un |el )?[aá]rbol|[aá]rbol.*(ca[ií]do|cay[oó])|rama.*(ca[ií]da|cay[oó])/i, "arbol_caido", "alta", ["bloquea_paso"]],
  [/(tapan?|cubren?).*(sem[aá]foro|señal|vista)/i, "arbol_visibilidad", "baja", []],
  [/ramas cortadas|poda|pasto cortado/i, "poda_tirada", "baja", []],
  [/(no pas[ao]|no ha pasado).*(cami[oó]n|basura|recolec)|(cami[oó]n de la basura|recolector).*(no pas|no ha pasado)/i, "no_paso_camion", "media", []],
  [/(cami[oó]n|chofer|conductor).*(r[aá]pid|velocidad|atropell|maneja)/i, "camion_manejo", "alta", ["peligro_peatones"]],
  [/(chofer|conductor).*(grit|trat[oó] mal|maltrat|groser)/i, "camion_maltrato", "media", []],
  [/pasaje|tarifa|cobr|cambio.*cami[oó]n|estudiante/i, "camion_cobro", "baja", []],
  [/cami[oó]n.*(desvi|ruta)/i, "camion_ruta", "media", []],
  [/jard[ií]n.*(abandonad|descuidad)|hierba.*(alt|crecid)|maleza/i, "area_verde_descuidada", "baja", []],
  [/l[aá]mpara.*(de d[ií]a|prendida|encendida)/i, "lampara_encendida_dia", "baja", []],
  [/parpade|prende y apaga|intermitent/i, "lampara_intermitente", "baja", []],
  [/l[aá]mpara.*(caer|cayendo|colgando|suelta)/i, "lampara_por_caer", "alta", ["peligro_peatones"]],
  [/poste.*(chocad|ca[ií]do|doblad|ladead|roto)/i, "poste_danado", "alta", ["peligro_peatones"]],
  [/cable.*(colgando|suelto|bajo)/i, "cable_alumbrado_colgando", "alta", ["cables_expuestos"]],
  [/l[aá]mpara|luminaria|alumbrado|foco|poste.*(apagad|sin luz)|oscur/i, "lampara_apagada", "media", ["de_noche_sin_luz"]],
  [/bache|hoyo|hundimiento|socav|pavimento|asfalto/i, "bache", "media", []],
  [/[aá]rbol.*(ca[ií]do|cay[oó])|rama.*(ca[ií]da|cay[oó])/i, "arbol_caido", "alta", ["bloquea_paso"]],
  [/[aá]rbol|rama/i, "arbol_riesgo", "alta", ["peligro_peatones"]],
  [/no pas[oó].*(cami[oó]n|basura|recolec)|(cami[oó]n|recolector).*(no pas|no ha pasado)/i, "no_paso_camion", "media", []],
  [/perro muerto|gato muerto|animal muerto|sin vida|cad[aá]ver/i, "animal_muerto", "alta", ["riesgo_salud"]],
  [/lote bald[ií]o|terreno/i, "lote_baldio", "baja", []],
  [/basura|escombro|cascajo|tiradero|bolsas/i, "basura_via_publica", "media", []],
  [/barr(er|ido)|calle sucia|tierra/i, "calle_sucia", "baja", []],
  [/juego|columpio|resbaladilla/i, "juegos_danados", "media", []],
  [/graffiti|grafiti|pinta/i, "graffiti_puente", "baja", []],
  [/abeja|enjambre|panal/i, "enjambre_abejas", "alta", ["peligro_peatones"]],
  [/cami[oó]n urbano|chofer|conductor|ruta \d|parada/i, "camion_no_para", "media", []],
];

export class ProveedorSimulado implements ProveedorIa {
  readonly nombre = "simulado";
  readonly modeloEscala = null;

  async clasificar(e: EntradaIa): Promise<RespuestaIa> {
    const t0 = Date.now();
    await new Promise((r) => setTimeout(r, 250));
    const texto = e.texto ?? "";
    const base = {
      calidadFoto: e.fotoJpeg ? (e.fotoJpeg.length < 4000 ? "ilegible" : "buena") : "sin_foto",
      autenticidad: e.fotoJpeg ? "foto_real" : "sin_foto",
      confianzaAutenticidad: 0.9,
      hayPersonasEnFoto: false,
    } as const;

    let salida: SalidaIa;
    const regla = REGLAS.find(([re]) => re.test(texto));
    if (/\b(prueba de broma|meme)\b/i.test(texto) && e.fotoJpeg) {
      salida = { ...base, autenticidad: "broma_o_sin_relacion", confianzaAutenticidad: 0.95, incidencia: "no_identificado", confianza: 0.2, alternativas: [], urgencia: "baja", motivo: "La imagen parece una broma (simulado)", resumenCuadrilla: "", riesgos: [] };
    } else if (regla) {
      const [, id, urgencia, riesgos] = regla;
      salida = { ...base, incidencia: id, confianza: 0.9, alternativas: [], urgencia, riesgos, motivo: "Coincide con las palabras del vecino (IA simulada)", resumenCuadrilla: texto.slice(0, 180) || "Reporte ciudadano" };
    } else if (texto.trim().length > 0 && !e.fotoJpeg) {
      salida = { ...base, incidencia: "no_identificado", confianza: 0.3, alternativas: ["basura_via_publica", "bache", "lampara_apagada"], urgencia: "media", riesgos: [], motivo: "No se reconoce el problema en el texto (IA simulada)", resumenCuadrilla: texto.slice(0, 180) };
    } else {
      salida = { ...base, incidencia: "lampara_apagada", confianza: 0.5, alternativas: ["lampara_apagada", "bache", "basura_via_publica"], urgencia: "media", riesgos: [], motivo: "La IA simulada no ve fotos: elige una opción", resumenCuadrilla: "Reporte con foto" };
    }
    return { salida, proveedor: this.nombre, modelo: "simulado-palabras-clave", latenciaMs: Date.now() - t0, costoUsd: 0 };
  }
}
