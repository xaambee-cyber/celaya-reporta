// Convierte filas de la base en lo que ven las apps (nunca datos personales).
import type { Contexto } from "../contexto.js";
import { incidencia, servicioDe, type Incidencia } from "../ia/taxonomia.js";

export interface IncidenciaDto {
  id: string;
  nombre: string;
  grupo: string;
  canal: string;
  areaClave: number | null;
  area: string | null;
  servicioClave: number | null;
  servicio: string | null;
  plazoDias: number | null;
  porConfirmar: boolean;
  disponible: boolean;
}

export function claveServicio(ctx: Contexto, inc: Incidencia): number | null {
  const simuladoBaches = ctx.siac.simulado ? String(ctx.siac.simulado.servicioBachesSimulado) : null;
  return servicioDe(inc, ctx.cfg.SIAC_SERVICIO_BACHES ?? simuladoBaches);
}

const cache = new Map<string, { t: number; v: IncidenciaDto }>();

export async function describirIncidencia(ctx: Contexto, id: string): Promise<IncidenciaDto | null> {
  const c = cache.get(id);
  if (c && Date.now() - c.t < 60_000) return c.v;
  const inc = incidencia(id);
  if (!inc) return null;
  const clave = claveServicio(ctx, inc);
  const s = clave
    ? await ctx.db.uno<{ servicio: string; tiempo_dias: number | null }>("SELECT servicio, tiempo_dias FROM catalogo_servicio WHERE clave = $1", [clave])
    : undefined;
  const a = inc.areaClave
    ? await ctx.db.uno<{ nombre_limpio: string }>("SELECT nombre_limpio FROM catalogo_area WHERE clave = $1", [inc.areaClave])
    : undefined;
  const v: IncidenciaDto = {
    id: inc.id,
    nombre: inc.nombre,
    grupo: inc.grupo,
    canal: inc.canal,
    areaClave: inc.areaClave,
    area: a?.nombre_limpio ?? null,
    servicioClave: clave,
    servicio: s?.servicio ?? null,
    // Si el catálogo no trae plazo, se usa el de la taxonomía o el del portal (10 días hábiles).
    plazoDias: s?.tiempo_dias ?? inc.plazoDias ?? (inc.canal === "siac" ? 10 : null),
    porConfirmar: !!inc.porConfirmar,
    // Si el SIAC ya no publica ese servicio en su catálogo (el municipio acotó el del hackathon a
    // Aseo, Alumbrado y Parques y Jardines), no se ofrece: mejor "a mano" que un folio que rebota.
    disponible: inc.canal !== "siac" || (clave !== null && s !== undefined),
  };
  cache.set(id, { t: Date.now(), v });
  return v;
}

export interface FilaReporte {
  id: string;
  folio_siac: string | null;
  estado_local: string;
  estatus_siac: number | null;
  estatus_texto: string | null;
  observaciones: string | null;
  taxonomia_id: string;
  colonia_clave: number | null;
  colonia_nombre: string | null;
  calle: string | null;
  numero: string | null;
  entre1: string | null;
  entre2: string | null;
  descripcion: string | null;
  lat: number;
  lng: number;
  maps_url: string;
  prioridad: string;
  plazo_dias: number | null;
  confianza_ia: number | null;
  token_publico: string;
  creado: Date | string;
  actualizado: Date | string;
  dispositivo_id: string | null;
  cluster_id: string | null;
}

export function iso(d: Date | string | null | undefined): string | null {
  if (!d) return null;
  return (d instanceof Date ? d : new Date(d)).toISOString();
}

export async function presentarReporte(ctx: Contexto, r: FilaReporte, yo: string, conEventos = false) {
  const inc = await describirIncidencia(ctx, r.taxonomia_id);
  const ev = conEventos
    ? await ctx.db.q<{ origen: string; estatus: number | null; texto: string; observaciones: string | null; fecha: Date | string; fecha_siac: Date | string | null }>(
        "SELECT origen, estatus, texto, observaciones, fecha, fecha_siac FROM reporte_evento WHERE reporte_id = $1 ORDER BY fecha, id",
        [r.id],
      )
    : [];
  const encuesta = conEventos
    ? await ctx.db.uno("SELECT 1 AS si FROM encuesta WHERE reporte_id = $1 AND dispositivo_id = $2", [r.id, yo])
    : undefined;
  const foto = conEventos ? await ctx.db.uno("SELECT 1 AS si FROM evidencia WHERE reporte_id = $1", [r.id]) : undefined;
  const otros = r.cluster_id
    ? await ctx.db.uno<{ n: number }>("SELECT num_reportes AS n FROM cluster WHERE id = $1", [r.cluster_id])
    : undefined;
  const creado = new Date(r.creado);
  const vence = r.plazo_dias ? new Date(creado.getTime() + r.plazo_dias * 86_400_000) : null;
  return {
    id: r.id,
    folio: r.folio_siac,
    estado: r.estado_local,
    estatus: r.estatus_siac,
    estatusTexto: r.estatus_texto ?? textoEstado(r.estado_local),
    observaciones: r.observaciones,
    incidencia: inc,
    prioridad: r.prioridad,
    plazoDias: r.plazo_dias,
    venceEstimado: iso(vence),
    vencido: !!vence && vence.getTime() < Date.now() && (r.estatus_siac ?? 1) < 3,
    ubicacion: {
      lat: r.lat,
      lng: r.lng,
      calle: r.calle,
      numero: r.numero,
      entre1: r.entre1,
      entre2: r.entre2,
      coloniaClave: r.colonia_clave,
      colonia: r.colonia_nombre,
      mapsUrl: r.maps_url,
    },
    descripcion: r.descripcion,
    confianzaIa: r.confianza_ia,
    soyDueno: r.dispositivo_id === yo,
    vecinosSumados: Math.max(0, (otros?.n ?? 1) - 1),
    fotoUrl: foto ? `${ctx.cfg.URL_PUBLICA}/e/${r.token_publico}/foto.jpg` : null,
    paginaPublica: `${ctx.cfg.URL_PUBLICA}/e/${r.token_publico}`,
    encuestaRespondida: !!encuesta,
    creado: iso(r.creado),
    actualizado: iso(r.actualizado),
    eventos: ev.map((e) => ({
      origen: e.origen,
      estatus: e.estatus,
      texto: e.texto,
      observaciones: e.observaciones,
      fecha: iso(e.fecha_siac ?? e.fecha),
    })),
  };
}

export function textoEstado(estado: string): string {
  return (
    {
      enviando: "Enviando…",
      enviado: "Recibido",
      verificando: "Verificando con el municipio",
      fallido: "No se pudo enviar",
      esperando_clave: "Guardado: esperando que el municipio habilite este tipo de reporte",
    }[estado] ?? estado
  );
}
