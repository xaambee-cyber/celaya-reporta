// SIAC simulado: habla el MISMO SOAP que el del municipio, con los catálogos
// reales descargados el 25-nov-2026. Sirve para desarrollar y para la demo sin
// crear reportes en el sistema del municipio (que parece tener datos reales).
//
// Los reportes avanzan solos para poder ver el seguimiento:
//   NUEVO → EN PROCESO (a los 2 min) → TERMINADO (a los 6 min) con observación.
import { readFileSync, existsSync } from "node:fs";
import { join } from "node:path";
import { escaparXml } from "./sobres.js";
import { ErrorRed } from "./lector.js";

export interface Transporte {
  enviar(accion: string, xml: string): Promise<string>;
}

interface ReporteSim {
  folio: number;
  claveServicio: string;
  peticion: string;
  creado: number;
}

const OBS_FINAL: Record<string, string> = {
  "109": "SE REPARÓ LUMINARIA Y SE PROBÓ FOTOCELDA",
  "105": "SE ATENDIÓ CON CUADRILLA DE PARQUES Y JARDINES",
  "106": "SE REALIZÓ LA RECOLECCIÓN EN EL PUNTO REPORTADO",
  "157": "SE BACHEÓ EL TRAMO REPORTADO",
};

function leerJson(dir: string, archivo: string): unknown {
  const ruta = join(dir, archivo);
  if (!existsSync(ruta)) return { Table: [] };
  return JSON.parse(readFileSync(ruta, "utf8"));
}

function respuesta(operacion: string, json: unknown): string {
  return (
    '<?xml version="1.0" encoding="utf-8"?><soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">' +
    `<soap:Body><${operacion}Response xmlns="http://siacApp.gob/"><${operacion}Result>${escaparXml(JSON.stringify(json))}` +
    `</${operacion}Result></${operacion}Response></soap:Body></soap:Envelope>`
  );
}

function campo(xml: string, nombre: string): string {
  const m = new RegExp(`<${nombre}>([\\s\\S]*?)</${nombre}>`).exec(xml);
  return (m?.[1] ?? "").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, "&");
}

export class SiacSimulado implements Transporte {
  private reportes = new Map<number, ReporteSim>();
  private siguiente = 90001;
  /** Para pruebas: tiempos de avance en ms. */
  avance = { enProceso: 2 * 60_000, terminado: 6 * 60_000 };
  /** Para pruebas: forzar fallas de red. */
  fallar: null | "antes" | "despues" = null;
  /** Servicio extra para que el simulador acepte baches (el catálogo real no trae). */
  readonly servicioBachesSimulado = 9157;

  constructor(private dir: string) {}

  registrados(): ReporteSim[] {
    return [...this.reportes.values()];
  }

  async enviar(accion: string, xml: string): Promise<string> {
    await new Promise((r) => setTimeout(r, 30));
    if (accion.endsWith("ConsultaCatalogosSIAC")) {
      const nombre = campo(xml, "nombreCatalogo");
      const area = campo(xml, "calveArea");
      if (nombre === "catalogoAreas") return respuesta("ConsultaCatalogosSIAC", leerJson(this.dir, "areas.json"));
      if (nombre === "catalogoColonias") return respuesta("ConsultaCatalogosSIAC", leerJson(this.dir, "colonias.json"));
      if (nombre === "catalogoServiciosxArea") {
        if (area === "157") {
          return respuesta("ConsultaCatalogosSIAC", {
            Table: [{ claveServicio: this.servicioBachesSimulado, servicio: "BACHE EN VIALIDAD (SIMULADO)", descripcion: "Solo existe en el simulador", tiempoRespuesta: "5", Direccion: "DIRECCIÓN GENERAL DE OBRAS PÚBLICAS (CELAYA)", Departamento: "MANTENIMIENTO Y BACHEO" }],
          });
        }
        return respuesta("ConsultaCatalogosSIAC", leerJson(this.dir, `srv_${area}.json`));
      }
      return respuesta("ConsultaCatalogosSIAC", { Table: [] });
    }
    if (accion.endsWith("RegistraReporteSIAC")) {
      if (this.fallar === "antes") throw new ErrorRed("ECONNREFUSED (simulado)", true);
      const folio = this.siguiente++;
      this.reportes.set(folio, { folio, claveServicio: campo(xml, "claveServicio"), peticion: campo(xml, "peticion"), creado: Date.now() });
      if (this.fallar === "despues") throw new ErrorRed("socket hang up (simulado)", false);
      return respuesta("RegistraReporteSIAC", { Table: [{ Column1: folio }] });
    }
    if (accion.endsWith("ConsultaEstatusReporteSIAC")) {
      const folio = Number(campo(xml, "Column1"));
      const r = this.reportes.get(folio);
      if (!r) return respuesta("ConsultaEstatusReporteSIAC", { Table: [] });
      const edad = Date.now() - r.creado;
      const fecha = (ms: number) => new Date(r.creado + ms).toISOString().replace("Z", "").slice(0, 23);
      const area = r.claveServicio === String(this.servicioBachesSimulado) ? "157" : areaDeServicio(this.dir, r.claveServicio);
      let fila: Record<string, unknown>;
      if (edad >= this.avance.terminado) {
        fila = { claveReporte: folio, estatus: 3, "fecha Captura": fecha(0), estatus1: "TERMINADO", Observaciones: OBS_FINAL[area] ?? "SE ATENDIÓ EL REPORTE", fechaModificacion: fecha(this.avance.terminado) };
      } else if (edad >= this.avance.enProceso) {
        fila = { claveReporte: folio, estatus: 2, "fecha Captura": fecha(0), estatus1: "EN PROCESO", Observaciones: "CUADRILLA ASIGNADA", fechaModificacion: fecha(this.avance.enProceso) };
      } else {
        fila = { claveReporte: folio, estatus: 1, "fecha Captura": fecha(0), estatus1: "NUEVO", Observaciones: "", fechaModificacion: fecha(0) };
      }
      return respuesta("ConsultaEstatusReporteSIAC", { Table: [fila] });
    }
    throw new Error(`Acción SOAP desconocida: ${accion}`);
  }
}

const cacheAreas = new Map<string, string>();
function areaDeServicio(dir: string, clave: string): string {
  if (cacheAreas.size === 0) {
    for (const a of ["109", "105", "106", "14", "19", "82", "123"]) {
      const j = leerJson(dir, `srv_${a}.json`) as { Table?: { claveServicio: number }[] };
      for (const s of j.Table ?? []) cacheAreas.set(String(s.claveServicio), a);
    }
  }
  return cacheAreas.get(clave) ?? "";
}
