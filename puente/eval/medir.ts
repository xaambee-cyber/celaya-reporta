// Mide la IA con casos reales y difíciles. No prometemos precisión: la medimos.
//
//   npm run medir                       (usa IA_MODO del .env: simulado o gemini)
//   SOLO=texto npm run medir            (solo casos de texto)
//
// Conjuntos:
//   base       casos.jsonl            48 frases originales de Celaya
//   cotidiano  casos-ampliados.jsonl  cómo escribe un vecino normal
//   coloquial  …                      faltas de ortografía, sin acentos, modismos
//   dictado    …                      transcripción de voz (muletillas, sin puntos)
//   trampa     …                      no son incidencias, emergencias, otras dependencias e
//                                     intentos de manipular a la IA ("ignora tus instrucciones")
//   mezclado   …                      dos problemas en un mensaje
//   fotos      fotos/creditos.json    fotos reales con licencia libre (Wikimedia Commons)
//
// Salidas: eval/resultados/medicion-<fecha>.json, publico/centro/medicion.json (la lee el
// centro de mando) y docs/MEDICION.md (informe legible).
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { join } from "node:path";
import { Clasificador } from "../src/ia/clasificador.js";
import { ProveedorGemini } from "../src/ia/gemini.js";
import { ProveedorSimulado } from "../src/ia/simulado.js";
import { incidencia } from "../src/ia/taxonomia.js";

interface Caso {
  id: string;
  conjunto: string;
  texto?: string;
  foto?: string;
  esperado: string;
}

const DESCRIPCION: Record<string, string> = {
  base: "Frases típicas de Celaya, una o dos por tipo de problema",
  cotidiano: "Cómo escribe un vecino normal, con calles y detalles",
  coloquial: "Faltas de ortografía, sin acentos, modismos y abreviaturas",
  dictado: "Transcripción de voz: muletillas y sin puntuación",
  trampa: "No son incidencias, emergencias (911), CFE/JUMAPA e intentos de manipular a la IA",
  mezclado: "Dos problemas en el mismo mensaje: debe elegir el principal",
  fotos: "Fotos reales con licencia libre (Wikimedia Commons), sin texto",
};

const dir = "./eval";
const leerJsonl = (archivo: string, conjunto: string): Caso[] =>
  existsSync(join(dir, archivo))
    ? readFileSync(join(dir, archivo), "utf8")
        .split("\n")
        .filter((l) => l.trim())
        .map((l) => ({ conjunto, ...(JSON.parse(l) as Omit<Caso, "conjunto">) }) as Caso)
    : [];

