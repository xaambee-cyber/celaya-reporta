// Recorrido completo como lo hace la app: registrarse → clasificar → enviar →
// seguimiento → encuesta. Con SIAC e IA simulados y base en memoria.
import { afterAll, beforeAll, describe, expect, it } from "vitest";
import { randomUUID } from "node:crypto";
import { CENTRO, jpegFalso, levantar, Telefono, type Contexto } from "./ayuda.js";
import { sondear } from "../src/tareas/sondeo.js";
import { procesarCola } from "../src/tareas/envio-siac.js";
import type { FastifyInstance } from "fastify";

let ctx: Contexto;
let app: FastifyInstance;
let tel: Telefono;

beforeAll(async () => {
  ({ ctx, app } = await levantar());
  tel = new Telefono(app);
  expect((await tel.registrar()).statusCode).toBe(200);
}, 60_000);

afterAll(async () => {
  await app.close();
  await ctx.db.cerrar();
});

async function clasificar(datos: Record<string, unknown>) {
  return tel.pedir("POST", "/v1/clasificar", { lat: CENTRO.lat, lng: CENTRO.lng, precisionM: 8, enElLugar: true, ...datos });
}

describe("seguridad", () => {
  it("rechaza sin token, con firma alterada y repeticiones", async () => {
    expect((await app.inject({ method: "GET", url: "/v1/reportes" })).statusCode).toBe(401);
    const cuerpo = JSON.stringify({ texto: "bache", lat: CENTRO.lat, lng: CENTRO.lng, enElLugar: true });
    const h = tel.firmar("POST", "/v1/clasificar", cuerpo);
    const otro = JSON.stringify({ texto: "otra cosa", lat: CENTRO.lat, lng: CENTRO.lng, enElLugar: true });
    const alterada = await app.inject({ method: "POST", url: "/v1/clasificar", payload: otro, headers: { "content-type": "application/json", authorization: `Bearer ${tel.token}`, ...h } });
    expect(alterada.statusCode).toBe(401);
    const ok = await app.inject({ method: "POST", url: "/v1/clasificar", payload: cuerpo, headers: { "content-type": "application/json", authorization: `Bearer ${tel.token}`, ...h } });
    expect(ok.statusCode).toBe(200);
    const repetida = await app.inject({ method: "POST", url: "/v1/clasificar", payload: cuerpo, headers: { "content-type": "application/json", authorization: `Bearer ${tel.token}`, ...h } });
    expect(repetida.statusCode).toBe(409);
  });

  it("rechaza firmas con hora vieja", async () => {
    const cuerpo = JSON.stringify({ texto: "bache", lat: CENTRO.lat, lng: CENTRO.lng, enElLugar: true });
    const h = tel.firmar("POST", "/v1/clasificar", cuerpo, new Date(Date.now() - 20 * 60_000).toISOString());
    const r = await app.inject({ method: "POST", url: "/v1/clasificar", payload: cuerpo, headers: { "content-type": "application/json", authorization: `Bearer ${tel.token}`, ...h } });
    expect(r.statusCode).toBe(401);
  });

  it("solo acepta fotos tomadas en el momento y dentro de Celaya", async () => {
    const vieja = await clasificar({ foto: jpegFalso(), capturadaEn: new Date(Date.now() - 3 * 3600_000).toISOString() });
    expect(vieja.json().error.codigo).toBe("foto_vieja");
    const lejos = await tel.pedir("POST", "/v1/clasificar", { texto: "bache", lat: 19.43, lng: -99.13, enElLugar: true });
    expect(lejos.json().error.codigo).toBe("fuera_de_celaya");
  });
});

