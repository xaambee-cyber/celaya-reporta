// Sincroniza y LIMPIA los catálogos del SIAC. En pruebas se vio:
//  - tiempoRespuesta sucio: "5    ", "10 DÍ", null
//  - la clave 105 repetida (Parques y Jardines y Ecología)
//  - servicios duplicados (149–152 "Retiro de enjambres")
//  - la colonia 1 es "SELECCIONE UNA COLONIA" y hay nombres repetidos
import type { Db } from "../db/conexion.js";
import { normalizarNombre } from "../util/texto.js";
import type { Area, ClienteSiac, ColoniaCruda, ServicioCrudo } from "./cliente.js";

/** Áreas que son trámites o programas, no incidencias en la calle. */
const AREAS_NO_INCIDENCIA = new Set([19, 82, 123]);

export function limpiarTiempo(v: string | null | undefined): number | null {
  if (v === null || v === undefined) return null;
  const m = /\d+/.exec(String(v));
  if (!m) return null;
  const n = Number(m[0]);
  return n > 0 && n < 365 ? n : null;
}

/** Nombres oficiales, con acentos, de las áreas que el SIAC escribe pegadas ("ReportedeParquesyJardines"). */
const NOMBRES_AREA: Record<string, string> = {
  alumbradopublico: "Alumbrado Público",
  aseopublico: "Aseo Público",
  parquesyjardines: "Parques y Jardines",
  ecologia: "Ecología",
  baches: "Baches",
  transportepublico: "Transporte Público",
  transitoypoliciavial: "Tránsito y Policía Vial",
  institutodelajuventud: "Instituto de la Juventud",
  institutodelamujer: "Instituto de la Mujer",
  desarrolloeconomico: "Desarrollo Económico",
  fiscalizacion: "Fiscalización",
  rastromunicipal: "Rastro Municipal",
  panteones: "Panteones",
  dif: "DIF",
  coordinaciondeeducacion: "Coordinación de Educación",
  participacionciudadana: "Participación Ciudadana",
  coordinaciondeinfraestructura: "Coordinación de Infraestructura",
  desarrollourbano: "Desarrollo Urbano",
  coordinaciondesalud: "Coordinación de Salud",
  coordinacionrural: "Coordinación Rural",
  deporte: "Deporte",
  cultura: "Cultura",
  turismo: "Turismo",
  vivienda: "Vivienda",
};

export function nombreArea(crudo: string): string {
  const clave = crudo
    .replace(/^Reporte\s*de\s*/i, "")
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .replace(/[^a-z]/gi, "")
    .toLowerCase();
  if (NOMBRES_AREA[clave]) return NOMBRES_AREA[clave];
  return crudo
    .replace(/^Reporte\s*de\s*/i, "")
    .replace(/([a-záéíóúñ])([A-ZÁÉÍÓÚÑ])/g, "$1 $2")
    .replace(/\s+/g, " ")
    .trim();
}

export interface CatalogoLimpio {
  areas: { clave: number; nombre: string; nombreLimpio: string }[];
  servicios: {
    clave: number;
    areaClave: number;
    servicio: string;
    descripcion: string | null;
    tiempoDias: number | null;
    direccion: string;
    departamento: string;
    esIncidencia: boolean;
  }[];
  colonias: { clave: number; nombre: string; nombreNorm: string }[];
}

