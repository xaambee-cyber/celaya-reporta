// Pregunta al SIAC por el estatus de los reportes abiertos con un ritmo que
// depende de su edad (nuevos cada 30 min, en proceso cada hora, viejos cada 6–12 h).
// Con ~1,000 reportes abiertos son pocas consultas por minuto; el SIAC responde en 0.3 s.
import type { Contexto } from "../contexto.js";
import { proximaConsulta } from "../siac/estatus.js";

export async function sondear(ctx: Contexto, max = 40): Promise<number> {
  const filas = await ctx.db.q<{ id: string; folio_siac: string; estatus_siac: number | null; observaciones: string | null; creado: Date | string }>(
    `SELECT id, folio_siac, estatus_siac, observaciones, creado FROM reporte
     WHERE folio_siac IS NOT NULL AND proxima_consulta IS NOT NULL AND proxima_consulta <= now()
     ORDER BY proxima_consulta LIMIT $1`,
    [max],
  );
  let cambios = 0;
  for (const r of filas) {
    try {
      const e = await ctx.siac.estatus(r.folio_siac);
      const prox = proximaConsulta(e?.estatus ?? r.estatus_siac, new Date(r.creado));
      if (!e) {
        await ctx.db.q("UPDATE reporte SET ultima_consulta = now(), proxima_consulta = $2 WHERE id = $1", [r.id, prox]);
        continue;
      }
      const obs = e.observaciones.join(" · ") || null;
      if (e.estatus !== r.estatus_siac || (obs && obs !== r.observaciones)) {
        cambios++;
        await ctx.db.transaccion(async (tx) => {
          await tx.q(
            `UPDATE reporte SET estatus_siac = $2, estatus_texto = $3, observaciones = $4, actualizado = now(),
               ultima_consulta = now(), proxima_consulta = $5 WHERE id = $1`,
            [r.id, e.estatus, e.texto, obs, prox],
          );
          await tx.q(
            "INSERT INTO reporte_evento (reporte_id, origen, estatus, texto, observaciones, fecha_siac) VALUES ($1,'siac',$2,$3,$4,$5)",
            [r.id, e.estatus, e.texto, obs, e.fechaModificacion ?? null],
          );
        });
      } else {
        await ctx.db.q("UPDATE reporte SET ultima_consulta = now(), proxima_consulta = $2 WHERE id = $1", [r.id, prox]);
      }
    } catch (err) {
      ctx.log.warn({ reporte: r.id, err: (err as Error).message }, "no se pudo consultar estatus");
      await ctx.db.q("UPDATE reporte SET proxima_consulta = now() + interval '30 minutes' WHERE id = $1", [r.id]);
    }
  }
  return cambios;
}

/** Fuerza una consulta inmediata (cuando el vecino abre el detalle y desliza para actualizar). */
export async function consultarYa(ctx: Contexto, reporteId: string): Promise<void> {
  await ctx.db.q("UPDATE reporte SET proxima_consulta = now() WHERE id = $1 AND folio_siac IS NOT NULL AND (estatus_siac IS NULL OR estatus_siac < 3) AND (ultima_consulta IS NULL OR ultima_consulta < now() - interval '2 minutes')", [reporteId]);
  const r = await ctx.db.uno<{ folio_siac: string | null }>("SELECT folio_siac FROM reporte WHERE id = $1 AND proxima_consulta <= now()", [reporteId]);
  if (r?.folio_siac) await sondear(ctx, 1);
}
