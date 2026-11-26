// Tareas de fondo del puente (un solo proceso persistente, sin cron externo).
import type { Contexto } from "../contexto.js";
import { descargarCatalogos, guardarCatalogos } from "../siac/catalogos.js";
import { procesarCola, rescatarAtorados } from "./envio-siac.js";
import { sondear } from "./sondeo.js";

function cada(ms: number, nombre: string, ctx: Contexto, fn: () => Promise<unknown>): NodeJS.Timeout {
  let corriendo = false;
  const t = setInterval(async () => {
    if (corriendo) return;
    corriendo = true;
    try {
      await fn();
    } catch (e) {
      ctx.log.error({ tarea: nombre, err: (e as Error).message }, "tarea de fondo falló");
    } finally {
      corriendo = false;
    }
  }, ms);
  t.unref();
  return t;
}

export async function sincronizarCatalogos(ctx: Contexto): Promise<void> {
  const c = await descargarCatalogos(ctx.siac);
  if (c.servicios.length === 0 || c.colonias.length === 0) {
    ctx.log.warn({}, "el SIAC devolvió catálogos vacíos; se conserva la copia anterior");
    return;
  }
  await guardarCatalogos(ctx.db, c);
  await ctx.recargarColonias();
  ctx.log.info({ areas: c.areas.length, servicios: c.servicios.length, colonias: c.colonias.length }, "catálogos sincronizados");
}

export async function limpiar(ctx: Contexto): Promise<void> {
  // Borradores vencidos y sus fotos sin reporte.
  const fotos = await ctx.db.q<{ ruta: string }>(
    "DELETE FROM evidencia WHERE (reporte_id IS NULL AND creada < now() - interval '1 day') OR expira < now() RETURNING ruta",
  );
  for (const f of fotos) ctx.almacen.borrar(f.ruta);
  await ctx.db.q("DELETE FROM borrador WHERE expira < now()");
  // Privacidad: el contacto no se queda más de 7 días aunque el envío no se haya resuelto.
  await ctx.db.q("UPDATE envio_siac SET contacto_cifrado = NULL WHERE contacto_cifrado IS NOT NULL AND creado < now() - interval '7 days'");
}

export function arrancarTareas(ctx: Contexto): NodeJS.Timeout[] {
  void rescatarAtorados(ctx);
  return [
    cada(ctx.cfg.ENVIO_MS, "cola", ctx, () => procesarCola(ctx)),
    cada(ctx.cfg.SONDEO_MS, "sondeo", ctx, () => sondear(ctx)),
    cada(5 * 60_000, "atorados", ctx, () => rescatarAtorados(ctx)),
    cada(60 * 60_000, "limpieza", ctx, () => limpiar(ctx)),
    cada(24 * 60 * 60_000, "catalogos", ctx, () => sincronizarCatalogos(ctx)),
  ];
}