describe("recorrido del vecino", () => {
  let borradorId = "";
  let reporteId = "";
  let colonia = 0;

  it("clasifica por texto y llena la ubicación sola", async () => {
    const r = await clasificar({ texto: "La lámpara del poste está apagada y está bien oscuro" });
    expect(r.statusCode).toBe(200);
    const p = r.json();
    expect(p.tipo).toBe("propuesta");
    expect(p.incidencia.id).toBe("lampara_apagada");
    expect(p.incidencia.servicioClave).toBe(15);
    expect(p.incidencia.plazoDias).toBe(5);
    expect(p.ubicacion.mapsUrl).toContain("google.com/maps");
    expect(p.ubicacion.calle).toBeTruthy();
    expect(p.ia.simulada).toBe(true);
    borradorId = p.borradorId;
    colonia = p.ubicacion.colonias[0]?.clave ?? 2; // 2 = ZONA CENTRO
  });

  it("envía al SIAC y regresa folio de inmediato", async () => {
    const r = await tel.pedir("POST", "/v1/reportes", {
      idempotencia: randomUUID(),
      borradorId,
      incidenciaId: "lampara_apagada",
      coloniaClave: colonia,
      calle: "Portal Independencia",
      numero: "S/N",
      descripcion: "frente al jardín",
      lat: CENTRO.lat,
      lng: CENTRO.lng,
      precisionM: 8,
      enElLugar: true,
      contacto: { nombre: "Vecina Prueba", telefono: "+52 461 123 4567" },
    });
    expect(r.statusCode).toBe(200);
    const rep = r.json();
    expect(rep.estado).toBe("enviado");
    expect(Number(rep.folio)).toBeGreaterThan(90000);
    expect(rep.estatusTexto).toBe("Recibido");
    reporteId = rep.id;
    // El contacto ya no está en la base.
    const e = await ctx.db.uno<{ contacto_cifrado: string | null }>("SELECT contacto_cifrado FROM envio_siac WHERE reporte_id = $1", [reporteId]);
    expect(e?.contacto_cifrado).toBeNull();
    // Lo que recibió el SIAC lleva la liga de Maps.
    const enviado = ctx.siac.simulado!.registrados().at(-1)!;
    expect(enviado.peticion).toContain("google.com/maps");
    expect(enviado.peticion).toContain("IA 90%");
  });

  it("la misma llave no crea dos reportes", async () => {
    const llave = randomUUID();
    const datos = { idempotencia: llave, incidenciaId: "calle_sucia", coloniaClave: colonia, calle: "Hidalgo", lat: CENTRO.lat + 0.002, lng: CENTRO.lng, enElLugar: false };
    const a = (await tel.pedir("POST", "/v1/reportes", datos)).json();
    const b = (await tel.pedir("POST", "/v1/reportes", datos)).json();
    expect(a.id).toBe(b.id);
  });

  it("sigue el estatus hasta Resuelto y pide la encuesta", async () => {
    ctx.siac.simulado!.avance = { enProceso: 0, terminado: 0 };
    await ctx.db.q("UPDATE reporte SET proxima_consulta = now() - interval '1 minute' WHERE id = $1", [reporteId]);
    await sondear(ctx);
    const d = (await tel.pedir("GET", `/v1/reportes/${reporteId}`)).json();
    expect(d.estatus).toBe(3);
    expect(d.estatusTexto).toBe("Resuelto");
    expect(d.eventos.map((e: { texto: string }) => e.texto)).toContain("Resuelto");
    const enc = await tel.pedir("POST", `/v1/reportes/${reporteId}/encuesta`, { rapidez: "Rapido", calidad: "Excelente", atencion: "Excelente" });
    expect(enc.statusCode).toBe(200);
  });

  it("otro teléfono no puede ver mi reporte", async () => {
    const otro = new Telefono(app);
    await otro.registrar();
    expect((await otro.pedir("GET", `/v1/reportes/${reporteId}`)).statusCode).toBe(404);
  });
});

