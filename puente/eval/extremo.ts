// Prueba de EXTREMO A EXTREMO contra un puente real y el SIAC real del municipio:
// teléfono firmado → IA (Gemini) → tarjeta llenada sola → folio del SIAC → estatus.
//
//   npx tsx eval/extremo.ts https://celaya-reporta.72-60-117-132.sslip.io 5
//
// Cada reporte va al SIAC de PRUEBAS con "PRUEBA TECNICA - NO ATENDER" y contacto
// ficticio (SIAC_PRUEBA=si en el servidor). El municipio autorizó insertar pruebas.
// Resultado: eval/resultados/extremo-<fecha>.json (lo lee el informe).
import { mkdirSync, writeFileSync } from "node:fs";
import { randomUUID } from "node:crypto";
import { PUNTOS_CELAYA, TelefonoRemoto } from "./telefono-remoto.js";

const base = (process.argv[2] ?? "http://localhost:8080").replace(/\/$/, "");
const n = Number(process.argv[3] ?? 1);

// Casos variados por toda la ciudad; algunos repetidos en el mismo punto para probar
// "un bache, un reporte" (el segundo vecino se suma al folio existente).
const TEXTOS = [
  { texto: "La lámpara del poste de enfrente no prende desde hace tres días y está muy oscuro", esperado: "lampara_apagada" },
  { texto: "Hay basura y escombro tirado en la banqueta, ya tiene una semana", esperado: "basura_via_publica" },
  { texto: "Se cayó una rama grande del árbol y está tapando la mitad de la calle", esperado: "arbol_caido" },
  { texto: "No pasó el camión de la basura en toda la semana en mi calle", esperado: "no_paso_camion" },
  { texto: "Hay un perro muerto en la orilla de la calle, ya huele muy feo", esperado: "animal_muerto" },
  { texto: "Hay un bache enorme en la calle, ya se han caído motos", esperado: "bache" },
  { texto: "Toda la cuadra está a oscuras, ninguna de las lámparas sirve", esperado: "circuito_apagado" },
  { texto: "El árbol del camellón está muy inclinado y parece que se va a caer", esperado: "arbol_riesgo" },
  { texto: "La lámpara se queda prendida todo el día, desperdiciando luz", esperado: "lampara_encendida_dia" },
  { texto: "Hay un lote baldío lleno de basura y hierba, ya hay ratas", esperado: "lote_baldio" },
  { texto: "Un cable del alumbrado está colgando muy bajo sobre la banqueta", esperado: "cable_alumbrado_colgando" },
  { texto: "El poste de luz está chocado y doblado", esperado: "poste_danado" },
  { texto: "Los juegos del parque están rotos, un columpio tiene la cadena suelta", esperado: "juegos_danados" },
  { texto: "Hay un panal de abejas en el árbol de la esquina y hay niños cerca", esperado: "enjambre_abejas" },
  { texto: "Dejaron un montón de ramas de una poda tiradas en la calle", esperado: "poda_tirada" },
  { texto: "La lámpara prende y apaga toda la noche", esperado: "lampara_intermitente" },
];

const esperar = (ms: number) => new Promise((r) => setTimeout(r, ms));

interface Fila {
  caso: string;
  esperado: string;
  obtenido: string | null;
  acierto: boolean;
  msClasificar: number;
  msEnviar: number;
  msHastaFolio: number | null;
  folio: string | null;
  estatus: string | null;
  calle: string | null;
  colonia: string | null;
  error?: string;
  sumado?: boolean;
}

// El puente limita reportes por teléfono (como haría con un vecino real): se rota cada 6.
let tel = new TelefonoRemoto(base);
await tel.registrar();
console.log(`Teléfono registrado (${tel.id}) en ${base}`);
const repetidos = Number(process.env.REPETIDOS ?? 3);

