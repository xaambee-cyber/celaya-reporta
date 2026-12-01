// Centro de mando: la otra mitad del problema. La app es para el vecino; esto es para
// quien atiende. Página web (puente/publico/centro) + API de solo lectura bajo /api/centro.
//
// Reglas:
//  - Solo lectura. El SIAC sigue siendo la fuente de verdad: aquí no se cambia ningún estatus.
//  - Nunca hay datos personales: el puente no los guarda (se borran al obtener folio).
//  - La fila de atención la ordenan reglas fijas (centro/prioridad.ts), no la IA.
//  - Acceso con una clave (CENTRO_CLAVE) que crea una sesión firmada de 12 h.
import { createHmac, timingSafeEqual } from "node:crypto";
import { existsSync, readdirSync, readFileSync, statSync } from "node:fs";
import { extname, join } from "node:path";
import { gzipSync } from "node:zlib";
import type { FastifyInstance, FastifyReply, FastifyRequest } from "fastify";
import type { Contexto } from "../contexto.js";
import { calcularPrioridad, metros, type Prioridad } from "../centro/prioridad.js";
import { incidencia } from "../ia/taxonomia.js";
import { ESTATUS } from "../siac/estatus.js";
import { ErrorHttp } from "./comun.js";

const COOKIE = "centro";
const DURACION_MS = 12 * 3_600_000;
const TIPOS: Record<string, string> = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".svg": "image/svg+xml",
  ".json": "application/json; charset=utf-8",
  ".ttf": "font/ttf",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".webp": "image/webp",
  ".ico": "image/x-icon",
};
const CSP = [
  "default-src 'none'",
  "script-src 'self'",
  // Estilos en línea permitidos (colores por categoría); los scripts siguen solo propios.
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: blob:",
  "font-src 'self'",
  "connect-src 'self'",
  "base-uri 'none'",
  "form-action 'self'",
  "frame-ancestors 'none'",
].join("; ");

interface Archivo {
  cuerpo: Buffer;
  gz: Buffer | null;
  tipo: string;
}

/** Carga la carpeta de la página en memoria (son pocos KB) con su versión comprimida. */
function cargarCarpeta(dir: string): Map<string, Archivo> {
  const m = new Map<string, Archivo>();
  if (!existsSync(dir)) return m;
  const recorrer = (d: string, prefijo: string) => {
    for (const nombre of readdirSync(d)) {
      const ruta = join(d, nombre);
      if (statSync(ruta).isDirectory()) recorrer(ruta, `${prefijo}${nombre}/`);
      else {
        const cuerpo = readFileSync(ruta);
        const tipo = TIPOS[extname(nombre).toLowerCase()] ?? "application/octet-stream";
        const comprimible = /text|json|svg|font\/ttf/.test(tipo);
        m.set(prefijo + nombre, { cuerpo, gz: comprimible ? gzipSync(cuerpo, { level: 9 }) : null, tipo });
      }
    }
  };
  recorrer(dir, "");
  return m;
}

/** Calles de OpenStreetMap en forma compacta para dibujar el mapa de la ciudad. */
function callesCompactas(archivo: string): Archivo | null {
  if (!existsSync(archivo)) return null;
  const osm = JSON.parse(readFileSync(archivo, "utf8")) as { fuente: string; calles: { n: string; p: number[] }[] };
  // Zona urbana de Celaya: lo de fuera solo ensucia el mapa y pesa.
  const dentro = (lat: number, lng: number) => lat > 20.455 && lat < 20.6 && lng > -100.9 && lng < -100.73;
  const calles: [string, number[]][] = [];
  for (const c of osm.calles) {
    const p: number[] = [];
    for (let i = 0; i < c.p.length; i += 2) {
      const lat = c.p[i]!;
      const lng = c.p[i + 1]!;
      if (!dentro(lat, lng)) continue;
      p.push(Math.round(lat * 1e5), Math.round(lng * 1e5));
    }
    if (p.length >= 4) calles.push([c.n, p]);
  }
  const cuerpo = Buffer.from(JSON.stringify({ fuente: osm.fuente, escala: 1e5, calles }));
  return { cuerpo, gz: gzipSync(cuerpo, { level: 9 }), tipo: TIPOS[".json"]! };
}