describe("casos especiales", () => {
  it("con solo foto y la IA simulada, pregunta con opciones", async () => {
    const p = (await clasificar({ foto: jpegFalso(), capturadaEn: new Date().toISOString() })).json();
    expect(p.tipo).toBe("pregunta");
    expect(p.alternativas.length).toBe(3);
    expect(p.fotoAdjunta).toBe(true);
  });

  it("foto de broma: a mano y sin adjuntar la foto", async () => {
    const p = (await clasificar({ foto: jpegFalso(), capturadaEn: new Date().toISOString(), texto: "prueba de broma" })).json();
    expect(p.tipo).toBe("foto_dudosa");
    expect(p.fotoAdjunta).toBe(false);
  });

  it("foto ilegible: se le avisa", async () => {
    const p = (await clasificar({ foto: jpegFalso(1500), capturadaEn: new Date().toISOString(), texto: "algo" })).json();
    expect(p.tipo).toBe("foto_ilegible");
  });

  it("fugas a JUMAPA con su guía", async () => {
    const p = (await clasificar({ texto: "hay una fuga de agua enorme en la esquina" })).json();
    expect(p.tipo).toBe("externo");
    expect(p.guia).toBe("jumapa");
  });

  it("bache: en simulado existe un servicio de prueba; en real sin clave queda esperando", async () => {
    const p = (await clasificar({ texto: "hay un bache enorme" })).json();
    expect(p.incidencia.id).toBe("bache");
    expect(p.incidencia.disponible).toBe(true);
  });

  it("un bache, un reporte: el segundo vecino ve el existente y se suma", async () => {
    const llave = () => randomUUID();
    const punto = { lat: CENTRO.lat + 0.01, lng: CENTRO.lng + 0.01 };
    await tel.pedir("POST", "/v1/reportes", { idempotencia: llave(), incidenciaId: "bache", coloniaClave: 2, calle: "Av. X", ...punto, enElLugar: true });
    const vecino = new Telefono(app);
    await vecino.registrar();
    const p = (await vecino.pedir("POST", "/v1/clasificar", { texto: "bache grande", ...punto, enElLugar: true })).json();
    expect(p.cercanos.length).toBe(1);
    const s = await vecino.pedir("POST", `/v1/reportes/${p.cercanos[0].reporteId}/seguir`);
    expect(s.json().vecinosSumados).toBe(1);
    expect((await vecino.pedir("GET", "/v1/reportes")).json().reportes).toHaveLength(1);
  });

  it("si el SIAC no responde antes de conectar, reintenta; si se cae después, no duplica", async () => {
    const sim = ctx.siac.simulado!;
    sim.fallar = "antes";
    const a = (await tel.pedir("POST", "/v1/reportes", { idempotencia: randomUUID(), incidenciaId: "graffiti_puente", coloniaClave: 2, calle: "Puente", lat: CENTRO.lat + 0.02, lng: CENTRO.lng, enElLugar: true })).json();
    expect(a.estado).toBe("enviando");
    sim.fallar = null;
    await ctx.db.q("UPDATE envio_siac SET siguiente_intento = now() WHERE reporte_id = $1", [a.id]);
    await procesarCola(ctx);
    expect((await tel.pedir("GET", `/v1/reportes/${a.id}`)).json().estado).toBe("enviado");

    sim.fallar = "despues";
    const antes = sim.registrados().length;
    const b = (await tel.pedir("POST", "/v1/reportes", { idempotencia: randomUUID(), incidenciaId: "graffiti_puente", coloniaClave: 2, calle: "Puente", lat: CENTRO.lat + 0.03, lng: CENTRO.lng, enElLugar: true })).json();
    sim.fallar = null;
    expect(b.estado).toBe("verificando");
    await procesarCola(ctx);
    expect(sim.registrados().length).toBe(antes + 1); // no se reenvió
  });

  it("borrar mis datos rompe el vínculo con los reportes", async () => {
    const t = new Telefono(app);
    await t.registrar();
    await t.pedir("POST", "/v1/reportes", { idempotencia: randomUUID(), incidenciaId: "calle_sucia", coloniaClave: 2, calle: "Z", lat: CENTRO.lat - 0.01, lng: CENTRO.lng, enElLugar: true });
    expect((await t.pedir("DELETE", "/v1/dispositivos/yo")).statusCode).toBe(200);
    expect((await ctx.db.q("SELECT 1 FROM reporte WHERE dispositivo_id = $1", [t.id])).length).toBe(0);
  });

  it("la página de la cuadrilla no muestra datos personales", async () => {
    const r = await ctx.db.uno<{ token_publico: string }>("SELECT token_publico FROM reporte WHERE descripcion = 'frente al jardín'");
    const html = (await app.inject({ method: "GET", url: `/e/${r!.token_publico}` })).body;
    expect(html).toContain("Abrir en Google Maps");
    expect(html).not.toContain("Vecina Prueba");
    expect(html).not.toContain("461");
  });
});