export function limpiarCatalogos(areas: Area[], servicios: Map<number, ServicioCrudo[]>, colonias: ColoniaCruda[]): CatalogoLimpio {
  const porClave = new Map<number, string[]>();
  for (const a of areas) porClave.set(a.claveArea, [...(porClave.get(a.claveArea) ?? []), a.nombre]);
  const areasL = [...porClave.entries()].map(([clave, nombres]) => ({
    clave,
    nombre: nombres.join(" / "),
    nombreLimpio: nombres.map(nombreArea).join(" / "),
  }));

  const serviciosL: CatalogoLimpio["servicios"] = [];
  const vistos = new Set<string>();
  for (const [areaClave, lista] of servicios) {
    for (const s of lista) {
      const nombre = String(s.servicio ?? "").replace(/\s+/g, " ").trim();
      const firma = `${areaClave}|${normalizarNombre(nombre)}|${normalizarNombre(String(s.descripcion ?? ""))}`;
      if (vistos.has(firma)) continue; // 149–152 quedan como uno
      vistos.add(firma);
      serviciosL.push({
        clave: Number(s.claveServicio),
        areaClave,
        servicio: nombre,
        descripcion: String(s.descripcion ?? "").trim() || null,
        tiempoDias: limpiarTiempo(s.tiempoRespuesta),
        direccion: String(s.Direccion ?? "").trim(),
        departamento: String(s.Departamento ?? "").trim(),
        esIncidencia: !AREAS_NO_INCIDENCIA.has(areaClave),
      });
    }
  }

  // Ninguna colonia se descarta: dos claves con el mismo nombre pueden ser lugares
  // distintos (zona urbana y rural). Si el nombre se repite, se distingue con su clave.
  const coloniasL: CatalogoLimpio["colonias"] = [];
  const conteo = new Map<string, number>();
  const validas = colonias
    .map((c) => ({ clave: Number(c.claveColonia), nombre: String(c.Colonia ?? "").replace(/\s+/g, " ").trim() }))
    .filter((c) => c.clave !== 1 && c.nombre && !/SELECCIONE/i.test(c.nombre));
  for (const c of validas) conteo.set(c.nombre.toUpperCase(), (conteo.get(c.nombre.toUpperCase()) ?? 0) + 1);
  for (const c of validas) {
    const repetido = (conteo.get(c.nombre.toUpperCase()) ?? 0) > 1;
    const nombre = repetido ? `${c.nombre} (clave ${c.clave})` : c.nombre;
    coloniasL.push({ clave: c.clave, nombre, nombreNorm: normalizarNombre(c.nombre) });
  }
  coloniasL.sort((a, b) => a.nombre.localeCompare(b.nombre, "es"));
  return { areas: areasL, servicios: serviciosL, colonias: coloniasL };
}

export async function descargarCatalogos(siac: ClienteSiac): Promise<CatalogoLimpio> {
  const areas = await siac.areas();
  const servicios = new Map<number, ServicioCrudo[]>();
  for (const clave of [...new Set(areas.map((a) => a.claveArea))]) {
    servicios.set(clave, await siac.servicios(clave));
  }
  const colonias = await siac.colonias();
  return limpiarCatalogos(areas, servicios, colonias);
}

export async function guardarCatalogos(db: Db, c: CatalogoLimpio): Promise<void> {
  await db.transaccion(async (tx) => {
    await tx.q("UPDATE catalogo_area SET activo = false");
    for (const a of c.areas) {
      await tx.q(
        `INSERT INTO catalogo_area (clave, nombre, nombre_limpio, activo, actualizado) VALUES ($1,$2,$3,true,now())
         ON CONFLICT (clave) DO UPDATE SET nombre=$2, nombre_limpio=$3, activo=true, actualizado=now()`,
        [a.clave, a.nombre, a.nombreLimpio],
      );
    }
    await tx.q("UPDATE catalogo_servicio SET activo = false");
    for (const s of c.servicios) {
      await tx.q(
        `INSERT INTO catalogo_servicio (clave, area_clave, servicio, descripcion, tiempo_dias, direccion, departamento, es_incidencia, activo)
         VALUES ($1,$2,$3,$4,$5,$6,$7,$8,true)
         ON CONFLICT (clave) DO UPDATE SET area_clave=$2, servicio=$3, descripcion=$4, tiempo_dias=$5, direccion=$6, departamento=$7, es_incidencia=$8, activo=true`,
        [s.clave, s.areaClave, s.servicio, s.descripcion, s.tiempoDias, s.direccion, s.departamento, s.esIncidencia],
      );
    }
    await tx.q("UPDATE catalogo_colonia SET activo = false");
    for (const k of c.colonias) {
      await tx.q(
        `INSERT INTO catalogo_colonia (clave, nombre, nombre_norm, activo) VALUES ($1,$2,$3,true)
         ON CONFLICT (clave) DO UPDATE SET nombre=$2, nombre_norm=$3, activo=true`,
        [k.clave, k.nombre, k.nombreNorm],
      );
    }
  });
}

export interface ResumenCatalogo {
  version: string;
  areas: number;
  servicios: number;
  colonias: number;
}

export async function resumenCatalogo(db: Db): Promise<ResumenCatalogo> {
  const r = await db.uno<{ a: number; s: number; c: number; v: string | null }>(
    `SELECT (SELECT count(*) FROM catalogo_area WHERE activo)::int a,
            (SELECT count(*) FROM catalogo_servicio WHERE activo)::int s,
            (SELECT count(*) FROM catalogo_colonia WHERE activo)::int c,
            (SELECT max(actualizado)::text FROM catalogo_area) v`,
  );
  return { version: r?.v ?? "0", areas: r?.a ?? 0, servicios: r?.s ?? 0, colonias: r?.c ?? 0 };
}
