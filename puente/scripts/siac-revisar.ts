// Solo LECTURAS: baja los catálogos vivos del SIAC y los compara con los del 25-nov.
import { readFileSync, writeFileSync } from "node:fs";
import { ClienteSiac } from "../src/siac/cliente.js";

const siac = new ClienteSiac({ SIAC_MODO: "real", SIAC_URL: "http://td.celaya.biz:9095/WebService.asmx", SIAC_TIMEOUT_MS: 20000, CATALOGOS_DIR: "" });
const salida = process.argv[2] ?? ".";
const areas = await siac.areas();
const antes = JSON.parse(readFileSync("../investigacion/siac/areas.json", "utf8"));
const tablaAntes = Array.isArray(antes) ? antes : (antes.Table ?? antes.tabla ?? Object.values(antes)[0]);
console.log("Áreas hoy:", areas.length, "· antes:", tablaAntes.length);
const resumen: Record<string, unknown> = {};
for (const a of areas) {
  const s = await siac.servicios(a.claveArea);
  resumen[a.claveArea] = { nombre: a.nombre, servicios: s.map((x) => [x.claveServicio, x.servicio, x.tiempoRespuesta]) };
  console.log(String(a.claveArea).padStart(4), String(s.length).padStart(3), a.nombre);
}
writeFileSync(`${salida}/catalogo-vivo.json`, JSON.stringify({ fecha: new Date().toISOString(), areas, resumen }, null, 1));
