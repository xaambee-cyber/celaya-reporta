// Un "teléfono" de prueba que habla con un puente REAL por HTTP, igual que las apps:
// llave P-256 propia, cada solicitud firmada (método, ruta, fecha y hash del cuerpo).
// Lo usan la medición de extremo a extremo y la prueba de carga.
import { generateKeyPairSync, sign, type KeyObject } from "node:crypto";
import { textoCanonico } from "../src/seguridad/firma.js";

export class TelefonoRemoto {
  private priv: KeyObject;
  readonly llavePublica: string;
  token = "";
  id = "";

  constructor(
    readonly base: string,
    private plataforma: "android" | "ios" = "android",
  ) {
    const par = generateKeyPairSync("ec", { namedCurve: "prime256v1" });
    this.priv = par.privateKey;
    this.llavePublica = par.publicKey.export({ format: "der", type: "spki" }).toString("base64");
  }

  private cabeceras(metodo: string, ruta: string, cuerpo: string): Record<string, string> {
    const fecha = new Date().toISOString();
    const firma = sign("sha256", Buffer.from(textoCanonico(metodo, ruta, fecha, cuerpo)), { key: this.priv, dsaEncoding: "der" }).toString("base64");
    return { "x-fecha": fecha, "x-firma": firma };
  }

  async registrar(): Promise<void> {
    const cuerpo = JSON.stringify({ llavePublica: this.llavePublica, plataforma: this.plataforma, modelo: "Banco de pruebas", versionApp: "medicion" });
    const r = await fetch(this.base + "/v1/dispositivos", {
      method: "POST",
      headers: { "content-type": "application/json", ...this.cabeceras("POST", "/v1/dispositivos", cuerpo) },
      body: cuerpo,
    });
    if (!r.ok) throw new Error(`registro: HTTP ${r.status} ${await r.text()}`);
    const j = (await r.json()) as { token: string; dispositivoId: string };
    this.token = j.token;
    this.id = j.dispositivoId;
  }

  /** Devuelve estado HTTP, JSON y milisegundos de ida y vuelta. */
  async pedir<T = any>(metodo: "GET" | "POST" | "DELETE", ruta: string, datos?: unknown): Promise<{ status: number; json: T; ms: number }> {
    const cuerpo = datos === undefined ? "" : JSON.stringify(datos);
    const t0 = performance.now();
    const r = await fetch(this.base + ruta, {
      method: metodo,
      headers: {
        ...(datos === undefined ? {} : { "content-type": "application/json" }),
        authorization: `Bearer ${this.token}`,
        ...this.cabeceras(metodo, ruta, cuerpo),
      },
      body: datos === undefined ? undefined : cuerpo,
    });
    const texto = await r.text();
    const ms = performance.now() - t0;
    let json: any = null;
    try {
      json = JSON.parse(texto);
    } catch {
      json = { crudo: texto.slice(0, 300) };
    }
    return { status: r.status, json, ms };
  }
}

/** Puntos reales de Celaya (calles con nombre en OSM), para no mandar todo al mismo lugar. */
export const PUNTOS_CELAYA = [
  { lat: 20.5222, lng: -100.8122, nombre: "Jardín Principal" },
  { lat: 20.5287, lng: -100.8156, nombre: "Av. Irrigación" },
  { lat: 20.5139, lng: -100.8204, nombre: "Eje Juan Pablo II" },
  { lat: 20.5361, lng: -100.8002, nombre: "Col. Las Insurgentes" },
  { lat: 20.5072, lng: -100.8301, nombre: "Col. Villas del Benavente" },
  { lat: 20.5418, lng: -100.8231, nombre: "Av. El Sauz" },
  { lat: 20.5195, lng: -100.7972, nombre: "Col. Alameda" },
  { lat: 20.5303, lng: -100.8372, nombre: "Col. Rosalinda" },
];
