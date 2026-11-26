// Redacta el texto que llega al SIAC en el campo `peticion`. Como el SIAC no tiene
// campos de foto ni de coordenadas, aquí van las ligas: la cuadrilla abre el punto
// exacto en Google Maps y ve la foto (ya difuminada). Cero cambios al SIAC.
import { recortar } from "../util/texto.js";
import type { Urgencia } from "./taxonomia.js";

export interface DatosPeticion {
  nombreIncidencia: string;
  resumenCuadrilla: string;
  notaVecino: string;
  confianzaIa: number | null;
  prioridad: Urgencia;
  mapsUrl: string;
  fotoUrl: string | null;
  enElLugar: boolean;
  /** Prefijo obligatorio en el SIAC de pruebas. */
  prefijoPrueba?: string | null;
  max: number;
}

export function redactarPeticion(d: DatosPeticion): string {
  const ia = d.confianzaIa !== null ? ` · IA ${Math.round(d.confianzaIa * 100)}%` : " · elegido por el vecino";
  const cabecera = `${d.prefijoPrueba ? d.prefijoPrueba + " | " : ""}[Celaya Reporta${ia} · Prioridad ${d.prioridad.toUpperCase()}]`;
  const ligas = [`Ubicación: ${d.mapsUrl}`, d.fotoUrl ? `Foto: ${d.fotoUrl}` : "", d.enElLugar ? "" : "(ubicación marcada en mapa)"]
    .filter(Boolean)
    .join(" ");
  // Las ligas y la cabecera nunca se recortan: el resto se ajusta al espacio que quede.
  const disponible = Math.max(40, d.max - cabecera.length - ligas.length - 4);
  const resumen = d.resumenCuadrilla?.trim() || d.nombreIncidencia;
  const nota = d.notaVecino.trim() ? ` Vecino: "${d.notaVecino.trim().replace(/"/g, "'")}".` : "";
  const cuerpo = recortar(`${resumen}.${nota}`.replace(/\.\./g, "."), disponible);
  return `${cabecera} ${cuerpo} ${ligas}`.replace(/\s+/g, " ").trim();
}
