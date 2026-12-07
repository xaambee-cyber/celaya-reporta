// Solo clasifica (no crea reporte) una foto contra un puente LOCAL.
import { readFileSync } from "node:fs";
import { TelefonoRemoto } from "./telefono-remoto.js";
const [base, ruta, texto] = [process.argv[2]!, process.argv[3]!, process.argv[4] ?? ""];
if (!/localhost|127\.0\.0\.1/.test(base)) throw new Error("Solo local.");
const tel = new TelefonoRemoto(base); await tel.registrar();
const c = await tel.pedir("POST", "/v1/clasificar", { texto, foto: readFileSync(ruta).toString("base64"), lat: 20.5221, lng: -100.8142, precisionM: 6, enElLugar: true, capturadaEn: new Date().toISOString() });
console.log(c.status, c.json.tipo, c.json.incidencia?.id, c.json.mensaje ?? "", c.json.ia?.motivo ?? "", (c.json.alternativas ?? []).map((a: any) => a.id).join(","));