function enviar(req: FastifyRequest, res: FastifyReply, a: Archivo, cache: string) {
  const acepta = String(req.headers["accept-encoding"] ?? "");
  res.header("Content-Type", a.tipo).header("Cache-Control", cache).header("Vary", "Accept-Encoding");
  if (a.tipo.startsWith("text/html")) res.header("Content-Security-Policy", CSP);
  if (a.gz && /\bgzip\b/.test(acepta)) return res.header("Content-Encoding", "gzip").send(a.gz);
  return res.send(a.cuerpo);
}

// ───────────── sesión

function firmar(secreto: Buffer, carga: string): string {
  return createHmac("sha256", secreto).update(`centro:${carga}`).digest("base64url");
}

export function crearSesion(secreto: Buffer, ahora = Date.now()): string {
  const carga = Buffer.from(JSON.stringify({ exp: ahora + DURACION_MS })).toString("base64url");
  return `${carga}.${firmar(secreto, carga)}`;
}

export function sesionValida(secreto: Buffer, valor: string | undefined, ahora = Date.now()): boolean {
  if (!valor) return false;
  const [carga, firma] = valor.split(".");
  if (!carga || !firma) return false;
  const esperada = Buffer.from(firmar(secreto, carga));
  const dada = Buffer.from(firma);
  if (esperada.length !== dada.length || !timingSafeEqual(esperada, dada)) return false;
  try {
    const { exp } = JSON.parse(Buffer.from(carga, "base64url").toString("utf8")) as { exp: number };
    return typeof exp === "number" && exp > ahora;
  } catch {
    return false;
  }
}

function leerCookie(req: FastifyRequest, nombre: string): string | undefined {
  const c = String(req.headers.cookie ?? "");
  for (const parte of c.split(";")) {
    const [k, ...v] = parte.trim().split("=");
    if (k === nombre) return decodeURIComponent(v.join("="));
  }
  return undefined;
}

function claveCorrecta(esperada: string, dada: string): boolean {
  const a = createHmac("sha256", "comparar").update(esperada).digest();
  const b = createHmac("sha256", "comparar").update(dada).digest();
  return timingSafeEqual(a, b);
}

// ───────────── datos

const MENORES = new Set(["de", "del", "la", "las", "los", "el", "y", "e", "en", "a"]);
/** "LOS PORTONES" → "Los Portones": el catálogo del SIAC viene en mayúsculas. */
export function nombrePropio(t: string | null | undefined): string | null {
  if (!t) return null;
  if (t !== t.toUpperCase()) return t;
  return t
    .toLowerCase()
    .split(/\s+/)
    .map((w, i) => (i > 0 && MENORES.has(w) ? w : w.charAt(0).toUpperCase() + w.slice(1)))
    .join(" ");
}
const calleBonita = (c: string | null) => (!c || /^sin nombre$/i.test(c.trim()) ? "Calle sin nombre" : c);

const PERIODOS: Record<string, number | null> = { hoy: 1, "7d": 7, "30d": 30, todo: null };

interface FilaCentro {
  id: string;
  folio_siac: string | null;
  estado_local: string;
  estatus_siac: number | null;
  estatus_texto: string | null;
  taxonomia_id: string;
  area_clave: number | null;
  area: string | null;
  servicio: string | null;
  colonia_nombre: string | null;
  calle: string | null;
  entre1: string | null;
  entre2: string | null;
  lat: number;
  lng: number;
  plazo_dias: number | null;
  confianza_ia: number | null;
  corregido: boolean;
  cluster_id: string | null;
  vecinos: number;
  creado: Date;
  actualizado: Date;
  token_publico: string;
  descripcion: string | null;
  con_foto: boolean;
}

/** Lo que ve el centro de mando de un punto del mapa (un problema, aunque lo reporten varios). */
export interface Punto {
  id: string;
  folio: string | null;
  incidenciaId: string;
  incidencia: string;
  grupo: string;
  area: string;
  servicio: string | null;
  colonia: string | null;
  calle: string | null;
  lat: number;
  lng: number;
  estatus: number | null;
  estatusTexto: string;
  estadoLocal: string;
  vecinos: number;
  creado: string;
  conFoto: boolean;
  prioridad: Prioridad;
}

