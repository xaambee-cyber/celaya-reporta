// Mide la IA con casos reales de Celaya ("Celaya-300"). No prometemos precisión:
// la medimos. Reporta acierto por incidencia y por área, matriz de confusión,
// latencia p50/p95 y costo por cada 1,000 reportes.
//
//   npm run medir                    (usa IA_MODO del .env: simulado o gemini)
//   Fotos: agrega {"id":"f001","foto":"fotos/f001.jpg","esperado":"bache"} a casos.jsonl
import { existsSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { Clasificador } from "../src/ia/clasificador.js";
import { ProveedorGemini } from "../src/ia/gemini.js";
import { ProveedorSimulado } from "../src/ia/simulado.js";
import { incidencia } from "../src/ia/taxonomia.js";

interface Caso {
  id: string;
  texto?: string;
  foto?: string;
  esperado: string;
}

const dir = "./eval";
const casos = readFileSync(join(dir, "casos.jsonl"), "utf8")
  .split("\n")
  .filter((l) => l.trim())
  .map((l) => JSON.parse(l) as Caso);

const modo = process.env.IA_MODO ?? "simulado";
const proveedor =
  modo === "gemini" && process.env.GEMINI_API_KEY
    ? new ProveedorGemini(process.env.GEMINI_API_KEY, process.env.GEMINI_MODELO ?? "gemini-3.5-flash-lite", process.env.GEMINI_MODELO_ESCALA || null, 15_000)
    : new ProveedorSimulado();
const ia = new Clasificador(proveedor);

const area = (id: string | null) => (id ? (incidencia(id)?.grupo ?? id) : "ninguna");
let okInc = 0;
let okArea = 0;
const lat: number[] = [];
let costo = 0;
const confusion = new Map<string, number>();
const fallos: string[] = [];

for (const c of casos) {
  const foto = c.foto && existsSync(join(dir, c.foto)) ? readFileSync(join(dir, c.foto)) : undefined;
  if (c.foto && !foto) {
    console.warn(`(se omite ${c.id}: falta ${c.foto})`);
    continue;
  }
  const r = await ia.clasificar({ fotoJpeg: foto, texto: c.texto, horaLocal: "martes 21:30", enElLugar: true });
  const d = r.decision;
  const dicho = d.incidenciaId ?? (d.tipo === "no_incidencia" ? "no_incidencia" : (d.alternativas[0] ?? "no_identificado"));
  lat.push(r.latenciaMs);
  costo += r.llamadas.reduce((s, l) => s + (l.costoUsd ?? 0), 0);
  if (dicho === c.esperado) okInc++;
  else fallos.push(`${c.id}: esperado ${c.esperado}, dijo ${dicho} (${d.tipo}, ${d.confianza})  «${(c.texto ?? c.foto ?? "").slice(0, 60)}»`);
  if (area(dicho) === area(c.esperado)) okArea++;
  const k = `${c.esperado} → ${dicho}`;
  if (dicho !== c.esperado) confusion.set(k, (confusion.get(k) ?? 0) + 1);
  process.stdout.write(".");
}
lat.sort((a, b) => a - b);
const pct = (n: number) => `${((100 * n) / lat.length).toFixed(1)}%`;
const p = (q: number) => lat[Math.min(lat.length - 1, Math.floor(q * lat.length))] ?? 0;
const resumen = [
  `\n\nIA: ${proveedor.nombre} · ${lat.length} casos · ${new Date().toISOString()}`,
  `Acierto por incidencia: ${pct(okInc)}`,
  `Acierto por área:       ${pct(okArea)}`,
  `Latencia p50 / p95:     ${p(0.5)} ms / ${p(0.95)} ms`,
  `Costo por 1,000:        US$${((costo / Math.max(1, lat.length)) * 1000).toFixed(3)}`,
  `\nConfusiones:`,
  ...[...confusion.entries()].sort((a, b) => b[1] - a[1]).map(([k, n]) => `  ${n} × ${k}`),
  `\nFallos:`,
  ...fallos.map((f) => "  " + f),
].join("\n");
console.log(resumen);
writeFileSync(join(dir, `resultado-${proveedor.nombre}.txt`), resumen);
