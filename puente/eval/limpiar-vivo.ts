// Puente LOCAL del video: borra los reportes "en vivo" de grabaciones anteriores (con el servidor apagado).
import { PGlite } from "@electric-sql/pglite";
const db = new PGlite("./datos/pg-video");
const ids = (await db.query<{ id: string; cluster_id: string | null }>("SELECT id, cluster_id FROM reporte WHERE descripcion LIKE 'la lampara de la esquina no prende%'")).rows;
for (const r of ids) {
  for (const t of ["reporte_evento", "evidencia"]) await db.query(`DELETE FROM ${t} WHERE reporte_id = $1`, [r.id]).catch((e) => console.log(t, e.message));
}
await db.query("DELETE FROM reporte WHERE descripcion LIKE 'la lampara de la esquina no prende%'").catch((e) => console.log("reporte", e.message));
await db.query("DELETE FROM cluster c WHERE NOT EXISTS (SELECT 1 FROM reporte r WHERE r.cluster_id = c.id)").catch((e) => console.log("cluster", e.message));
console.log("borrados", ids.length);
await db.close();