function estatusTexto(r: Pick<FilaCentro, "estatus_siac" | "estatus_texto" | "estado_local">): string {
  if (r.estatus_siac && r.estatus_siac in ESTATUS) return ESTATUS[r.estatus_siac as 1 | 2 | 3 | 4].texto;
  return r.estatus_texto ?? ({ enviando: "Enviando al SIAC", verificando: "Verificando con el SIAC", fallido: "No se pudo enviar", esperando_clave: "Esperando clave del SIAC" } as Record<string, string>)[r.estado_local] ?? r.estado_local;
}

async function cargarFilas(ctx: Contexto, desde: Date | null, areaClave: number | null): Promise<FilaCentro[]> {
  const cond: string[] = [];
  const params: unknown[] = [];
  if (desde) {
    params.push(desde);
    cond.push(`r.creado >= $${params.length}`);
  }
  if (areaClave != null) {
    params.push(areaClave);
    cond.push(`r.area_clave = $${params.length}`);
  }
  return ctx.db.q<FilaCentro>(
    `SELECT r.id, r.folio_siac, r.estado_local, r.estatus_siac, r.estatus_texto, r.taxonomia_id, r.area_clave,
            a.nombre_limpio AS area, s.servicio, r.colonia_nombre, r.calle, r.entre1, r.entre2, r.lat, r.lng,
            r.plazo_dias, r.confianza_ia, r.corregido, r.cluster_id, COALESCE(c.num_reportes, 1)::int AS vecinos,
            r.creado, r.actualizado, r.token_publico, r.descripcion,
            EXISTS (SELECT 1 FROM evidencia e WHERE e.reporte_id = r.id AND e.expira > now()) AS con_foto
       FROM reporte r
       LEFT JOIN catalogo_area a ON a.clave = r.area_clave
       LEFT JOIN catalogo_servicio s ON s.clave = r.servicio_clave
       LEFT JOIN cluster c ON c.id = r.cluster_id
      ${cond.length ? "WHERE " + cond.join(" AND ") : ""}
      ORDER BY r.creado ASC
      LIMIT 5000`,
    params,
  );
}

/** Un punto por problema: los reportes del mismo cluster se juntan en el más antiguo. */
export function armarPuntos(filas: FilaCentro[], ahora = new Date()): Punto[] {
  const porProblema = new Map<string, FilaCentro>();
  for (const f of filas) {
    const k = f.cluster_id ?? f.id;
    if (!porProblema.has(k)) porProblema.set(k, f);
  }
  const unicos = [...porProblema.values()];
  return unicos.map((f) => {
    const inc = incidencia(f.taxonomia_id);
    const abiertos = (x: FilaCentro) => x.estatus_siac !== 3 && x.estatus_siac !== 4;
    const cercanos = abiertos(f)
      ? unicos.filter((o) => o !== f && o.taxonomia_id === f.taxonomia_id && abiertos(o) && metros(f.lat, f.lng, o.lat, o.lng) < 250).length
      : 0;
    const prioridad = calcularPrioridad(
      {
        plazoDias: f.plazo_dias,
        urgenciaBase: (inc?.urgenciaBase as "baja" | "media" | "alta") ?? "media",
        vecinos: f.vecinos,
        cercanosMismoTipo: cercanos,
        calle: f.calle,
        creado: new Date(f.creado),
        estatus: f.estatus_siac ?? (f.folio_siac ? 1 : null),
      },
      ahora,
    );
    return {
      id: f.id,
      folio: f.folio_siac,
      incidenciaId: f.taxonomia_id,
      incidencia: inc?.nombre ?? f.taxonomia_id,
      grupo: inc?.grupo ?? "Otros",
      area: f.area ?? (f.area_clave === 157 ? "Baches" : "Sin área"),
      servicio: f.servicio,
      colonia: nombrePropio(f.colonia_nombre),
      calle: calleBonita(f.calle),
      lat: f.lat,
      lng: f.lng,
      estatus: f.estatus_siac,
      estatusTexto: estatusTexto(f),
      estadoLocal: f.estado_local,
      vecinos: f.vecinos,
      creado: new Date(f.creado).toISOString(),
      conFoto: f.con_foto,
      prioridad,
    };
  });
}