const filas: Fila[] = [];
for (let i = 0; i < n; i++) {
  if (i > 0 && i % 6 === 0) {
    tel = new TelefonoRemoto(base, i % 12 === 0 ? "android" : "ios");
    await tel.registrar();
  }
  // Los últimos "repetidos" casos repiten el primero en el mismo punto (otros vecinos).
  const repite = n > 8 && i >= n - repetidos;
  const caso = repite ? TEXTOS[0]! : TEXTOS[i % TEXTOS.length]!;
  const base0 = PUNTOS_CELAYA[0]!;
  const punto = repite ? { lat: base0.lat + 0.00006 * (i - n + repetidos + 1), lng: base0.lng } : dispersar(i);
  const fila: Fila = { caso: caso.texto, esperado: caso.esperado, obtenido: null, acierto: false, msClasificar: 0, msEnviar: 0, msHastaFolio: null, folio: null, estatus: null, calle: null, colonia: null };
  try {
    const c = await tel.pedir("POST", "/v1/clasificar", { texto: caso.texto, lat: punto.lat, lng: punto.lng, precisionM: 10, enElLugar: true });
    fila.msClasificar = Math.round(c.ms);
    if (c.status !== 200) throw new Error(`clasificar HTTP ${c.status}: ${JSON.stringify(c.json).slice(0, 200)}`);
    const p = c.json;
    fila.obtenido = p.incidencia?.id ?? null;
    fila.acierto = fila.obtenido === caso.esperado;
    fila.calle = p.ubicacion?.calle ?? null;
    const colonia = p.ubicacion?.colonias?.[0];
    fila.colonia = colonia?.nombre ?? null;
    if (!p.incidencia || !colonia) throw new Error(`sin propuesta completa (tipo ${p.tipo})`);

    // Igual que la app: si ya hay uno igual ahí, el vecino se suma en vez de abrir otro folio.
    const mismo = (p.cercanos ?? [])[0];
    if (repite && mismo) {
      const s = await tel.pedir("POST", `/v1/reportes/${mismo.reporteId}/seguir`);
      if (s.status !== 200) throw new Error(`seguir HTTP ${s.status}`);
      fila.folio = s.json.folio ?? mismo.folio;
      fila.estatus = "sumado a un folio existente";
      fila.sumado = true;
      filas.push(fila);
      console.log(`${String(i + 1).padStart(3)} ✔ ${fila.esperado.padEnd(20)} → se sumó al folio ${fila.folio} (sin duplicar)`);
      continue;
    }

    const t0 = performance.now();
    const e = await tel.pedir("POST", "/v1/reportes", {
      idempotencia: randomUUID(),
      borradorId: p.borradorId,
      incidenciaId: p.incidencia.id,
      coloniaClave: colonia.clave,
      calle: p.ubicacion.calle ?? "SIN NOMBRE",
      numero: p.ubicacion.numero || "S/N",
      entre1: p.ubicacion.entre1 ?? undefined,
      entre2: p.ubicacion.entre2 ?? undefined,
      descripcion: caso.texto,
      lat: punto.lat,
      lng: punto.lng,
      precisionM: 10,
      enElLugar: true,
    });
    fila.msEnviar = Math.round(e.ms);
    if (e.status !== 200) throw new Error(`enviar HTTP ${e.status}: ${JSON.stringify(e.json).slice(0, 200)}`);
    let rep = e.json;
    for (let k = 0; !rep.folio && k < 20; k++) {
      await esperar(3000);
      rep = (await tel.pedir("GET", `/v1/reportes/${rep.id}`)).json;
    }
    fila.msHastaFolio = rep.folio ? Math.round(performance.now() - t0) : null;
    fila.folio = rep.folio ?? null;
    fila.estatus = rep.estatusTexto ?? rep.estado ?? null;
  } catch (err) {
    fila.error = (err as Error).message;
  }
  filas.push(fila);
  console.log(
    `${String(i + 1).padStart(3)} ${fila.acierto ? "✔" : "✘"} ${fila.esperado.padEnd(20)} → ${String(fila.obtenido).padEnd(20)} folio ${fila.folio ?? "—"} · ${fila.msClasificar} ms IA · ${fila.msHastaFolio ?? "—"} ms al folio ${fila.error ? "· " + fila.error : ""}`,
  );
}

const ok = filas.filter((f) => f.folio);
const resumen = {
  fecha: new Date().toISOString(),
  base,
  total: filas.length,
  conFolio: ok.length,
  sumados: filas.filter((f) => f.sumado).length,
  aciertos: filas.filter((f) => f.acierto).length,
  msClasificarMediana: mediana(filas.map((f) => f.msClasificar)),
  msHastaFolioMediana: mediana(ok.map((f) => f.msHastaFolio!)),
  filas,
};
mkdirSync("eval/resultados", { recursive: true });
const archivo = `eval/resultados/extremo-${resumen.fecha.slice(0, 19).replace(/[:T]/g, "-")}.json`;
writeFileSync(archivo, JSON.stringify(resumen, null, 2));
console.log(`\n${ok.length}/${filas.length} con folio real · ${resumen.aciertos}/${filas.length} bien clasificados · mediana IA ${resumen.msClasificarMediana} ms · al folio ${resumen.msHastaFolioMediana} ms\n→ ${archivo}`);

/** Un punto distinto de Celaya por caso, sobre la mancha urbana. */
function dispersar(i: number) {
  const p = PUNTOS_CELAYA[i % PUNTOS_CELAYA.length]!;
  const ang = i * 2.399963; // ángulo áureo: reparte sin amontonar
  const r = 0.004 + (i % 5) * 0.0025;
  return { lat: p.lat + Math.sin(ang) * r, lng: p.lng + Math.cos(ang) * r * 1.07 };
}

function mediana(v: number[]): number | null {
  if (!v.length) return null;
  const s = [...v].sort((a, b) => a - b);
  return s[Math.floor(s.length / 2)]!;
}
