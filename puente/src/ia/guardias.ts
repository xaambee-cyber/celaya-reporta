// Guardias: lo que pasa DESPUÉS de que la IA responde. Aquí se decide con reglas
// fijas (no con el modelo) qué ve el vecino:
//   propuesta     → todo listo para revisar y enviar
//   pregunta      → la IA dudó: el vecino toca una de hasta 3 opciones
//   foto_ilegible → la foto no se ve: se le dice y lo hace a mano (o toma otra)
//   foto_dudosa   → parece pantalla, IA o broma (solo lo evidente): a mano, sin esa foto
//   externo       → no es del SIAC: JUMAPA, CFE o 911, con su guía
//   no_incidencia → no es un problema de servicio público
import type { SalidaIa } from "./esquema.js";
import { incidencia, NO_IDENTIFICADO, NO_INCIDENCIA, type Urgencia } from "./taxonomia.js";

export const UMBRAL_ASIGNA = 0.8;
export const UMBRAL_DUDA = 0.55;
export const UMBRAL_AUTENTICIDAD = 0.85;

export type TipoDecision = "propuesta" | "pregunta" | "foto_ilegible" | "foto_dudosa" | "externo" | "no_incidencia";

export interface Decision {
  tipo: TipoDecision;
  incidenciaId: string | null;
  confianza: number;
  alternativas: string[];
  urgencia: Urgencia;
  riesgos: string[];
  motivo: string;
  resumenCuadrilla: string;
  guia: "jumapa" | "cfe" | "911" | null;
  /** Lo que se le dice al vecino, en español sencillo. */
  mensaje: string;
  requiereConfirmacion: boolean;
  /** false = la foto no se adjunta al reporte (ilegible o dudosa). */
  usarFoto: boolean;
  alertaAutenticidad: string | null;
  /** El texto describe algo que parece emergencia aunque la IA no lo marcara. */
  alertaEmergencia: boolean;
}

const EMERGENCIA = /\b(incendi\w*|fuego|herid[oa]s?|lesionad[oa]s?|atropell\w*|choque con|fuga de gas|huele a gas|chispas?|electrocut\w*|se est[aá] quemando|desmayad[oa])\b/i;

const GUIA: Record<string, Decision["guia"]> = {
  agua_fuga_o_falta: "jumapa",
  sin_luz_domicilio: "cfe",
  emergencia: "911",
};

function validas(ids: string[]): string[] {
  return [...new Set(ids.filter((id) => !!incidencia(id) && incidencia(id)!.canal === "siac"))].slice(0, 3);
}

export function decidir(s: SalidaIa, e: { texto?: string; tieneFoto: boolean }): Decision {
  const alertaEmergencia = EMERGENCIA.test(e.texto ?? "");
  const base = {
    confianza: s.confianza,
    urgencia: s.urgencia,
    riesgos: s.riesgos.filter((r) => r !== "sin_riesgo"),
    motivo: s.motivo,
    resumenCuadrilla: s.resumenCuadrilla,
    guia: null,
    alertaAutenticidad: null,
    alertaEmergencia,
    usarFoto: e.tieneFoto,
  } satisfies Partial<Decision>;

  // 1) Foto falsa evidente: no se usa y se pide hacerlo a mano. Nunca se acusa al vecino.
  if (e.tieneFoto && s.autenticidad !== "foto_real" && s.autenticidad !== "sin_foto" && s.confianzaAutenticidad >= UMBRAL_AUTENTICIDAD) {
    return {
      ...base,
      tipo: "foto_dudosa",
      incidenciaId: null,
      alternativas: validas(s.alternativas),
      mensaje: "No pudimos reconocer el problema en esta foto. Toma otra foto del lugar o descríbelo con tus palabras.",
      requiereConfirmacion: true,
      usarFoto: false,
      alertaAutenticidad: s.autenticidad,
    };
  }

  // 2) Foto ilegible: se le dice y se hace a mano.
  if (e.tieneFoto && s.calidadFoto === "ilegible") {
    return {
      ...base,
      tipo: "foto_ilegible",
      incidenciaId: null,
      alternativas: validas(s.alternativas),
      mensaje: "La foto salió muy oscura o borrosa y no se distingue el problema. Toma otra o elige el problema a mano.",
      requiereConfirmacion: true,
      usarFoto: false,
    };
  }

  // 3) Fuera del SIAC: JUMAPA, CFE o emergencia.
  const inc = incidencia(s.incidencia);
  if (inc && inc.canal !== "siac" && inc.canal !== "no_incidencia") {
    return {
      ...base,
      tipo: "externo",
      incidenciaId: inc.id,
      alternativas: [],
      guia: GUIA[inc.id] ?? null,
      mensaje:
        inc.canal === "jumapa"
          ? "Esto lo atiende JUMAPA (agua y drenaje), no el sistema del municipio. Te mostramos cómo reportarlo."
          : inc.canal === "cfe"
            ? "La luz de tu casa o colonia la atiende CFE. Te mostramos cómo reportarlo."
            : "Si hay riesgo para alguien, llama al 911 ahora.",
      requiereConfirmacion: false,
    };
  }

  // 4) No es incidencia.
  if (s.incidencia === NO_INCIDENCIA) {
    return {
      ...base,
      tipo: "no_incidencia",
      incidenciaId: null,
      alternativas: validas(s.alternativas),
      mensaje: "No parece un problema de servicio público. Si sí lo es, elige qué es o descríbelo.",
      requiereConfirmacion: true,
    };
  }

  // 5) Duda: pregunta de un toque.
  const alternativas = validas([...(inc && inc.canal === "siac" ? [inc.id] : []), ...s.alternativas]);
  if (s.incidencia === NO_IDENTIFICADO || !inc || s.confianza < UMBRAL_DUDA) {
    return {
      ...base,
      tipo: "pregunta",
      incidenciaId: null,
      alternativas,
      mensaje: alternativas.length ? "¿Cuál de estas es?" : "No logramos identificar el problema. Elige qué es.",
      requiereConfirmacion: true,
    };
  }

  // 6) Propuesta (con confirmación si quedó entre 0.55 y 0.80).
  return {
    ...base,
    tipo: "propuesta",
    incidenciaId: inc.id,
    alternativas: alternativas.filter((a) => a !== inc.id),
    mensaje: s.confianza >= UMBRAL_ASIGNA ? "Listo. Revisa y envía." : "Creemos que es esto. Confírmalo.",
    requiereConfirmacion: s.confianza < UMBRAL_ASIGNA,
  };
}

/** Prioridad final: la base de la incidencia sube con los riesgos o con lo que vio la IA. */
export function prioridad(incidenciaId: string, urgenciaIa: Urgencia | null, riesgos: string[]): Urgencia {
  const inc = incidencia(incidenciaId);
  const orden: Urgencia[] = ["baja", "media", "alta"];
  let p = orden.indexOf(inc?.urgenciaBase ?? "media");
  if (urgenciaIa) p = Math.max(p, orden.indexOf(urgenciaIa));
  if (riesgos.some((r) => ["cables_expuestos", "bloquea_paso", "peligro_peatones", "riesgo_salud"].includes(r))) p = 2;
  if (riesgos.includes("cerca_escuela_o_hospital")) p = Math.min(2, p + 1);
  return orden[p]!;
}
