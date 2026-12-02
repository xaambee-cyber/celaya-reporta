// Configuración del puente. Todo sale de variables de entorno y se valida al
// arrancar: en producción el servidor se NIEGA a levantarse si falta un secreto.
import { randomBytes } from "node:crypto";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { z } from "zod";

const esquema = z.object({
  ENTORNO: z.enum(["desarrollo", "produccion"]).default("desarrollo"),
  PUERTO: z.coerce.number().int().default(8080),
  HOST: z.string().default("0.0.0.0"),
  /** Dirección pública del puente: se usa en las ligas de foto que ve la cuadrilla. */
  URL_PUBLICA: z.string().url().default("http://localhost:8080"),

  DB_MODO: z.enum(["pglite", "postgres"]).default("pglite"),
  DATABASE_URL: z.string().optional(),
  PGLITE_DIR: z.string().default("./datos/pg"),

  /** "simulado" nunca toca el SIAC real. "real" habla con el servicio del municipio. */
  SIAC_MODO: z.enum(["simulado", "real"]).default("simulado"),
  SIAC_URL: z.string().url().default("http://td.celaya.biz:9095/WebService.asmx"),
  /**
   * Catálogos completos (24 áreas). El servicio HTTPS del hackathon solo publica 3 áreas
   * en su catálogo, pero comparte los folios con este: se registra y consulta por HTTPS
   * y los catálogos se leen de aquí. Vacío = se usa SIAC_URL también para los catálogos.
   */
  SIAC_URL_CATALOGOS: z.string().url().optional(),
  SIAC_TIMEOUT_MS: z.coerce.number().int().default(15_000),
  /** Clave de servicio para baches: el catálogo de pruebas no trae ninguna. */
  SIAC_SERVICIO_BACHES: z.string().optional(),
  /**
   * Marca los envíos al SIAC real como prueba ("PRUEBA TECNICA - NO ATENDER" y datos
   * de contacto ficticios). "auto" = sí fuera de producción. En el servidor del
   * hackathon va en "si": el SIAC de pruebas del municipio no debe recibir datos reales.
   */
  SIAC_PRUEBA: z.enum(["auto", "si", "no"]).default("auto"),
  PETICION_MAX: z.coerce.number().int().default(1000),

  IA_MODO: z.enum(["simulado", "gemini"]).default("simulado"),
  GEMINI_API_KEY: z.string().optional(),
  /** 2.5 ya no se da a proyectos nuevos y 2.5 Flash se apaga el 1-dic-2026. */
  GEMINI_MODELO: z.string().default("gemini-3.5-flash-lite"),
  /** Modelo mayor para los casos dudosos. Vacío = no escalar. */
  GEMINI_MODELO_ESCALA: z.string().default("gemini-3.8-flash"),
  IA_TIMEOUT_MS: z.coerce.number().int().default(8_000),

  SECRETO_TOKENS: z.string().optional(),
  /** 32 bytes en base64 (AES-256-GCM) para el contacto que espera en la cola. */
  CLAVE_CIFRADO: z.string().optional(),

  EVIDENCIAS_DIR: z.string().default("./datos/evidencias"),
  EVIDENCIAS_DIAS: z.coerce.number().int().default(120),
  OSM_ARCHIVO: z.string().default("./datos/osm-celaya.json"),
  CATALOGOS_DIR: z.string().default("./datos/siac-catalogos"),
  SONDEO_MS: z.coerce.number().int().default(5 * 60_000),
  ENVIO_MS: z.coerce.number().int().default(20_000),
  /** Clave para entrar al centro de mando (/centro). Sin ella, el centro queda apagado en producción. */
  CENTRO_CLAVE: z.string().min(6).optional(),
  CENTRO_DIR: z.string().default("./publico/centro"),
  /** Desactiva las tareas de fondo (pruebas automáticas). */
  SIN_TAREAS: z.coerce.boolean().default(false),
});

export type Config = z.infer<typeof esquema> & {
  secretoTokens: Buffer;
  claveCifrado: Buffer;
  /** En SIAC real fuera de producción se mandan datos de prueba, nunca los del vecino. */
  modoPruebaSiac: boolean;
};

function secretosDesarrollo(ruta: string): { tokens: string; cifrado: string } {
  if (existsSync(ruta)) return JSON.parse(readFileSync(ruta, "utf8"));
  const s = { tokens: randomBytes(48).toString("base64"), cifrado: randomBytes(32).toString("base64") };
  mkdirSync(dirname(ruta), { recursive: true });
  writeFileSync(ruta, JSON.stringify(s, null, 2));
  return s;
}

export function cargarConfig(env: NodeJS.ProcessEnv = process.env): Config {
  const base = esquema.parse(env);
  const faltan: string[] = [];
  let tokens = base.SECRETO_TOKENS;
  let cifrado = base.CLAVE_CIFRADO;

  if (base.ENTORNO === "produccion") {
    if (!tokens || tokens.length < 32) faltan.push("SECRETO_TOKENS (mínimo 32 caracteres)");
    if (!cifrado) faltan.push("CLAVE_CIFRADO (32 bytes en base64)");
    if (base.DB_MODO === "postgres" && !base.DATABASE_URL) faltan.push("DATABASE_URL");
    if (base.IA_MODO === "gemini" && !base.GEMINI_API_KEY) faltan.push("GEMINI_API_KEY");
    if (base.URL_PUBLICA.startsWith("http://")) faltan.push("URL_PUBLICA con https://");
  } else if (!tokens || !cifrado) {
    const dev = secretosDesarrollo("./datos/secretos-dev.json");
    tokens ??= dev.tokens;
    cifrado ??= dev.cifrado;
  }
  if (base.DB_MODO === "postgres" && !base.DATABASE_URL) faltan.push("DATABASE_URL");
  if (base.IA_MODO === "gemini" && !base.GEMINI_API_KEY) faltan.push("GEMINI_API_KEY");
  if (faltan.length) {
    throw new Error(`Configuración incompleta, el puente no arranca. Falta: ${[...new Set(faltan)].join(", ")}`);
  }

  const claveCifrado = Buffer.from(cifrado!, "base64");
  if (claveCifrado.length !== 32) throw new Error("CLAVE_CIFRADO debe decodificar a 32 bytes");

  return {
    ...base,
    CENTRO_CLAVE: base.CENTRO_CLAVE ?? (base.ENTORNO === "produccion" ? undefined : "centro-celaya"),
    secretoTokens: Buffer.from(tokens!, "utf8"),
    claveCifrado,
    modoPruebaSiac:
      base.SIAC_MODO === "real" &&
      (base.SIAC_PRUEBA === "si" || (base.SIAC_PRUEBA === "auto" && base.ENTORNO !== "produccion")),
  };
}
