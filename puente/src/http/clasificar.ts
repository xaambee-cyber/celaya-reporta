// POST /v1/clasificar: foto y/o texto + GPS → propuesta completa. NO registra nada
// en el SIAC; solo prepara un borrador que el vecino revisa (y puede editar).
import type { FastifyInstance } from "fastify";
import { z } from "zod";
import type { Contexto } from "../contexto.js";
import { ubicar } from "../geo/mapa.js";
import { prioridad } from "../ia/guardias.js";
import { incidencia } from "../ia/taxonomia.js";
import { LIMITES } from "../seguridad/limites.js";
import { distanciaM, idLargo, ligaMaps } from "../util/ids.js";
import { limpiarEntrada } from "../util/texto.js";
import { esJpeg, MAX_BYTES } from "../evidencias/almacen.js";
import { autenticar, dentroDeCelaya, ErrorHttp, horaCelaya, limitar, validar } from "./comun.js";
import { describirIncidencia } from "./presentar.js";

const entrada = z.object({
  foto: z.string().max(2_100_000).optional(),
  texto: z.string().max(1200).optional(),
  lat: z.number().min(-90).max(90),
  lng: z.number().min(-180).max(180),
  precisionM: z.number().min(0).max(100_000).optional(),
  enElLugar: z.boolean(),
  /** Hora en que se tomó la foto con la cámara de la app (ISO 8601). */
  capturadaEn: z.string().optional(),
  /** La foto se tomó sin señal y se guardó en el teléfono hasta que volvió el internet. */
  diferida: z.boolean().optional(),
});

/** Una foto "del momento": tomada hace menos de 15 minutos (24 h si se guardó sin señal). */
const FRESCURA_MS = 15 * 60_000;
const FRESCURA_DIFERIDA_MS = 24 * 60 * 60_000;

export async function reportesCercanos(ctx: Contexto, lat: number, lng: number, radioM: number, taxonomiaId?: string | null, dias = 30) {
  const dLat = radioM / 110_540;
  const dLng = radioM / (111_320 * Math.cos((lat * Math.PI) / 180));
  const filas = await ctx.db.q<{ id: string; folio_siac: string | null; taxonomia_id: string; estatus_siac: number | null; estado_local: string; lat: number; lng: number; creado: Date }>(
    `SELECT id, folio_siac, taxonomia_id, estatus_siac, estado_local, lat, lng, creado FROM reporte
     WHERE lat BETWEEN $1 AND $2 AND lng BETWEEN $3 AND $4
       AND creado > now() - ($5 || ' days')::interval
       AND (estatus_siac IS NULL OR estatus_siac < 3)
       AND estado_local IN ('enviado','enviando','verificando','esperando_clave')
       AND ($6::text IS NULL OR taxonomia_id = $6)
     ORDER BY creado DESC LIMIT 50`,
    [lat - dLat, lat + dLat, lng - dLng, lng + dLng, String(dias), taxonomiaId ?? null],
  );
  return filas
    .map((f) => ({ ...f, distanciaM: Math.round(distanciaM(lat, lng, f.lat, f.lng)) }))
    .filter((f) => f.distanciaM <= radioM)
    .sort((a, b) => a.distanciaM - b.distanciaM);
}