function percentil(v: number[], p: number): number | null {
  if (!v.length) return null;
  const s = [...v].sort((a, b) => a - b);
  return s[Math.min(s.length - 1, Math.floor((p / 100) * s.length))]!;
}

async function resumen(ctx: Contexto, periodo: string, areaClave: number | null) {
  const dias = PERIODOS[periodo] ?? 7;
  const ahora = new Date();
  const desde = dias ? new Date(ahora.getTime() - dias * 86_400_000) : null;
  const filas = await cargarFilas(ctx, desde, areaClave);
  const puntos = armarPuntos(filas, ahora);
  const abiertos = puntos.filter((p) => p.prioridad.abierto);
  const hoy = new Date(ahora.getTime() - 6 * 3_600_000).toISOString().slice(0, 10);
  const esHoy = (iso: string) => new Date(new Date(iso).getTime() - 6 * 3_600_000).toISOString().slice(0, 10) === hoy;

  // Del "Enviar" del vecino al folio del SIAC.
  const tiempos = await ctx.db.q<{ s: number }>(
    `SELECT EXTRACT(EPOCH FROM (min(e.fecha) - r.creado))::float AS s
       FROM reporte r JOIN reporte_evento e ON e.reporte_id = r.id AND e.origen = 'siac' AND e.estatus = 1
      ${desde ? "WHERE r.creado >= $1" : ""} GROUP BY r.id, r.creado`,
    desde ? [desde] : [],
  );
  const ia = await ctx.db.q<{ proveedor: string; modelo: string; etapa: string; latencia_ms: number; costo_usd: number | null; error: string | null }>(
    `SELECT proveedor, modelo, etapa, latencia_ms, costo_usd, error FROM clasificacion_ia ${desde ? "WHERE creada >= $1" : ""}`,
    desde ? [desde] : [],
  );
  const correcciones = await ctx.db.q<{ campo: string; ia: string | null; final: string | null; n: number }>(
    `SELECT c.campo, c.ia, c.final, count(*)::int AS n FROM correccion c JOIN reporte r ON r.id = c.reporte_id
      ${desde ? "WHERE r.creado >= $1" : ""} GROUP BY 1, 2, 3 ORDER BY 4 DESC LIMIT 6`,
    desde ? [desde] : [],
  );
  const encuestas = await ctx.db.q<{ rapidez: string; calidad: string; atencion: string }>(
    `SELECT e.rapidez, e.calidad, e.atencion FROM encuesta e JOIN reporte r ON r.id = e.reporte_id ${desde ? "WHERE r.creado >= $1" : ""}`,
    desde ? [desde] : [],
  );
  const actividad = await ctx.db.q<{ fecha: Date; texto: string; origen: string; estatus: number | null; reporte_id: string; taxonomia_id: string; colonia_nombre: string | null; folio_siac: string | null }>(
    `SELECT e.fecha, e.texto, e.origen, e.estatus, r.id AS reporte_id, r.taxonomia_id, r.colonia_nombre, r.folio_siac
       FROM reporte_evento e JOIN reporte r ON r.id = e.reporte_id
      ${areaClave != null ? "WHERE r.area_clave = $1" : ""}
      ORDER BY e.fecha DESC, e.id DESC LIMIT 30`,
    areaClave != null ? [areaClave] : [],
  );

  // Por dependencia.
  const deps = new Map<string, { area: string; areaClave: number | null; total: number; abiertos: number; vencidos: number; enProceso: number; resueltos: number; vecinos: number }>();
  for (const p of puntos) {
    const f = filas.find((x) => x.id === p.id)!;
    const d = deps.get(p.area) ?? { area: p.area, areaClave: f.area_clave, total: 0, abiertos: 0, vencidos: 0, enProceso: 0, resueltos: 0, vecinos: 0 };
    d.total++;
    d.vecinos += p.vecinos;
    if (p.prioridad.abierto) d.abiertos++;
    if (p.prioridad.vencido) d.vencidos++;
    if (p.estatus === 2) d.enProceso++;
    if (p.estatus === 3) d.resueltos++;
    deps.set(p.area, d);
  }

  const principales = ia.filter((x) => x.etapa === "principal");
  const latencias = principales.filter((x) => !x.error).map((x) => x.latencia_ms);
  const conIa = filas.filter((f) => f.confianza_ia != null);
  const sinCambios = conIa.filter((f) => !f.corregido).length;
  const conteo = (campo: "rapidez" | "calidad" | "atencion") => {
    const m: Record<string, number> = {};
    for (const e of encuestas) m[e[campo]] = (m[e[campo]] ?? 0) + 1;
    return m;
  };
  const modelos: Record<string, number> = {};
  for (const x of ia) modelos[`${x.proveedor}/${x.modelo}`] = (modelos[`${x.proveedor}/${x.modelo}`] ?? 0) + 1;

  return {
    generado: ahora.toISOString(),
    periodo: dias ? periodo : "todo",
    siac: { modo: ctx.cfg.SIAC_MODO, pruebas: ctx.cfg.modoPruebaSiac },
    kpis: {
      reportes: filas.length,
      reportesHoy: filas.filter((f) => esHoy(new Date(f.creado).toISOString())).length,
      problemas: puntos.length,
      abiertos: abiertos.length,
      vencidos: abiertos.filter((p) => p.prioridad.vencido).length,
      enProceso: puntos.filter((p) => p.estatus === 2).length,
      resueltos: puntos.filter((p) => p.estatus === 3).length,
      // Vecinos que se sumaron a un problema ya reportado en vez de abrir otro folio.
      duplicadosEvitados: puntos.reduce((s, p) => s + Math.max(0, p.vecinos - 1), 0),
      conFolio: filas.filter((f) => f.folio_siac).length,
      segundosAlFolio: percentil(tiempos.map((t) => t.s).filter((s) => s >= 0), 50),
    },
    ia: {
      clasificaciones: principales.length,
      escaladas: ia.filter((x) => x.etapa === "escala").length,
      errores: ia.filter((x) => x.error).length,
      latenciaP50: percentil(latencias, 50),
      latenciaP95: percentil(latencias, 95),
      costoUsd: ia.reduce((s, x) => s + (x.costo_usd ?? 0), 0),
      aceptadasSinCambio: conIa.length ? sinCambios / conIa.length : null,
      enviadosConIa: conIa.length,
      modelos,
      correcciones: correcciones.map((c) => ({
        campo: c.campo,
        ia: c.campo === "incidencia" ? incidencia(c.ia ?? "")?.nombre ?? c.ia : c.ia,
        final: c.campo === "incidencia" ? incidencia(c.final ?? "")?.nombre ?? c.final : c.final,
        n: c.n,
      })),
    },
    satisfaccion: { respuestas: encuestas.length, rapidez: conteo("rapidez"), calidad: conteo("calidad"), atencion: conteo("atencion") },
    dependencias: [...deps.values()].sort((a, b) => b.abiertos - a.abiertos || b.total - a.total),
    fila: abiertos
      .slice()
      .sort((a, b) => b.prioridad.puntaje - a.prioridad.puntaje || Date.parse(a.creado) - Date.parse(b.creado))
      .slice(0, 40),
    puntos,
    actividad: actividad.map((a) => ({
      fecha: new Date(a.fecha).toISOString(),
      texto: a.texto,
      origen: a.origen,
      estatus: a.estatus,
      reporteId: a.reporte_id,
      incidencia: incidencia(a.taxonomia_id)?.nombre ?? a.taxonomia_id,
      grupo: incidencia(a.taxonomia_id)?.grupo ?? "Otros",
      colonia: nombrePropio(a.colonia_nombre),
      folio: a.folio_siac,
    })),
  };
}

