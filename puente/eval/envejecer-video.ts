// Solo para el puente LOCAL del video: reparte los reportes sembrados en los últimos días y les
// da estatus variados (como si el SIAC ya los hubiera movido), para que el centro de mando
// muestre una ciudad real: vencidos, en proceso y resueltos.
import { PGlite } from "@electric-sql/pglite";
const db = new PGlite("./datos/pg-video");
const { rows } = await db.query<{ id: string; plazo_dias: number | null }>("SELECT id, plazo_dias FROM reporte ORDER BY creado");
const dias = [9, 7, 6, 5, 5, 4, 4, 3, 3, 3, 2, 2, 2, 1, 1, 1, 1, 0, 0, 0, 0, 0];
const est = [3, 3, 2, 3, 2, 1, 2, 1, 3, 1, 2, 1, 1, 2, 1, 1, 1, 1, 1, 1, 1, 1];
const TXT: Record<number, string> = { 1: "NUEVO", 2: "EN PROCESO", 3: "TERMINADO" };
const OBS: Record<number, string> = { 1: "", 2: "CUADRILLA ASIGNADA", 3: "SE ATENDIÓ EL REPORTE" };
for (let i = 0; i < rows.length; i++) {
  const r = rows[i]!;
  const d = dias[i % dias.length]!, e = est[i % est.length]!;
  const h = (i * 7) % 11;
  await db.query(
    `UPDATE reporte SET creado = now() - ($1 || ' days')::interval - ($2 || ' hours')::interval, actualizado = now() - ($3 || ' hours')::interval,
       estatus_siac = $4, estatus_texto = $5, observaciones = $6, proxima_consulta = now() + interval '60 days' WHERE id = $7`,
    [String(d), String(h), String(Math.max(1, h)), e, TXT[e], OBS[e], r.id],
  );
  await db.query(`UPDATE reporte_evento SET fecha = now() - ($1 || ' days')::interval - ($2 || ' hours')::interval WHERE reporte_id = $3`, [String(d), String(h), r.id]);
  if (e >= 2) await db.query(`INSERT INTO reporte_evento (reporte_id, origen, estatus, texto, observaciones, fecha) VALUES ($1,'siac',2,'En proceso','CUADRILLA ASIGNADA', now() - ($2 || ' hours')::interval)`, [r.id, String(Math.max(2, d * 12))]);
  if (e === 3) await db.query(`INSERT INTO reporte_evento (reporte_id, origen, estatus, texto, observaciones, fecha) VALUES ($1,'siac',3,'Resuelto','SE ATENDIÓ EL REPORTE', now() - ($2 || ' hours')::interval)`, [r.id, String(Math.max(1, d * 4))]);
}
await db.query(`UPDATE cluster c SET creado = (SELECT min(creado) FROM reporte WHERE cluster_id = c.id) WHERE EXISTS (SELECT 1 FROM reporte WHERE cluster_id = c.id)`);
console.log("envejecidos", rows.length);
await db.close();
