// Ubicación sin teclear: con el GPS se obtienen calle, "entre calles" y colonia.
// Trabaja en memoria con las calles de OpenStreetMap (datos/osm-celaya.json):
// unos miles de tramos en una cuadrícula de ~220 m responden en microsegundos.
import { existsSync, readFileSync } from "node:fs";
import { distanciaM } from "../util/ids.js";
import { normalizarNombre, parecido } from "../util/texto.js";

export interface DatosOsm {
  generado?: string;
  calles: { n: string; p: number[] }[];
  cruces: { a: string; b: string; lat: number; lng: number }[];
  lugares: { n: string; lat: number; lng: number; tipo: string }[];
}

interface Segmento {
  nombre: string;
  lat1: number;
  lng1: number;
  lat2: number;
  lng2: number;
}

export interface CalleCercana {
  nombre: string;
  distanciaM: number;
  /** Punto de la calle más cercano al reporte. */
  lat: number;
  lng: number;
  /** Dirección de la calle en ese punto (vector unitario en metros: este, norte). */
  dx: number;
  dy: number;
}

export interface ColoniaCatalogo {
  clave: number;
  nombre: string;
  lat: number | null;
  lng: number | null;
}

export interface CandidatoColonia {
  clave: number;
  nombre: string;
  puntaje: number;
}

const CELDA = 0.002;
const M_LAT = 110_540;
const mLng = (lat: number) => 111_320 * Math.cos((lat * Math.PI) / 180);

export class Mapa {
  private grid = new Map<string, Segmento[]>();
  private crucesPorCalle = new Map<string, { otra: string; lat: number; lng: number }[]>();
  readonly lugares: DatosOsm["lugares"];
  readonly totalTramos: number;
  readonly generado: string | null;

  constructor(datos: DatosOsm) {
    this.lugares = datos.lugares;
    this.totalTramos = datos.calles.length;
    this.generado = datos.generado ?? null;
    for (const c of datos.calles) {
      for (let i = 0; i + 3 < c.p.length; i += 2) {
        const s: Segmento = { nombre: c.n, lat1: c.p[i]!, lng1: c.p[i + 1]!, lat2: c.p[i + 2]!, lng2: c.p[i + 3]! };
        const i0 = Math.floor(Math.min(s.lat1, s.lat2) / CELDA);
        const i1 = Math.floor(Math.max(s.lat1, s.lat2) / CELDA);
        const j0 = Math.floor(Math.min(s.lng1, s.lng2) / CELDA);
        const j1 = Math.floor(Math.max(s.lng1, s.lng2) / CELDA);
        for (let a = i0; a <= i1; a++)
          for (let b = j0; b <= j1; b++) {
            const k = `${a},${b}`;
            const l = this.grid.get(k);
            if (l) l.push(s);
            else this.grid.set(k, [s]);
          }
      }
    }
    for (const x of datos.cruces) {
      for (const [esta, otra] of [[x.a, x.b], [x.b, x.a]] as const) {
        const k = normalizarNombre(esta);
        const l = this.crucesPorCalle.get(k) ?? [];
        l.push({ otra, lat: x.lat, lng: x.lng });
        this.crucesPorCalle.set(k, l);
      }
    }
  }

  static cargar(ruta: string): Mapa | null {
    if (!existsSync(ruta)) return null;
    return new Mapa(JSON.parse(readFileSync(ruta, "utf8")) as DatosOsm);
  }

  calleCercana(lat: number, lng: number, maxM = 90): CalleCercana | null {
    const ci = Math.floor(lat / CELDA);
    const cj = Math.floor(lng / CELDA);
    const kx = mLng(lat);
    let mejor: CalleCercana | null = null;
    for (let a = ci - 1; a <= ci + 1; a++)
      for (let b = cj - 1; b <= cj + 1; b++) {
        for (const s of this.grid.get(`${a},${b}`) ?? []) {
          // Plano local en metros centrado en el reporte.
          const x1 = (s.lng1 - lng) * kx, y1 = (s.lat1 - lat) * M_LAT;
          const x2 = (s.lng2 - lng) * kx, y2 = (s.lat2 - lat) * M_LAT;
          const dx = x2 - x1, dy = y2 - y1;
          const l2 = dx * dx + dy * dy || 1e-9;
          const t = Math.max(0, Math.min(1, -(x1 * dx + y1 * dy) / l2));
          const px = x1 + t * dx, py = y1 + t * dy;
          const d = Math.hypot(px, py);
          if (d <= maxM && (!mejor || d < mejor.distanciaM)) {
            const largo = Math.sqrt(l2);
            mejor = { nombre: s.nombre, distanciaM: d, lat: lat + py / M_LAT, lng: lng + px / kx, dx: dx / largo, dy: dy / largo };
          }
        }
      }
    return mejor;
  }

