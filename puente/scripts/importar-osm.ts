// Descarga UNA VEZ las calles y los nombres de colonias de Celaya desde
// OpenStreetMap (Overpass) y los guarda compactos en datos/osm-celaya.json.
// Con eso el puente responde "calle y entre calles" sin depender de Google
// ni pagar geocodificación.  Datos © colaboradores de OpenStreetMap (ODbL).
//
//   npm run importar-osm
import { writeFileSync, mkdirSync } from "node:fs";

const BBOX = "20.40,-101.00,20.66,-100.66"; // municipio de Celaya (sur, oeste, norte, este)
const OVERPASS = process.env.OVERPASS_URL ?? "https://overpass-api.de/api/interpreter";
const EXCLUIR = "footway|path|cycleway|steps|corridor|bridleway|proposed|construction|platform|elevator|via_ferrata";

async function overpass(q: string, intentos = 4): Promise<{ elements: Record<string, unknown>[] }> {
  for (let i = 1; ; i++) {
    try {
      return await overpassUna(q);
    } catch (e) {
      if (i >= intentos) throw e;
      console.log(`  reintento ${i} (${(e as Error).message.slice(0, 60)})…`);
      await new Promise((r) => setTimeout(r, 15_000 * i));
    }
  }
}

async function overpassUna(q: string): Promise<{ elements: Record<string, unknown>[] }> {
  const res = await fetch(OVERPASS, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded", "User-Agent": "CelayaReporta/0.1 (importador de calles)" },
    body: "data=" + encodeURIComponent(q),
    signal: AbortSignal.timeout(180_000),
  });
  if (!res.ok) throw new Error(`Overpass HTTP ${res.status}: ${(await res.text()).slice(0, 200)}`);
  return (await res.json()) as { elements: Record<string, unknown>[] };
}

const r6 = (n: number) => Math.round(n * 1e6) / 1e6;

async function main() {
  console.log("Descargando calles…");
  const calles = await overpass(`[out:json][timeout:170];way["highway"]["name"]["highway"!~"${EXCLUIR}"](${BBOX});out body geom;`);
  console.log(`  ${calles.elements.length} tramos`);

  console.log("Descargando colonias y lugares…");
  const lugares = await overpass(`[out:json][timeout:90];(
    node["place"~"neighbourhood|suburb|quarter|hamlet|village|locality"]["name"](${BBOX});
    way["place"~"neighbourhood|suburb|quarter"]["name"](${BBOX});
    way["landuse"="residential"]["name"](${BBOX});
  );out center tags;`);
  console.log(`  ${lugares.elements.length} lugares`);

  const nombresPorNodo = new Map<number, { lat: number; lng: number; nombres: Set<string> }>();
  const tramos: { n: string; p: number[] }[] = [];
  for (const el of calles.elements) {
    const nombre = String((el.tags as Record<string, string>)?.name ?? "").trim();
    const geom = el.geometry as { lat: number; lon: number }[] | undefined;
    const nodos = el.nodes as number[] | undefined;
    if (!nombre || !geom || geom.length < 2) continue;
    tramos.push({ n: nombre, p: geom.flatMap((g) => [r6(g.lat), r6(g.lon)]) });
    nodos?.forEach((id, i) => {
      const g = geom[i];
      if (!g) return;
      const x = nombresPorNodo.get(id) ?? { lat: g.lat, lng: g.lon, nombres: new Set<string>() };
      x.nombres.add(nombre);
      nombresPorNodo.set(id, x);
    });
  }
  const cruces: { a: string; b: string; lat: number; lng: number }[] = [];
  for (const x of nombresPorNodo.values()) {
    if (x.nombres.size < 2) continue;
    const ns = [...x.nombres];
    for (let i = 0; i < ns.length; i++)
      for (let j = i + 1; j < ns.length; j++) cruces.push({ a: ns[i]!, b: ns[j]!, lat: r6(x.lat), lng: r6(x.lng) });
  }
  const lugaresOut = lugares.elements
    .map((el) => {
      const t = el.tags as Record<string, string>;
      const c = (el.center as { lat: number; lon: number } | undefined) ?? (el.lat !== undefined ? { lat: el.lat as number, lon: el.lon as number } : undefined);
      if (!c || !t?.name) return null;
      return { n: t.name, lat: r6(c.lat), lng: r6(c.lon), tipo: t.place ?? t.landuse ?? "otro" };
    })
    .filter(Boolean);

  mkdirSync("./datos", { recursive: true });
  const salida = {
    generado: new Date().toISOString(),
    fuente: "© colaboradores de OpenStreetMap (ODbL) vía Overpass",
    bbox: BBOX,
    calles: tramos,
    cruces,
    lugares: lugaresOut,
  };
  writeFileSync("./datos/osm-celaya.json", JSON.stringify(salida));
  console.log(`Listo: ${tramos.length} tramos, ${cruces.length} cruces, ${lugaresOut.length} lugares → datos/osm-celaya.json`);
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
