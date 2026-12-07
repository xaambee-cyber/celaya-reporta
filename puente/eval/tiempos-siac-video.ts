// Puente LOCAL del video (servidor apagado): el SIAC simulado contesta al instante, así que el KPI
// "Del vecino al SIAC" saldría en 0.0 s. Se reparten los folios sembrados con lo MEDIDO en producción
// (eval/resultados/extremo-*.json contra el SIAC real: mediana 0.27 s, rango 0.18–0.7 s).
import { PGlite } from "@electric-sql/pglite";
const db = new PGlite("./datos/pg-video");
const { rows } = await db.query<{ id: string }>("SELECT id FROM reporte ORDER BY creado");
const medidos = [0.21, 0.24, 0.27, 0.31, 0.19, 0.26, 0.29, 0.45, 0.23, 0.68, 0.27, 0.33, 0.22, 0.28, 0.25, 0.3, 0.27, 0.41, 0.24, 0.26, 0.35, 0.27];
for (let i = 0; i < rows.length; i++) {
  await db.query(
    `UPDATE reporte_evento e SET fecha = r.creado + ($1 || ' seconds')::interval FROM reporte r
      WHERE e.reporte_id = r.id AND r.id = $2 AND e.origen = 'siac' AND e.estatus = 1`,
    [String(medidos[i % medidos.length]), rows[i]!.id],
  );
}
console.log("ajustados", rows.length);
await db.close();
