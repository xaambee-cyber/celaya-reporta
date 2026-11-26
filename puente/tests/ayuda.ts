// Un "teléfono de prueba": crea su llave P-256, se registra y firma cada solicitud
// exactamente como lo hace la app Android.
import { generateKeyPairSync, sign, type KeyObject } from "node:crypto";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import type { FastifyInstance } from "fastify";
import { cargarConfig } from "../src/config.js";
import { crearContexto, crearServidor, type Opciones } from "../src/app.js";
import type { Contexto } from "../src/contexto.js";
import { textoCanonico } from "../src/seguridad/firma.js";

export async function levantar(extra: Record<string, string> = {}, op: Opciones = {}) {
  const tmp = mkdtempSync(join(tmpdir(), "celaya-"));
  const cfg = cargarConfig({
    ENTORNO: "desarrollo",
    SECRETO_TOKENS: "x".repeat(48),
    CLAVE_CIFRADO: Buffer.alloc(32, 7).toString("base64"),
    EVIDENCIAS_DIR: join(tmp, "ev"),
    CATALOGOS_DIR: "./datos/siac-catalogos",
    OSM_ARCHIVO: "./datos/osm-celaya.json",
    URL_PUBLICA: "https://reporta.ejemplo.mx",
    SIN_TAREAS: "true",
    ...extra,
  });
  const silencio = { info: () => undefined, warn: () => undefined, error: () => undefined };
  const ctx = await crearContexto(cfg, { memoria: true, log: silencio, ...op });
  const app = crearServidor(ctx);
  await app.ready();
  return { ctx, app };
}

export class Telefono {
  private priv: KeyObject;
  readonly llavePublica: string;
  token = "";
  id = "";

  constructor(private app: FastifyInstance) {
    const par = generateKeyPairSync("ec", { namedCurve: "prime256v1" });
    this.priv = par.privateKey;
    this.llavePublica = par.publicKey.export({ format: "der", type: "spki" }).toString("base64");
  }

  firmar(metodo: string, url: string, cuerpo: string, fecha = new Date().toISOString()) {
    const firma = sign("sha256", Buffer.from(textoCanonico(metodo, url, fecha, cuerpo)), { key: this.priv, dsaEncoding: "der" }).toString("base64");
    return { "x-fecha": fecha, "x-firma": firma };
  }

  async registrar() {
    const cuerpo = JSON.stringify({ llavePublica: this.llavePublica, plataforma: "android", modelo: "Prueba" });
    const r = await this.app.inject({ method: "POST", url: "/v1/dispositivos", payload: cuerpo, headers: { "content-type": "application/json", ...this.firmar("POST", "/v1/dispositivos", cuerpo) } });
    const j = r.json();
    this.token = j.token;
    this.id = j.dispositivoId;
    return r;
  }

  async pedir(metodo: "GET" | "POST" | "DELETE", url: string, datos?: unknown) {
    const cuerpo = datos === undefined ? "" : JSON.stringify(datos);
    return this.app.inject({
      method: metodo,
      url,
      payload: datos === undefined ? undefined : cuerpo,
      headers: { ...(datos === undefined ? {} : { "content-type": "application/json" }), authorization: `Bearer ${this.token}`, ...this.firmar(metodo, url, cuerpo) },
    });
  }
}

/** JPEG mínimo válido (1x1) más relleno para que "pese" como foto. */
export function jpegFalso(bytes = 20_000): string {
  const cabecera = Buffer.from("/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA=", "base64");
  return Buffer.concat([cabecera, Buffer.alloc(Math.max(0, bytes - cabecera.length), 0x20)]).toString("base64");
}

/** Centro de Celaya (Jardín Principal). */
export const CENTRO = { lat: 20.5222, lng: -100.8122 };

export type { Contexto };
