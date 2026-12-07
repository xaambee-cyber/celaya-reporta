// Siembra reportes de ejemplo en un puente LOCAL (SIAC simulado) para grabar el centro de mando
// en el video demostrativo. Nunca contra el servidor oficial.
//   npx tsx eval/sembrar-video.ts http://localhost:8080
import { readFileSync, readdirSync } from "node:fs";
import { randomUUID } from "node:crypto";
import { TelefonoRemoto } from "./telefono-remoto.js";

const base = process.argv[2] ?? "http://localhost:8080";
if (!/localhost|127\.0\.0\.1/.test(base)) throw new Error("Solo contra un puente local.");

const osm = JSON.parse(readFileSync("./datos/osm-celaya.json", "utf8")) as { calles: { n: string; p: number[] }[] };
let semilla = 11;
const azar = () => ((semilla = (semilla * 16807) % 2147483647) / 2147483647);
const CENTRO = { lat: 20.5222, lng: -100.8135 };
// puntos sobre calles con nombre, a menos de 2.6 km del centro
const puntos = osm.calles
  .filter((c) => /^(Calle|Avenida|Av\.|Boulevard|Blvd)/i.test(c.n) && c.p.length >= 4)
  .map((c) => { const k = Math.floor(c.p.length / 4) * 2; return { lat: c.p[k]!, lng: c.p[k + 1]!, n: c.n }; })
  .filter((p) => Math.hypot((p.lat - CENTRO.lat) * 111, (p.lng - CENTRO.lng) * 104) < 2.6);

const foto = (dir: string) => {
  const fs = readdirSync(`./eval/fotos/${dir}`).filter((f) => f.endsWith(".jpg"));
  return readFileSync(`./eval/fotos/${dir}/${fs[Math.floor(azar() * fs.length)]}`).toString("base64");
};

const CASOS: { texto: string; foto?: string; vecinos?: number }[] = [
  { texto: "hay un bache enorme en medio de la calle, ya se cayeron dos motos", foto: "bache", vecinos: 3 },
  { texto: "la lampara del poste lleva una semana apagada y esta muy oscuro", vecinos: 2 },
  { texto: "se cayo un arbol y tapa la banqueta", foto: "arbol_caido", vecinos: 4 },
  { texto: "dejaron escombro y basura en la esquina desde hace dias", foto: "basura_via_publica" },
  { texto: "hay un perro muerto a media calle", foto: "animal_muerto" },
  { texto: "no paso el camion de la basura esta semana" , vecinos: 2},
  { texto: "bache profundo frente a la escuela primaria", foto: "bache" },
  { texto: "luminaria apagada en el parque, los niños juegan a oscuras" },
  { texto: "rama grande caida sobre los cables" , foto: "arbol_caido"},
  { texto: "tiraron llantas y basura en el camellon", foto: "basura_via_publica", vecinos: 2 },
  { texto: "otro bache en la avenida, esta creciendo", foto: "bache" },
  { texto: "la luz de la calle parpadea toda la noche" },
  { texto: "no han recogido la basura desde el lunes" },
  { texto: "gato muerto en la banqueta", foto: "animal_muerto" },
  { texto: "hoyo en el pavimento junto al tope", foto: "bache", vecinos: 5 },
  { texto: "arbol seco a punto de caerse sobre la calle" },
  { texto: "escombro de una obra tapando la calle", foto: "basura_via_publica" },
  { texto: "lampara apagada en la esquina, ya asaltaron a una señora", vecinos: 3 },
  { texto: "bache grande lleno de agua", foto: "bache" },
  { texto: "el camion de la basura no paso por la colonia" },
  { texto: "poste sin luz frente al templo" },
  { texto: "basura acumulada junto al contenedor", foto: "basura_via_publica" },
];

let tel = new TelefonoRemoto(base);
await tel.registrar();
for (let i = 0; i < CASOS.length; i++) {
  if (i > 0 && i % 5 === 0) { tel = new TelefonoRemoto(base, i % 2 ? "ios" : "android"); await tel.registrar(); }
  const caso = CASOS[i]!;
  const p = puntos[Math.floor(azar() * puntos.length)]!;
  const c = await tel.pedir("POST", "/v1/clasificar", { texto: caso.texto, foto: caso.foto ? foto(caso.foto) : undefined, lat: p.lat, lng: p.lng, precisionM: 8, enElLugar: true, capturadaEn: new Date().toISOString() });
  const pr = c.json;
  const colonia = pr.ubicacion?.colonias?.[0];
  if (c.status !== 200 || !pr.incidencia || !colonia) { console.log(i, "sin propuesta", c.status, JSON.stringify(pr).slice(0, 160)); continue; }
  const e = await tel.pedir("POST", "/v1/reportes", {
    idempotencia: randomUUID(), borradorId: pr.borradorId, incidenciaId: pr.incidencia.id, coloniaClave: colonia.clave,
    calle: pr.ubicacion.calle ?? "SIN NOMBRE", numero: pr.ubicacion.numero || "S/N",
    entre1: pr.ubicacion.entre1 ?? undefined, entre2: pr.ubicacion.entre2 ?? undefined,
    descripcion: caso.texto, lat: p.lat, lng: p.lng, precisionM: 8, enElLugar: true,
  });
  console.log(i, e.status, pr.incidencia.id, "·", pr.ubicacion.calle, "·", colonia.nombre);
  // otros vecinos que se suman (un solo folio)
  for (let v = 1; v < (caso.vecinos ?? 1); v++) {
    const t2 = new TelefonoRemoto(base, v % 2 ? "ios" : "android");
    await t2.registrar();
    const s = await t2.pedir("POST", `/v1/reportes/${e.json.id}/seguir`);
    if (s.status !== 200) console.log("  seguir", s.status);
  }
}
console.log("listo");
