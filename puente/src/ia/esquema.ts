// Forma EXACTA de la respuesta de la IA. Se le pasa a Gemini como responseSchema
// (solo puede contestar valores de estas listas) y se vuelve a validar con zod.
import { z } from "zod";
import { IDS_TAXONOMIA, NO_IDENTIFICADO, NO_INCIDENCIA } from "./taxonomia.js";

export const RIESGOS = [
  "sin_riesgo",
  "cables_expuestos",
  "bloquea_paso",
  "peligro_peatones",
  "cerca_escuela_o_hospital",
  "de_noche_sin_luz",
  "riesgo_salud",
] as const;

export const CALIDADES = ["buena", "regular", "ilegible", "sin_foto"] as const;

/** Filtro de fotos falsas: solo lo MUY evidente. */
export const AUTENTICIDAD = [
  "foto_real",
  "foto_de_pantalla_o_impresion",
  "posible_generada_por_ia",
  "broma_o_sin_relacion",
  "sin_foto",
] as const;

export const VALORES_INCIDENCIA = [NO_INCIDENCIA, NO_IDENTIFICADO, ...IDS_TAXONOMIA] as [string, ...string[]];

export const salidaIa = z.object({
  incidencia: z.enum(VALORES_INCIDENCIA),
  confianza: z.number().min(0).max(1),
  alternativas: z.array(z.enum(VALORES_INCIDENCIA)).max(3).default([]),
  urgencia: z.enum(["baja", "media", "alta"]),
  motivo: z.string().max(400),
  resumenCuadrilla: z.string().max(300),
  riesgos: z.array(z.enum(RIESGOS)).max(4).default([]),
  calidadFoto: z.enum(CALIDADES),
  autenticidad: z.enum(AUTENTICIDAD),
  confianzaAutenticidad: z.number().min(0).max(1),
  hayPersonasEnFoto: z.boolean(),
});
export type SalidaIa = z.infer<typeof salidaIa>;

/** El mismo esquema en el dialecto OpenAPI que entiende Gemini. */
export const esquemaGemini = {
  type: "OBJECT",
  properties: {
    incidencia: { type: "STRING", enum: VALORES_INCIDENCIA },
    confianza: { type: "NUMBER" },
    alternativas: { type: "ARRAY", items: { type: "STRING", enum: VALORES_INCIDENCIA } },
    urgencia: { type: "STRING", enum: ["baja", "media", "alta"] },
    motivo: { type: "STRING" },
    resumenCuadrilla: { type: "STRING" },
    riesgos: { type: "ARRAY", items: { type: "STRING", enum: [...RIESGOS] } },
    calidadFoto: { type: "STRING", enum: [...CALIDADES] },
    autenticidad: { type: "STRING", enum: [...AUTENTICIDAD] },
    confianzaAutenticidad: { type: "NUMBER" },
    hayPersonasEnFoto: { type: "BOOLEAN" },
  },
  required: [
    "incidencia", "confianza", "alternativas", "urgencia", "motivo", "resumenCuadrilla",
    "riesgos", "calidadFoto", "autenticidad", "confianzaAutenticidad", "hayPersonasEnFoto",
  ],
  propertyOrdering: [
    "calidadFoto", "autenticidad", "confianzaAutenticidad", "incidencia", "confianza", "alternativas",
    "urgencia", "riesgos", "hayPersonasEnFoto", "motivo", "resumenCuadrilla",
  ],
} as const;