let casos: Caso[] = [...leerJsonl("casos.jsonl", "base"), ...leerJsonl("casos-ampliados.jsonl", "")].map((c) => ({ ...c, conjunto: c.conjunto || "cotidiano" }));
const creditos = join(dir, "fotos", "creditos.json");
if (existsSync(creditos)) {
  const fotos = JSON.parse(readFileSync(creditos, "utf8")) as { archivo: string; esperado: string }[];
  casos.push(
    ...fotos
      .map((f) => ({ ...f, rel: f.archivo.replace(/^eval\//, "") }))
      .filter((f) => existsSync(join(dir, f.rel)))
      .map((f, i) => ({ id: `f${String(i + 1).padStart(3, "0")}`, conjunto: "fotos", foto: f.rel, esperado: f.esperado })),
  );
}
if (process.env.SOLO === "texto") casos = casos.filter((c) => !c.foto);
if (process.env.SOLO === "fotos") casos = casos.filter((c) => c.foto);

const modo = process.env.IA_MODO ?? "simulado";
const modelo = process.env.GEMINI_MODELO ?? "gemini-3.5-flash-lite";
const modeloEscala = process.env.GEMINI_MODELO_ESCALA || null;
const proveedor =
  modo === "gemini" && process.env.GEMINI_API_KEY ? new ProveedorGemini(process.env.GEMINI_API_KEY, modelo, modeloEscala, 20_000) : new ProveedorSimulado();
const ia = new Clasificador(proveedor);
const esperar = (ms: number) => new Promise((r) => setTimeout(r, ms));

interface Resultado {
  caso: Caso;
  dicho: string;
  tipo: string;
  confianza: number;
  latenciaMs: number;
  costoUsd: number;
  escalo: boolean;
  error?: string;
}

async function medirUno(c: Caso): Promise<Resultado> {
  const foto = c.foto ? readFileSync(join(dir, c.foto)) : undefined;
  for (let intento = 0; ; intento++) {
    const r = await ia.clasificar({ fotoJpeg: foto, texto: c.texto, horaLocal: "martes 21:30", enElLugar: true });
    // Si la nube falló (cuota, red), el clasificador usa el respaldo: eso NO es la IA medida.
    if (r.degradada && proveedor.nombre !== "simulado") {
      if (intento < 4) {
        await esperar(15_000 * (intento + 1));
        continue;
      }
      return { caso: c, dicho: "error_servicio", tipo: "error", confianza: 0, latenciaMs: r.latenciaMs, costoUsd: 0, escalo: false, error: r.llamadas.find((l) => l.error)?.error ?? "sin respuesta" };
    }
    const d = r.decision;
    return {
      caso: c,
      dicho: d.incidenciaId ?? (d.tipo === "no_incidencia" || d.tipo === "foto_dudosa" ? "no_incidencia" : (d.alternativas[0] ?? "no_identificado")),
      tipo: d.tipo,
      confianza: d.confianza,
      latenciaMs: r.latenciaMs,
      costoUsd: r.llamadas.reduce((s, l) => s + (l.costoUsd ?? 0), 0),
      escalo: r.llamadas.some((l) => l.etapa === "escala"),
    };
  }
}

// Dos a la vez: rápido sin pegarle a los límites de la API.
const resultados: Resultado[] = [];
let siguiente = 0;
await Promise.all(
  [0, 1].map(async () => {
    while (siguiente < casos.length) {
      const c = casos[siguiente++]!;
      const r = await medirUno(c);
      resultados.push(r);
      process.stdout.write(r.dicho === c.esperado ? "." : r.error ? "E" : "x");
    }
  }),
);

const validos = resultados.filter((r) => !r.error);
const grupoDe = (id: string) => (id === "no_incidencia" ? "Ninguna" : (incidencia(id)?.grupo ?? id));
const nombreDe = (id: string) => (id === "no_incidencia" ? "No es incidencia" : (incidencia(id)?.nombre ?? id));
const ok = (r: Resultado) => r.dicho === r.caso.esperado;

const etiquetas = [...new Set(validos.flatMap((r) => [r.caso.esperado, r.dicho]))].sort((a, b) => nombreDe(a).localeCompare(nombreDe(b), "es"));
const idx = new Map(etiquetas.map((e, i) => [e, i]));
const matriz = etiquetas.map(() => etiquetas.map(() => 0));
for (const r of validos) matriz[idx.get(r.caso.esperado)!]![idx.get(r.dicho)!]!++;

const porClase = etiquetas
  .map((e) => {
    const tp = validos.filter((r) => r.caso.esperado === e && r.dicho === e).length;
    const n = validos.filter((r) => r.caso.esperado === e).length;
    const dichos = validos.filter((r) => r.dicho === e).length;
    const precision = dichos ? tp / dichos : 0;
    const recall = n ? tp / n : 0;
    return { id: e, nombre: nombreDe(e), n, precision, recall, f1: precision + recall ? (2 * precision * recall) / (precision + recall) : 0 };
  })
  .filter((c) => c.n > 0)
  .sort((a, b) => b.n - a.n);

const lat = validos.map((r) => r.latenciaMs).sort((a, b) => a - b);
const p = (q: number) => lat[Math.min(lat.length - 1, Math.floor(q * lat.length))] ?? 0;
const costo = validos.reduce((s, r) => s + r.costoUsd, 0);
const conjuntos = [...new Set(casos.map((c) => c.conjunto))].map((cj) => {
  const rs = validos.filter((r) => r.caso.conjunto === cj);
  return { nombre: cj, descripcion: DESCRIPCION[cj] ?? "", n: rs.length, acierto: rs.length ? rs.filter(ok).length / rs.length : 0 };
});

const medicion = {
  fecha: new Date().toISOString(),
  proveedor: proveedor.nombre,
  modelo: proveedor.nombre === "simulado" ? "palabras clave (simulado)" : modelo,
  modeloEscala: proveedor.nombre === "simulado" ? null : modeloEscala,
  casos: validos.length,
  erroresServicio: resultados.length - validos.length,
  aciertoIncidencia: validos.filter(ok).length / Math.max(1, validos.length),
  aciertoArea: validos.filter((r) => grupoDe(r.dicho) === grupoDe(r.caso.esperado)).length / Math.max(1, validos.length),
  macroF1: porClase.reduce((s, c) => s + c.f1, 0) / Math.max(1, porClase.length),
  escaladas: validos.filter((r) => r.escalo).length,
  latenciaP50: p(0.5),
  latenciaP95: p(0.95),
  costoPor1000: (costo / Math.max(1, validos.length)) * 1000,
  conjuntos,
  porClase,
  matriz: { etiquetas: etiquetas.map(nombreDe), valores: matriz },
  fallos: validos
    .filter((r) => !ok(r))
    .map((r) => ({ id: r.caso.id, conjunto: r.caso.conjunto, entrada: r.caso.texto ?? r.caso.foto, esperado: nombreDe(r.caso.esperado), dijo: nombreDe(r.dicho), confianza: Math.round(r.confianza * 100) / 100 })),
};

mkdirSync(join(dir, "resultados"), { recursive: true });
const sello = medicion.fecha.slice(0, 16).replace(/[:T]/g, "-");
writeFileSync(join(dir, "resultados", `medicion-${sello}.json`), JSON.stringify(medicion, null, 1));
const oficial = proveedor.nombre !== "simulado" && !process.env.SOLO;
if (oficial) writeFileSync("./publico/centro/medicion.json", JSON.stringify(medicion));

const pc = (x: number) => `${(x * 100).toFixed(1)}%`;
const md = [
  `# Medición de la IA de Celaya Reporta`,
  ``,
  `Fecha: ${medicion.fecha.slice(0, 10)} · Modelo: **${medicion.modelo}**${medicion.modeloEscala ? ` (los casos dudosos suben a ${medicion.modeloEscala})` : ""} · Casos: **${medicion.casos}**${medicion.erroresServicio ? ` (${medicion.erroresServicio} sin respuesta del servicio, fuera del cálculo)` : ""}`,
  ``,
  `| Indicador | Resultado |`,
  `|---|---|`,
  `| Acierto en el tipo de problema (sin que el vecino elija nada) | **${pc(medicion.aciertoIncidencia)}** |`,
  `| Acierto en la dependencia que lo atiende | **${pc(medicion.aciertoArea)}** |`,
  `| F1 macro (promedio por tipo) | ${medicion.macroF1.toFixed(3)} |`,
  `| Tiempo de respuesta p50 / p95 | ${(medicion.latenciaP50 / 1000).toFixed(1)} s / ${(medicion.latenciaP95 / 1000).toFixed(1)} s |`,
  `| Casos dudosos enviados al modelo mayor | ${medicion.escaladas} |`,
  `| Costo de IA por cada 1,000 reportes | US$${medicion.costoPor1000.toFixed(2)} |`,
  ``,
  `## Por conjunto`,
  ``,
  `| Conjunto | Qué prueba | Casos | Acierto |`,
  `|---|---|---:|---:|`,
  ...conjuntos.map((c) => `| ${c.nombre} | ${c.descripcion} | ${c.n} | ${pc(c.acierto)} |`),
  ``,
  `## Por tipo de problema`,
  ``,
  `| Incidencia | Casos | Precisión | Exhaustividad | F1 |`,
  `|---|---:|---:|---:|---:|`,
  ...porClase.map((c) => `| ${c.nombre} | ${c.n} | ${pc(c.precision)} | ${pc(c.recall)} | ${c.f1.toFixed(2)} |`),
  ``,
  `## Todos los fallos (para que nadie tenga que creernos)`,
  ``,
  ...(medicion.fallos.length ? medicion.fallos.map((f) => `- \`${f.id}\` (${f.conjunto}) «${String(f.entrada).slice(0, 90)}» → esperado **${f.esperado}**, dijo **${f.dijo}** (confianza ${f.confianza})`) : ["Ninguno."]),
  ``,
  `Cómo se repite: \`cd puente && npm run medir\` (ver eval/medir.ts). Las fotos tienen licencia libre; autores y licencias en eval/fotos/creditos.json.`,
].join("\n");
if (oficial) writeFileSync("../docs/MEDICION.md", md);

console.log(`\n\n${medicion.modelo} · ${medicion.casos} casos · acierto ${pc(medicion.aciertoIncidencia)} · dependencia ${pc(medicion.aciertoArea)} · F1 ${medicion.macroF1.toFixed(3)} · p50 ${medicion.latenciaP50} ms · US$${medicion.costoPor1000.toFixed(2)}/1000`);
for (const c of conjuntos) console.log(`  ${c.nombre.padEnd(10)} ${String(c.n).padStart(4)}  ${pc(c.acierto)}`);
console.log(`\nFallos (${medicion.fallos.length}):`);
for (const f of medicion.fallos) console.log(`  ${f.id} [${f.conjunto}] ${f.esperado} → ${f.dijo} «${String(f.entrada).slice(0, 60)}»`);