async function detalle(ctx: Contexto, id: string) {
  const f = await ctx.db.uno<FilaCentro & { borrador_id: string | null; peticion_enviada: string | null; numero: string | null; maps_url: string }>(
    `SELECT r.*, a.nombre_limpio AS area, s.servicio, COALESCE(c.num_reportes, 1)::int AS vecinos,
            EXISTS (SELECT 1 FROM evidencia e WHERE e.reporte_id = r.id AND e.expira > now()) AS con_foto
       FROM reporte r
       LEFT JOIN catalogo_area a ON a.clave = r.area_clave
       LEFT JOIN catalogo_servicio s ON s.clave = r.servicio_clave
       LEFT JOIN cluster c ON c.id = r.cluster_id
      WHERE r.id = $1`,
    [id],
  );
  if (!f) throw new ErrorHttp(404, "no_encontrado", "No existe ese reporte.");
  const [punto] = armarPuntos([f]);
  const eventos = await ctx.db.q<{ fecha: Date; origen: string; estatus: number | null; texto: string; observaciones: string | null }>(
    "SELECT fecha, origen, estatus, texto, observaciones FROM reporte_evento WHERE reporte_id = $1 ORDER BY fecha, id",
    [id],
  );
  const ia = f.borrador_id
    ? await ctx.db.uno<{ proveedor: string; modelo: string; latencia_ms: number; confianza: number | null; salida: Record<string, unknown> | null }>(
        "SELECT proveedor, modelo, latencia_ms, confianza, salida FROM clasificacion_ia WHERE borrador_id = $1 AND error IS NULL ORDER BY id DESC LIMIT 1",
        [f.borrador_id],
      )
    : undefined;
  const correcciones = await ctx.db.q<{ campo: string; ia: string | null; final: string | null }>("SELECT campo, ia, final FROM correccion WHERE reporte_id = $1", [id]);
  const s = (ia?.salida ?? {}) as { motivo?: string; resumenCuadrilla?: string; riesgos?: string[] };
  return {
    ...punto,
    descripcion: f.descripcion,
    entre1: f.entre1,
    entre2: f.entre2,
    numero: f.numero,
    mapsUrl: f.maps_url,
    paginaCuadrilla: `/e/${f.token_publico}`,
    foto: f.con_foto ? `/e/${f.token_publico}/foto.jpg` : null,
    peticion: f.peticion_enviada,
    ia: ia
      ? { proveedor: ia.proveedor, modelo: ia.modelo, latenciaMs: ia.latencia_ms, confianza: ia.confianza, motivo: s.motivo ?? null, resumenCuadrilla: s.resumenCuadrilla ?? null, riesgos: s.riesgos ?? [] }
      : null,
    correcciones: correcciones.map((c) => ({
      campo: c.campo,
      ia: c.campo === "incidencia" ? incidencia(c.ia ?? "")?.nombre ?? c.ia : c.ia,
      final: c.campo === "incidencia" ? incidencia(c.final ?? "")?.nombre ?? c.final : c.final,
    })),
    eventos: eventos.map((e) => ({ fecha: new Date(e.fecha).toISOString(), origen: e.origen, estatus: e.estatus, texto: e.texto, observaciones: e.observaciones })),
  };
}

