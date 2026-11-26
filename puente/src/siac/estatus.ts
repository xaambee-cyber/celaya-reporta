// Traduce el estatus del SIAC (1–4) a palabras de vecino y elige qué fila
// del historial es la vigente.
import { tabla } from "./lector.js";

export const ESTATUS = {
  1: { codigo: "recibido", texto: "Recibido", siac: "NUEVO" },
  2: { codigo: "en_proceso", texto: "En proceso", siac: "EN PROCESO" },
  3: { codigo: "resuelto", texto: "Resuelto", siac: "TERMINADO" },
  4: { codigo: "no_procede", texto: "No procede", siac: "NO PROCEDE" },
} as const;

export type CodigoEstatus = 1 | 2 | 3 | 4;

export interface EstatusLeido {
  estatus: CodigoEstatus;
  texto: string;
  observaciones: string[];
  fechaCaptura?: string;
  fechaModificacion?: string;
}

function aFecha(v: unknown): string | undefined {
  if (typeof v !== "string" || !v) return undefined;
  // El SIAC manda hora local de Celaya sin zona: "2023-05-31T12:17:36.563" → -06:00
  return /[zZ]|[+-]\d\d:?\d\d$/.test(v) ? v : `${v}-06:00`;
}

/** El SIAC puede mandar varias filas del mismo folio (una por observación). */
export function leerEstatus(json: unknown): EstatusLeido | null {
  const filas = tabla(json);
  if (!filas.length) return null;
  const ordenadas = [...filas].sort((a, b) =>
    String(a["fechaModificacion"] ?? "").localeCompare(String(b["fechaModificacion"] ?? "")),
  );
  const ultima = ordenadas[ordenadas.length - 1]!;
  const n = Number(ultima["estatus"]);
  const estatus = ([1, 2, 3, 4] as const).find((x) => x === n);
  if (!estatus) return null;
  const observaciones = [
    ...new Set(filas.map((f) => String(f["Observaciones"] ?? "").trim()).filter((s) => s.length > 0)),
  ];
  return {
    estatus,
    texto: ESTATUS[estatus].texto,
    observaciones,
    fechaCaptura: aFecha(ultima["fecha Captura"] ?? ultima["fechaCaptura"]),
    fechaModificacion: aFecha(ultima["fechaModificacion"]),
  };
}

/** Cada cuánto volver a preguntarle al SIAC por un reporte. */
export function proximaConsulta(estatus: number | null, creado: Date, ahora = new Date()): Date | null {
  if (estatus === 3 || estatus === 4) return null; // cerrado: ya no se pregunta
  const edadH = (ahora.getTime() - creado.getTime()) / 3_600_000;
  let minutos: number;
  if (edadH > 24 * 14) minutos = 12 * 60;
  else if (edadH > 24 * 7) minutos = 6 * 60;
  else if (estatus === 2) minutos = 60;
  else minutos = 30;
  return new Date(ahora.getTime() + minutos * 60_000);
}
