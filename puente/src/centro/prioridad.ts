// Fila de atención del centro de mando: cuál reporte va primero.
//
// Decisión de diseño: aquí NO interviene la IA. El orden lo dan reglas fijas, públicas
// y auditables, para que cualquier funcionario pueda explicar por qué un reporte va
// antes que otro (y para que el orden no cambie de un día a otro sin que nadie lo decida).
// Cada punto se ve en pantalla como un "por qué".

export interface EntradaPrioridad {
  /** Plazo oficial del servicio en días hábiles (catálogo del SIAC). */
  plazoDias: number | null;
  /** Urgencia base de la incidencia (taxonomía fija, no la IA). */
  urgenciaBase: "baja" | "media" | "alta";
  /** Vecinos que reportaron lo mismo en el mismo punto (incluye al primero). */
  vecinos: number;
  /** Otros reportes abiertos del mismo tipo a menos de 250 m (no sumados al mismo punto). */
  cercanosMismoTipo: number;
  calle: string | null;
  creado: Date;
  /** 1 recibido · 2 en proceso · 3 resuelto · 4 no procede · null aún sin folio. */
  estatus: number | null;
}

export interface Factor {
  texto: string;
  puntos: number;
}

export interface Prioridad {
  puntaje: number;
  nivel: "critica" | "alta" | "media" | "baja";
  factores: Factor[];
  diasHabiles: number;
  /** Días hábiles que faltan para el plazo (negativo = vencido). null si no hay plazo. */
  restan: number | null;
  vencido: boolean;
  abierto: boolean;
}

const BASE = { alta: 40, media: 25, baja: 12 } as const;

/** Vialidades donde un problema afecta a más gente. Solo por el nombre: sin IA ni servicios externos. */
const AVENIDA = /^(av(enida)?\.?|blvd\.?|bulevar|boulevard|eje|carretera|calzada|libramiento|prolongaci[oó]n|paseo|circuito)\b/i;

export function esAvenida(calle: string | null | undefined): boolean {
  return !!calle && AVENIDA.test(calle.trim());
}

/** Días hábiles (lunes a viernes) entre dos fechas, en hora de Celaya. */
export function diasHabilesEntre(desde: Date, hasta: Date): number {
  if (hasta <= desde) return 0;
  const dia = 86_400_000;
  // Celaya: UTC-6 todo el año (México quitó el horario de verano en 2022).
  const local = (d: Date) => new Date(d.getTime() - 6 * 3_600_000);
  const a = local(desde);
  const b = local(hasta);
  let n = 0;
  const cursor = new Date(Date.UTC(a.getUTCFullYear(), a.getUTCMonth(), a.getUTCDate()));
  const fin = Date.UTC(b.getUTCFullYear(), b.getUTCMonth(), b.getUTCDate());
  while (cursor.getTime() < fin) {
    cursor.setTime(cursor.getTime() + dia);
    const s = cursor.getUTCDay();
    if (s !== 0 && s !== 6) n++;
  }
  return n;
}

export function calcularPrioridad(e: EntradaPrioridad, ahora = new Date()): Prioridad {
  const abierto = e.estatus !== 3 && e.estatus !== 4;
  const dias = diasHabilesEntre(e.creado, ahora);
  const restan = e.plazoDias != null ? e.plazoDias - dias : null;
  const vencido = abierto && restan != null && restan < 0;
  if (!abierto) {
    return { puntaje: 0, nivel: "baja", factores: [], diasHabiles: dias, restan, vencido: false, abierto };
  }

  const f: Factor[] = [];
  // 1. Qué tan grave es el tipo de problema. Un plazo oficial de 1 día dice "urgente".
  const base = e.plazoDias != null && e.plazoDias <= 1 ? Math.max(BASE[e.urgenciaBase], BASE.alta) : BASE[e.urgenciaBase];
  f.push({ texto: e.plazoDias != null && e.plazoDias <= 1 ? "Se atiende en 1 día según el catálogo" : `Urgencia ${e.urgenciaBase} del tipo de problema`, puntos: base });

  // 2. Cuánta gente lo está viviendo.
  if (e.vecinos > 1) f.push({ texto: `${e.vecinos} vecinos lo reportaron`, puntos: Math.min(24, (e.vecinos - 1) * 6) });
  if (e.cercanosMismoTipo > 0) f.push({ texto: `${e.cercanosMismoTipo} reporte${e.cercanosMismoTipo === 1 ? "" : "s"} igual${e.cercanosMismoTipo === 1 ? "" : "es"} en la zona`, puntos: Math.min(12, e.cercanosMismoTipo * 4) });

  // 3. El reloj del plazo oficial.
  if (restan != null) {
    if (restan < 0) f.push({ texto: `Vencido hace ${-restan} día${restan === -1 ? "" : "s"} hábil${restan === -1 ? "" : "es"}`, puntos: Math.min(40, 28 + -restan * 3) });
    else if (restan === 0) f.push({ texto: "Vence hoy", puntos: 18 });
    else if (e.plazoDias && restan / e.plazoDias <= 0.34) f.push({ texto: `Vence en ${restan} día${restan === 1 ? "" : "s"} hábil${restan === 1 ? "" : "es"}`, puntos: 10 });
  }

  // 4. Dónde: una avenida principal afecta a más personas.
  if (esAvenida(e.calle)) f.push({ texto: "Sobre una avenida principal", puntos: 8 });

  // 5. Aún sin atender.
  if (e.estatus === 2) f.push({ texto: "Ya está en proceso", puntos: -6 });

  const puntaje = Math.max(1, Math.min(100, f.reduce((s, x) => s + x.puntos, 0)));
  const nivel = puntaje >= 70 ? "critica" : puntaje >= 50 ? "alta" : puntaje >= 30 ? "media" : "baja";
  return { puntaje, nivel, factores: f, diasHabiles: dias, restan, vencido, abierto };
}

/** Distancia aproximada en metros (suficiente a escala de una ciudad). */
export function metros(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const k = 111_320;
  const dx = (lng2 - lng1) * k * Math.cos(((lat1 + lat2) / 2) * (Math.PI / 180));
  const dy = (lat2 - lat1) * k;
  return Math.sqrt(dx * dx + dy * dy);
}
