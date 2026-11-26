// Catálogos para la app (para editar la tarjeta "Revisa y envía") y ubicación.
import type { FastifyInstance } from "fastify";
import type { Contexto } from "../contexto.js";
import { ubicar } from "../geo/mapa.js";
import { TAXONOMIA } from "../ia/taxonomia.js";
import { resumenCatalogo } from "../siac/catalogos.js";
import { LIMITES } from "../seguridad/limites.js";
import { ligaMaps } from "../util/ids.js";
import { autenticar, dentroDeCelaya, ErrorHttp, limitar } from "./comun.js";
import { describirIncidencia } from "./presentar.js";

export function rutasCatalogos(app: FastifyInstance, ctx: Contexto): void {
  app.get("/v1/catalogos", async (req) => {
    await autenticar(ctx, req);
    const r = await resumenCatalogo(ctx.db);
    const incidencias = (await Promise.all(TAXONOMIA.map((t) => describirIncidencia(ctx, t.id)))).filter((x) => x !== null);
    const colonias = await ctx.db.q<{ clave: number; nombre: string }>("SELECT clave, nombre FROM catalogo_colonia WHERE activo ORDER BY nombre");
    return { version: r.version, incidencias, colonias };
  });

  app.get<{ Querystring: { lat?: string; lng?: string } }>("/v1/geo/ubicar", async (req) => {
    const yo = await autenticar(ctx, req);
    limitar(ctx, `${yo}:geo`, LIMITES.geo);
    const lat = Number(req.query.lat);
    const lng = Number(req.query.lng);
    if (!Number.isFinite(lat) || !Number.isFinite(lng)) throw new ErrorHttp(400, "datos_invalidos", "Faltan coordenadas.");
    if (!dentroDeCelaya(lat, lng)) throw new ErrorHttp(422, "fuera_de_celaya", "Ese punto está fuera de Celaya.");
    return { lat, lng, ...ubicar(ctx.mapa, lat, lng, ctx.colonias()), mapsUrl: ligaMaps(lat, lng) };
  });

  app.get<{ Querystring: { q?: string } }>("/v1/geo/buscar", async (req) => {
    const yo = await autenticar(ctx, req);
    limitar(ctx, `${yo}:geo`, LIMITES.geo);
    const q = String(req.query.q ?? "").slice(0, 80);
    return { resultados: ctx.mapa ? ctx.mapa.buscar(q, ctx.colonias()) : [] };
  });
}