function csv(puntos: Punto[]): string {
  const esc = (v: unknown) => {
    const s = v == null ? "" : String(v);
    // Evita que Excel interprete fórmulas (=, +, -, @) en texto que vino de afuera.
    const seguro = /^[=+\-@\t\r]/.test(s) ? `'${s}` : s;
    return /[",\n]/.test(seguro) ? `"${seguro.replace(/"/g, '""')}"` : seguro;
  };
  const cab = ["folio", "incidencia", "dependencia", "servicio", "estatus", "colonia", "calle", "lat", "lng", "vecinos", "puntaje", "vencido", "dias_habiles", "creado"];
  const filas = puntos.map((p) => [p.folio, p.incidencia, p.area, p.servicio, p.estatusTexto, p.colonia, p.calle, p.lat.toFixed(6), p.lng.toFixed(6), p.vecinos, p.prioridad.puntaje, p.prioridad.vencido ? "sí" : "no", p.prioridad.diasHabiles, p.creado]);
  return "﻿" + [cab, ...filas].map((r) => r.map(esc).join(",")).join("\r\n");
}

// ───────────── rutas

export function rutasCentro(app: FastifyInstance, ctx: Contexto, dir: string): void {
  // En producción la página vive en memoria; en desarrollo se relee en cada pedido para iterar el diseño.
  const enMemoria = cargarCarpeta(dir);
  const archivosDe = () => (ctx.cfg.ENTORNO === "produccion" ? enMemoria : cargarCarpeta(dir));
  const calles = callesCompactas(ctx.cfg.OSM_ARCHIVO);
  const clave = ctx.cfg.CENTRO_CLAVE;
  const seguro = ctx.cfg.URL_PUBLICA.startsWith("https://");

  const conSesion = (req: FastifyRequest) => sesionValida(ctx.cfg.secretoTokens, leerCookie(req, COOKIE));
  const exigir = (req: FastifyRequest) => {
    if (!clave) throw new ErrorHttp(503, "centro_apagado", "El centro de mando no está configurado en este servidor.");
    if (!conSesion(req)) throw new ErrorHttp(401, "sin_sesion", "Entra con la clave del centro de mando.");
  };

  app.get("/centro", async (req, res) => {
    if (!conSesion(req)) return res.redirect("/centro/entrar");
    const a = archivosDe().get("index.html");
    return a ? enviar(req, res, a, "no-store") : res.status(404).send("Falta la página del centro de mando");
  });
  app.get("/centro/entrar", async (req, res) => {
    if (conSesion(req)) return res.redirect("/centro");
    const a = archivosDe().get("entrar.html");
    return a ? enviar(req, res, a, "no-store") : res.status(404).send("Falta la página de acceso");
  });
  app.get("/centro/calles.json", async (req, res) => {
    if (!calles) return res.status(404).send({ error: "sin_calles" });
    return enviar(req, res, calles, "public, max-age=86400");
  });
  app.get<{ Params: { "*": string } }>("/centro/*", async (req, res) => {
    const ruta = req.params["*"];
    if (ruta.includes("..") || ruta.endsWith(".html")) return res.status(404).send();
    const a = archivosDe().get(ruta);
    if (!a) return res.status(404).send();
    return enviar(req, res, a, ctx.cfg.ENTORNO === "produccion" ? "public, max-age=3600" : "no-store");
  });

  app.post("/api/centro/entrar", async (req, res) => {
    if (!clave) throw new ErrorHttp(503, "centro_apagado", "El centro de mando no está configurado en este servidor.");
    if (!ctx.limitador.permitir(`centro:${req.ip}`, { maximo: 10, ventanaMs: 15 * 60_000 })) {
      throw new ErrorHttp(429, "demasiadas", "Demasiados intentos. Espera 15 minutos.");
    }
    const dada = String((req.body as { clave?: unknown } | null)?.clave ?? "").trim();
    if (!dada || !claveCorrecta(clave, dada)) throw new ErrorHttp(401, "clave_incorrecta", "Esa clave no es la del centro de mando.");
    const v = crearSesion(ctx.cfg.secretoTokens);
    res.header("Set-Cookie", `${COOKIE}=${v}; Path=/; HttpOnly; SameSite=Strict; Max-Age=${DURACION_MS / 1000}${seguro ? "; Secure" : ""}`);
    return { ok: true };
  });
  app.post("/api/centro/salir", async (_req, res) => {
    res.header("Set-Cookie", `${COOKIE}=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0${seguro ? "; Secure" : ""}`);
    return { ok: true };
  });

  app.get<{ Querystring: { periodo?: string; area?: string } }>("/api/centro/resumen", async (req) => {
    exigir(req);
    const area = req.query.area ? Number(req.query.area) : null;
    return resumen(ctx, req.query.periodo ?? "7d", Number.isFinite(area) ? area : null);
  });
  app.get<{ Params: { id: string } }>("/api/centro/reporte/:id", async (req) => {
    exigir(req);
    if (!/^r_[A-Za-z0-9_-]{6,40}$/.test(req.params.id)) throw new ErrorHttp(404, "no_encontrado", "No existe ese reporte.");
    return detalle(ctx, req.params.id);
  });
  app.get<{ Querystring: { periodo?: string } }>("/api/centro/exportar.csv", async (req, res) => {
    exigir(req);
    const dias = PERIODOS[req.query.periodo ?? "30d"] ?? 30;
    const filas = await cargarFilas(ctx, dias ? new Date(Date.now() - dias * 86_400_000) : null, null);
    return res
      .header("Content-Type", "text/csv; charset=utf-8")
      .header("Content-Disposition", `attachment; filename="celaya-reporta-${new Date().toISOString().slice(0, 10)}.csv"`)
      .send(csv(armarPuntos(filas)));
  });
  app.get("/api/centro/medicion", async (req, res) => {
    exigir(req);
    const a = archivosDe().get("medicion.json");
    if (!a) return res.status(404).send({ error: "sin_medicion" });
    return res.header("Content-Type", a.tipo).send(a.cuerpo);
  });
}
