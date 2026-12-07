// Para el video: manda UN reporte "en vivo" (farol apagado, foto 3D de ejemplo) a un puente LOCAL
// mientras se graba el centro de mando. Imprime {"id": ...} al terminar.
//   npx tsx eval/reporte-vivo.ts http://localhost:8080 ../scripts/grabacion/farola.jpg
import { readFileSync } from "node:fs";
import { randomUUID } from "node:crypto";
import { TelefonoRemoto } from "./telefono-remoto.js";

const base = process.argv[2] ?? "http://localhost:8080";
if (!/localhost|127\.0\.0\.1/.test(base)) throw new Error("Solo contra un puente local.");
const foto = readFileSync(process.argv[3] ?? "../scripts/grabacion/farola.jpg").toString("base64");
const lat = 20.5221, lng = -100.8142, texto = "la lampara de la esquina no prende y esta muy oscuro";
const tel = new TelefonoRemoto(base);
await tel.registrar();
const c = await tel.pedir("POST", "/v1/clasificar", { texto, foto, lat, lng, precisionM: 6, enElLugar: true, capturadaEn: new Date().toISOString() });
const pr = c.json;
const colonia = pr.ubicacion?.colonias?.[0];
if (c.status !== 200 || !pr.incidencia || !colonia) throw new Error("sin propuesta " + c.status + " " + JSON.stringify(pr).slice(0, 300));
const e = await tel.pedir("POST", "/v1/reportes", {
  idempotencia: randomUUID(), borradorId: pr.borradorId, incidenciaId: pr.incidencia.id, coloniaClave: colonia.clave,
  calle: pr.ubicacion.calle ?? "SIN NOMBRE", numero: pr.ubicacion.numero || "S/N",
  entre1: pr.ubicacion.entre1 ?? undefined, entre2: pr.ubicacion.entre2 ?? undefined,
  descripcion: texto, lat, lng, precisionM: 6, enElLugar: true,
});
console.log(JSON.stringify({ id: e.json.id, status: e.status, incidencia: pr.incidencia.id, calle: pr.ubicacion.calle, colonia: colonia.nombre }));