export function rutasClasificar(app: FastifyInstance, ctx: Contexto): void {
  app.post("/v1/clasificar", { bodyLimit: 3 * 1024 * 1024 }, async (req) => {
    const yo = await autenticar(ctx, req);
    limitar(ctx, `${yo}:clasificar`, LIMITES.clasificar);
    const b = validar(entrada, req.body);
    const texto = limpiarEntrada(b.texto, 600);

    let foto: Buffer | undefined;
    if (b.foto) {
      foto = Buffer.from(b.foto, "base64");
      if (!esJpeg(foto)) throw new ErrorHttp(400, "foto_invalida", "La foto no es válida.");
      if (foto.length > MAX_BYTES) throw new ErrorHttp(413, "muy_grande", "La foto pesa demasiado.");
      const t = b.capturadaEn ? Date.parse(b.capturadaEn) : NaN;
      const limite = b.diferida ? FRESCURA_DIFERIDA_MS : FRESCURA_MS;
      if (!Number.isFinite(t) || t > Date.now() + 5 * 60_000 || Date.now() - t > limite) {
        throw new ErrorHttp(422, "foto_vieja", "La foto debe tomarse en este momento con la cámara de la app.");
      }
    }
    if (!foto && texto.length < 4) throw new ErrorHttp(400, "sin_datos", "Toma una foto o describe el problema.");
    if (!dentroDeCelaya(b.lat, b.lng)) throw new ErrorHttp(422, "fuera_de_celaya", "La ubicación está fuera de Celaya. Este servicio es solo para el municipio.");

    const ubic = ubicar(ctx.mapa, b.lat, b.lng, ctx.colonias());
    const c = await ctx.ia.clasificar({
      fotoJpeg: foto,
      texto,
      horaLocal: horaCelaya(),
      colonia: ubic.colonias[0]?.nombre,
      enElLugar: b.enElLugar,
    });
    const d = c.decision;

    const borradorId = idLargo("b");
    let evidenciaId: string | null = null;
    if (foto && d.usarFoto) {
      evidenciaId = idLargo("e").replace(/[^A-Za-z0-9_-]/g, "");
      const g = ctx.almacen.guardar(evidenciaId, foto);
      await ctx.db.q(
        "INSERT INTO evidencia (id, borrador_id, ruta, sha256, bytes, difuminada, alerta_autenticidad, expira) VALUES ($1,$2,$3,$4,$5,true,$6, now() + ($7 || ' days')::interval)",
        [evidenciaId, borradorId, g.ruta, g.sha256, g.bytes, d.alertaAutenticidad, String(ctx.cfg.EVIDENCIAS_DIAS)],
      );
    }

    const inc = d.incidenciaId ? await describirIncidencia(ctx, d.incidenciaId) : null;
    const alternativas = (await Promise.all(d.alternativas.map((id) => describirIncidencia(ctx, id)))).filter((x) => x !== null);
    const cercanos = d.incidenciaId && incidencia(d.incidenciaId)?.canal === "siac" ? await reportesCercanos(ctx, b.lat, b.lng, 40, d.incidenciaId) : [];

    const propuesta = {
      borradorId,
      tipo: d.tipo,
      mensaje: d.mensaje,
      incidencia: inc,
      alternativas,
      confianza: Math.round(d.confianza * 100) / 100,
      urgencia: d.urgencia,
      prioridad: d.incidenciaId ? prioridad(d.incidenciaId, d.urgencia, d.riesgos) : d.urgencia,
      riesgos: d.riesgos,
      motivo: d.motivo,
      resumenCuadrilla: d.resumenCuadrilla,
      guia: d.guia,
      alertaEmergencia: d.alertaEmergencia,
      requiereConfirmacion: d.requiereConfirmacion,
      fotoAdjunta: !!evidenciaId,
      ubicacion: {
        lat: b.lat,
        lng: b.lng,
        precisionM: b.precisionM ?? null,
        calle: ubic.calle,
        numero: ubic.numero,
        entre1: ubic.entre1,
        entre2: ubic.entre2,
        colonias: ubic.colonias,
        mapsUrl: ligaMaps(b.lat, b.lng),
      },
      cercanos: await Promise.all(
        cercanos.slice(0, 3).map(async (r) => ({
          reporteId: r.id,
          folio: r.folio_siac,
          distanciaM: r.distanciaM,
          estatus: r.estatus_siac,
          incidencia: (await describirIncidencia(ctx, r.taxonomia_id))?.nombre ?? r.taxonomia_id,
        })),
      ),
      ia: { proveedor: c.proveedor, modelo: c.modelo, latenciaMs: c.latenciaMs, degradada: c.degradada, simulada: c.proveedor === "simulado" },
    };

    await ctx.db.q(
      "INSERT INTO borrador (id, dispositivo_id, texto, lat, lng, precision_m, en_el_lugar, propuesta, evidencia_id, expira) VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9, now() + interval '24 hours')",
      [borradorId, yo, texto || null, b.lat, b.lng, b.precisionM ?? null, b.enElLugar, JSON.stringify(propuesta), evidenciaId],
    );
    for (const l of c.llamadas) {
      await ctx.db.q(
        `INSERT INTO clasificacion_ia (borrador_id, etapa, proveedor, modelo, version_prompt, confianza, latencia_ms, tokens_entrada, tokens_salida, costo_usd, salida, error)
         VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12)`,
        [borradorId, l.etapa, l.proveedor, l.modelo, l.versionPrompt, l.confianza, l.latenciaMs, l.tokensEntrada ?? null, l.tokensSalida ?? null, l.costoUsd ?? null, l.salida ? JSON.stringify(l.salida) : null, l.error ?? null],
      );
    }
    return propuesta;
  });
}