  /** Los dos cruces más cercanos sobre la misma calle, uno a cada lado. */
  entreCalles(calle: CalleCercana, maxM = 700): [string | null, string | null] {
    const cruces = this.crucesPorCalle.get(normalizarNombre(calle.nombre)) ?? [];
    const kx = mLng(calle.lat);
    let antes: { otra: string; t: number } | null = null;
    let despues: { otra: string; t: number } | null = null;
    const propia = normalizarNombre(calle.nombre);
    for (const c of cruces) {
      if (normalizarNombre(c.otra) === propia) continue;
      const x = (c.lng - calle.lng) * kx;
      const y = (c.lat - calle.lat) * M_LAT;
      const d = Math.hypot(x, y);
      if (d > maxM) continue;
      const t = x * calle.dx + y * calle.dy; // avance a lo largo de la calle
      const lateral = Math.abs(x * calle.dy - y * calle.dx);
      if (lateral > 60) continue; // otro tramo con el mismo nombre, lejos
      if (t <= 0 && (!antes || -t < -antes.t)) antes = { otra: c.otra, t };
      if (t > 0 && (!despues || t < despues.t)) despues = { otra: c.otra, t };
    }
    const a = antes?.otra ?? null;
    const b = despues?.otra ?? null;
    return a && b && normalizarNombre(a) === normalizarNombre(b) ? [a, null] : [a, b];
  }

  /** Colonias del catálogo del SIAC más probables para un punto. */
  colonias(lat: number, lng: number, catalogo: ColoniaCatalogo[], n = 3): CandidatoColonia[] {
    const puntajes = new Map<number, CandidatoColonia>();
    const subir = (c: ColoniaCatalogo, p: number) => {
      const prev = puntajes.get(c.clave);
      if (!prev || p > prev.puntaje) puntajes.set(c.clave, { clave: c.clave, nombre: c.nombre, puntaje: Math.round(p * 100) / 100 });
    };
    // 1) Puntos aprendidos de reportes confirmados (el mapa se construye solo).
    for (const c of catalogo) {
      if (c.lat === null || c.lng === null) continue;
      const d = distanciaM(lat, lng, c.lat, c.lng);
      if (d < 1200) subir(c, 0.95 * (1 - d / 1500));
    }
    // 2) Lugares con nombre de OpenStreetMap, comparados contra el catálogo.
    const cerca = this.lugares
      .map((l) => ({ ...l, d: distanciaM(lat, lng, l.lat, l.lng) }))
      .filter((l) => l.d < 2500)
      .sort((a, b) => a.d - b.d)
      .slice(0, 10);
    for (const l of cerca) {
      let mejor: { c: ColoniaCatalogo; s: number } | null = null;
      for (const c of catalogo) {
        const s = parecido(l.n, c.nombre);
        if (s >= 0.72 && (!mejor || s > mejor.s)) mejor = { c, s };
      }
      if (mejor) subir(mejor.c, mejor.s * (1 - l.d / 3000));
    }
    return [...puntajes.values()].sort((a, b) => b.puntaje - a.puntaje).slice(0, n);
  }

  /** Para el modo "ya no estoy ahí": buscar una calle o colonia por nombre. */
  buscar(q: string, catalogo: ColoniaCatalogo[], max = 8): { nombre: string; tipo: "calle" | "colonia"; lat: number; lng: number }[] {
    const nq = normalizarNombre(q);
    if (nq.length < 3) return [];
    const res: { nombre: string; tipo: "calle" | "colonia"; lat: number; lng: number; s: number }[] = [];
    const vistas = new Set<string>();
    for (const segs of this.grid.values()) {
      for (const s of segs) {
        const nn = normalizarNombre(s.nombre);
        if (vistas.has(nn) || !nn.includes(nq)) continue;
        vistas.add(nn);
        res.push({ nombre: s.nombre, tipo: "calle", lat: (s.lat1 + s.lat2) / 2, lng: (s.lng1 + s.lng2) / 2, s: nq.length / nn.length });
      }
    }
    for (const l of this.lugares) {
      const nn = normalizarNombre(l.n);
      if (!nn.includes(nq) || vistas.has("L" + nn)) continue;
      vistas.add("L" + nn);
      res.push({ nombre: l.n, tipo: "colonia", lat: l.lat, lng: l.lng, s: 0.1 + nq.length / nn.length });
    }
    for (const c of catalogo) {
      if (c.lat === null || c.lng === null) continue;
      const nn = normalizarNombre(c.nombre);
      if (!nn.includes(nq) || vistas.has("L" + nn)) continue;
      vistas.add("L" + nn);
      res.push({ nombre: c.nombre, tipo: "colonia", lat: c.lat, lng: c.lng, s: 0.1 + nq.length / nn.length });
    }
    return res.sort((a, b) => b.s - a.s).slice(0, max).map(({ s: _s, ...r }) => r);
  }
}

export interface Ubicacion {
  calle: string | null;
  numero: string;
  entre1: string | null;
  entre2: string | null;
  colonias: CandidatoColonia[];
  distanciaCalleM: number | null;
}

export function ubicar(mapa: Mapa | null, lat: number, lng: number, catalogo: ColoniaCatalogo[]): Ubicacion {
  if (!mapa) return { calle: null, numero: "S/N", entre1: null, entre2: null, colonias: [], distanciaCalleM: null };
  const calle = mapa.calleCercana(lat, lng);
  const [entre1, entre2] = calle ? mapa.entreCalles(calle) : [null, null];
  return {
    calle: calle?.nombre ?? null,
    // OpenStreetMap casi no tiene números en Celaya: "S/N" y la liga del mapa resuelve el resto.
    numero: "S/N",
    entre1,
    entre2,
    colonias: mapa.colonias(lat, lng, catalogo),
    distanciaCalleM: calle ? Math.round(calle.distanciaM) : null,
  };
}
