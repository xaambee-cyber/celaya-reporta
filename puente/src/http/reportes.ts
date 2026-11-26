// Reportes: enviar (con llave única), mis reportes, detalle, sumarse y encuesta.
import type { FastifyInstance } from "fastify";
import { z } from "zod";
import type { Contexto } from "../contexto.js";
import { prioridad } from "../ia/guardias.js";
import { redactarPeticion } from "../ia/peticion.js";
import { incidencia, type Urgencia } from "../ia/taxonomia.js";
import { cifrar } from "../seguridad/cifrado.js";
import { LIMITES } from "../seguridad/limites.js";
import { enviarReporte } from "../tareas/envio-siac.js";
import { consultarYa } from "../tareas/sondeo.js";
import { idCorto, idLargo, ligaMaps } from "../util/ids.js";
import { limpiarEntrada } from "../util/texto.js";
import { autenticar, dentroDeCelaya, ErrorHttp, limitar, validar } from "./comun.js";
import { reportesCercanos } from "./clasificar.js";
import { claveServicio, describirIncidencia, presentarReporte, type FilaReporte } from "./presentar.js";

const nuevo = z.object({
  idempotencia: z.string().min(8).max(64),
  borradorId: z.string().max(64).optional(),
  incidenciaId: z.string().max(40),
  coloniaClave: z.number().int().positive(),
  calle: z.string().min(1).max(120),
  numero: z.string().max(20).optional(),
  entre1: z.string().max(120).optional(),
  entre2: z.string().max(120).optional(),
  descripcion: z.string().max(600).optional(),
  lat: z.number(),
  lng: z.number(),
  precisionM: z.number().optional(),
  enElLugar: z.boolean(),
  contacto: z
    .object({
      nombre: z.string().max(120).optional(),
      domicilio: z.string().max(200).optional(),
      telefono: z.string().max(20).optional(),
      correo: z.string().max(120).optional(),
    })
    .optional(),
});

const encuestaEsq = z.object({
  rapidez: z.enum(["Rapido", "Lento"]),
  calidad: z.enum(["Excelente", "Satisfactoria", "Regular", "Puede ser mejor", "Inadecuada"]),
  atencion: z.enum(["Excelente", "Satisfactoria", "Regular", "Puede mejorar", "Inadecuado"]),
});

const COLS = `id, folio_siac, estado_local, estatus_siac, estatus_texto, observaciones, taxonomia_id, colonia_clave, colonia_nombre, calle, numero,
  entre1, entre2, descripcion, lat, lng, maps_url, prioridad, plazo_dias, confianza_ia, token_publico, creado, actualizado, dispositivo_id, cluster_id`;

async function puedeVer(ctx: Contexto, id: string, yo: string): Promise<FilaReporte> {
  const r = await ctx.db.uno<FilaReporte>(
    `SELECT ${COLS} FROM reporte WHERE id = $1 AND (dispositivo_id = $2 OR EXISTS (SELECT 1 FROM suscripcion s WHERE s.reporte_id = reporte.id AND s.dispositivo_id = $2))`,
    [id, yo],
  );
  // Mismo mensaje para "no existe" y "no es tuyo": no se revela qué folios existen.
  if (!r) throw new ErrorHttp(404, "no_encontrado", "No encontramos ese reporte en tu teléfono.");
  return r;
}

interface PropuestaGuardada {
  incidencia: { id: string } | null;
  confianza: number;
  urgencia: Urgencia;
  riesgos: string[];
  resumenCuadrilla: string;
  ubicacion: { calle: string | null; colonias: { clave: number }[] };
}

export function rutasReportes(app: FastifyInstance, ctx: Contexto): void {
  app.post("/v1/reportes", async (req) => {
    const yo = await autenticar(ctx, req);
    const b = validar(nuevo, req.body);

    // Llave única: si la app reintenta (se cayó la señal), se devuelve el mismo reporte.
    const previo = await ctx.db.uno<FilaReporte>(`SELECT ${COLS} FROM reporte WHERE idempotencia = $1`, [b.idempotencia]);
    if (previo) {
      if (previo.dispositivo_id !== yo) throw new ErrorHttp(409, "idempotencia", "Llave repetida.");
      return presentarReporte(ctx, previo, yo, true);
    }
    limitar(ctx, `${yo}:reportar`, LIMITES.reportar);

    const inc = incidencia(b.incidenciaId);
    if (!inc || inc.canal !== "siac") throw new ErrorHttp(400, "incidencia_invalida", "Ese tipo de problema no lo recibe el sistema del municipio.");
    if (!dentroDeCelaya(b.lat, b.lng)) throw new ErrorHttp(422, "fuera_de_celaya", "La ubicación está fuera de Celaya.");
    const colonia = await ctx.db.uno<{ clave: number; nombre: string; lat: number | null }>("SELECT clave, nombre, lat FROM catalogo_colonia WHERE clave = $1 AND activo", [b.coloniaClave]);
    if (!colonia) throw new ErrorHttp(400, "colonia_invalida", "Elige una colonia de la lista.");

    let prop: PropuestaGuardada | null = null;
    let evidenciaId: string | null = null;
    if (b.borradorId) {
      const bo = await ctx.db.uno<{ propuesta: PropuestaGuardada | string; evidencia_id: string | null }>(
        "SELECT propuesta, evidencia_id FROM borrador WHERE id = $1 AND dispositivo_id = $2 AND expira > now()",
        [b.borradorId, yo],
      );
      if (bo) {
        prop = typeof bo.propuesta === "string" ? (JSON.parse(bo.propuesta) as PropuestaGuardada) : bo.propuesta;
        evidenciaId = bo.evidencia_id;
      }
    }

    const iaIncidencia = prop?.incidencia?.id ?? null;
    const mismaQueIa = iaIncidencia === inc.id;
    const desc = limpiarEntrada(b.descripcion, 600);
    const calle = limpiarEntrada(b.calle, 120);
    const prior = prioridad(inc.id, mismaQueIa ? (prop?.urgencia ?? null) : null, mismaQueIa ? (prop?.riesgos ?? []) : []);
    const id = idLargo("r");
    const token = idCorto(10);
    const mapsUrl = ligaMaps(b.lat, b.lng);
    const servicio = claveServicio(ctx, inc);
    const descripcionInc = await describirIncidencia(ctx, inc.id);

    const peticion = redactarPeticion({
      nombreIncidencia: inc.nombre,
      resumenCuadrilla: mismaQueIa ? (prop?.resumenCuadrilla ?? inc.nombre) : inc.nombre,
      notaVecino: desc,
      confianzaIa: mismaQueIa ? (prop?.confianza ?? null) : null,
      prioridad: prior,
      mapsUrl,
      fotoUrl: evidenciaId ? `${ctx.cfg.URL_PUBLICA}/e/${token}` : null,
      enElLugar: b.enElLugar,
      prefijoPrueba: ctx.cfg.modoPruebaSiac ? "PRUEBA TECNICA - NO ATENDER" : null,
      max: ctx.cfg.PETICION_MAX,
    });

    // Un bache, un reporte: si ya hay uno igual a menos de 40 m, se agrupan.
    const igual = (await reportesCercanos(ctx, b.lat, b.lng, 40, inc.id))[0];
    const estadoInicial = servicio === null ? "esperando_clave" : "enviando";
    const contacto = b.contacto && Object.values(b.contacto).some((v) => v && v.trim()) ? cifrar(ctx.cfg.claveCifrado, JSON.stringify(b.contacto)) : null;

    await ctx.db.transaccion(async (tx) => {
      let clusterId: string | null = null;
      if (igual) {
        const g = await tx.uno<{ cluster_id: string | null; folio_siac: string | null }>("SELECT cluster_id, folio_siac FROM reporte WHERE id = $1", [igual.id]);
        clusterId = g?.cluster_id ?? idLargo("c");
        if (!g?.cluster_id) {
          await tx.q("INSERT INTO cluster (id, taxonomia_id, lat, lng, num_reportes, folio_principal) VALUES ($1,$2,$3,$4,1,$5)", [clusterId, inc.id, igual.lat, igual.lng, g?.folio_siac ?? null]);
          await tx.q("UPDATE reporte SET cluster_id = $2 WHERE id = $1", [igual.id, clusterId]);
        }
        await tx.q("UPDATE cluster SET num_reportes = num_reportes + 1 WHERE id = $1", [clusterId]);
      }
      await tx.q(
        `INSERT INTO reporte (id, dispositivo_id, idempotencia, borrador_id, estado_local, taxonomia_id, area_clave, servicio_clave, colonia_clave, colonia_nombre,
           calle, numero, entre1, entre2, descripcion, lat, lng, precision_m, en_el_lugar, maps_url, peticion_enviada, prioridad, plazo_dias, confianza_ia,
           corregido, cluster_id, token_publico)
         VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17,$18,$19,$20,$21,$22,$23,$24,$25,$26,$27)`,
        [
          id, yo, b.idempotencia, b.borradorId ?? null, estadoInicial, inc.id, inc.areaClave, servicio, colonia.clave, colonia.nombre,
          calle, limpiarEntrada(b.numero, 20) || "S/N", limpiarEntrada(b.entre1, 120) || null, limpiarEntrada(b.entre2, 120) || null, desc || null,
          b.lat, b.lng, b.precisionM ?? null, b.enElLugar, mapsUrl, peticion, prior, descripcionInc?.plazoDias ?? null,
          mismaQueIa ? (prop?.confianza ?? null) : null, !!iaIncidencia && !mismaQueIa, clusterId, token,
        ],
      );
      await tx.q("INSERT INTO envio_siac (reporte_id, estado, contacto_cifrado) VALUES ($1,$2,$3)", [id, servicio === null ? "esperando_clave" : "pendiente", contacto]);
      await tx.q("INSERT INTO reporte_evento (reporte_id, origen, texto) VALUES ($1,'app',$2)", [id, servicio === null ? "Guardado. Este tipo de reporte aún no está habilitado en el sistema del municipio." : "Enviado desde la app"]);
      if (evidenciaId) await tx.q("UPDATE evidencia SET reporte_id = $1 WHERE id = $2", [id, evidenciaId]);
      // Correcciones del vecino: son el dato para mejorar la IA cada mes.
      if (iaIncidencia && !mismaQueIa) await tx.q("INSERT INTO correccion (reporte_id, campo, ia, final) VALUES ($1,'incidencia',$2,$3)", [id, iaIncidencia, inc.id]);
      const coloniaIa = prop?.ubicacion.colonias[0]?.clave;
      if (coloniaIa && coloniaIa !== colonia.clave) await tx.q("INSERT INTO correccion (reporte_id, campo, ia, final) VALUES ($1,'colonia',$2,$3)", [id, String(coloniaIa), String(colonia.clave)]);
      if (prop?.ubicacion.calle && prop.ubicacion.calle !== calle) await tx.q("INSERT INTO correccion (reporte_id, campo, ia, final) VALUES ($1,'calle',$2,$3)", [id, prop.ubicacion.calle, calle]);
      if (b.borradorId) await tx.q("UPDATE clasificacion_ia SET reporte_id = $1 WHERE borrador_id = $2", [id, b.borradorId]);
      // El mapa de colonias se construye solo: el primer punto confirmado en el lugar.
      if (colonia.lat === null && b.enElLugar && (b.precisionM ?? 999) <= 60) {
        await tx.q("UPDATE catalogo_colonia SET lat = $2, lng = $3 WHERE clave = $1 AND lat IS NULL", [colonia.clave, b.lat, b.lng]);
      }
    });
    if (colonia.lat === null) void ctx.recargarColonias();

    // Se intenta enviar de inmediato; si tarda más de 8 s, la app ve "Enviando…" y la cola sigue.
    if (servicio !== null) {
      await Promise.race([enviarReporte(ctx, id), new Promise((r) => setTimeout(r, 8_000))]);
    }
    const r = await ctx.db.uno<FilaReporte>(`SELECT ${COLS} FROM reporte WHERE id = $1`, [id]);
    return presentarReporte(ctx, r!, yo, true);
  });

  app.get("/v1/reportes", async (req) => {
    const yo = await autenticar(ctx, req);
    const filas = await ctx.db.q<FilaReporte>(
      `SELECT ${COLS} FROM reporte WHERE dispositivo_id = $1 OR id IN (SELECT reporte_id FROM suscripcion WHERE dispositivo_id = $1)
       ORDER BY creado DESC LIMIT 100`,
      [yo],
    );
    return { reportes: await Promise.all(filas.map((f) => presentarReporte(ctx, f, yo, false))) };
  });

  app.get<{ Params: { id: string } }>("/v1/reportes/:id", async (req) => {
    const yo = await autenticar(ctx, req);
    await puedeVer(ctx, req.params.id, yo);
    await consultarYa(ctx, req.params.id);
    const r = await puedeVer(ctx, req.params.id, yo);
    return presentarReporte(ctx, r, yo, true);
  });

  app.post<{ Params: { id: string } }>("/v1/reportes/:id/seguir", async (req) => {
    const yo = await autenticar(ctx, req);
    const r = await ctx.db.uno<{ id: string; estatus_siac: number | null; cluster_id: string | null; lat: number; lng: number; taxonomia_id: string; folio_siac: string | null }>(
      "SELECT id, estatus_siac, cluster_id, lat, lng, taxonomia_id, folio_siac FROM reporte WHERE id = $1",
      [req.params.id],
    );
    if (!r) throw new ErrorHttp(404, "no_encontrado", "Ese reporte ya no existe.");
    if ((r.estatus_siac ?? 1) >= 3) throw new ErrorHttp(409, "cerrado", "Ese reporte ya se cerró.");
    const nuevaSub = await ctx.db.q("INSERT INTO suscripcion (dispositivo_id, reporte_id) VALUES ($1,$2) ON CONFLICT DO NOTHING RETURNING reporte_id", [yo, r.id]);
    if (nuevaSub.length) {
      let clusterId = r.cluster_id;
      if (!clusterId) {
        clusterId = idLargo("c");
        await ctx.db.q("INSERT INTO cluster (id, taxonomia_id, lat, lng, num_reportes, folio_principal) VALUES ($1,$2,$3,$4,1,$5)", [clusterId, r.taxonomia_id, r.lat, r.lng, r.folio_siac]);
        await ctx.db.q("UPDATE reporte SET cluster_id = $2 WHERE id = $1", [r.id, clusterId]);
      }
      await ctx.db.q("UPDATE cluster SET num_reportes = num_reportes + 1 WHERE id = $1", [clusterId]);
      await ctx.db.q("INSERT INTO reporte_evento (reporte_id, origen, texto) VALUES ($1,'app','Otro vecino se sumó a este reporte')", [r.id]);
    }
    const fila = await puedeVer(ctx, r.id, yo);
    return presentarReporte(ctx, fila, yo, true);
  });

  app.post<{ Params: { id: string } }>("/v1/reportes/:id/encuesta", async (req) => {
    const yo = await autenticar(ctx, req);
    const r = await puedeVer(ctx, req.params.id, yo);
    if ((r.estatus_siac ?? 0) < 3) throw new ErrorHttp(409, "abierto", "La encuesta se responde cuando el reporte se cierra.");
    const b = validar(encuestaEsq, req.body);
    await ctx.db.q(
      `INSERT INTO encuesta (reporte_id, dispositivo_id, rapidez, calidad, atencion) VALUES ($1,$2,$3,$4,$5)
       ON CONFLICT (reporte_id, dispositivo_id) DO UPDATE SET rapidez = $3, calidad = $4, atencion = $5, creada = now()`,
      [r.id, yo, b.rapidez, b.calidad, b.atencion],
    );
    return { gracias: true };
  });

  app.get<{ Querystring: { lat?: string; lng?: string } }>("/v1/cercanos", async (req) => {
    const yo = await autenticar(ctx, req);
    limitar(ctx, `${yo}:geo`, LIMITES.geo);
    const lat = Number(req.query.lat);
    const lng = Number(req.query.lng);
    if (!Number.isFinite(lat) || !Number.isFinite(lng)) throw new ErrorHttp(400, "datos_invalidos", "Faltan coordenadas.");
    const filas = await reportesCercanos(ctx, lat, lng, 400, null, 60);
    const sigo = new Set((await ctx.db.q<{ reporte_id: string }>("SELECT reporte_id FROM suscripcion WHERE dispositivo_id = $1", [yo])).map((s) => s.reporte_id));
    const mios = new Set((await ctx.db.q<{ id: string }>("SELECT id FROM reporte WHERE dispositivo_id = $1", [yo])).map((s) => s.id));
    return {
      cercanos: await Promise.all(
        filas.slice(0, 20).map(async (f) => ({
          reporteId: f.id,
          folio: f.folio_siac,
          incidencia: await describirIncidencia(ctx, f.taxonomia_id),
          estatus: f.estatus_siac,
          distanciaM: f.distanciaM,
          lat: f.lat,
          lng: f.lng,
          creado: new Date(f.creado).toISOString(),
          loSigo: sigo.has(f.id) || mios.has(f.id),
        })),
      ),
    };
  });
}
