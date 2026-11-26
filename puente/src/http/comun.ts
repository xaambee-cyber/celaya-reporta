// Piezas comunes de las rutas: errores, autenticación por firma y validación.
import type { FastifyReply, FastifyRequest } from "fastify";
import type { z } from "zod";
import type { Contexto } from "../contexto.js";
import { fechaValida, llaveDesdeBase64, textoCanonico, verificarFirma } from "../seguridad/firma.js";
import { verificarToken } from "../seguridad/tokens.js";
import type { KeyObject } from "node:crypto";

declare module "fastify" {
  interface FastifyRequest {
    rawBody?: string;
  }
}

export class ErrorHttp extends Error {
  constructor(
    readonly status: number,
    readonly codigo: string,
    message: string,
  ) {
    super(message);
  }
}

export function validar<T extends z.ZodTypeAny>(esquema: T, datos: unknown): z.infer<T> {
  const r = esquema.safeParse(datos);
  if (!r.success) {
    const p = r.error.issues[0];
    throw new ErrorHttp(400, "datos_invalidos", `Dato inválido${p ? ` en "${p.path.join(".")}": ${p.message}` : ""}`);
  }
  return r.data;
}

const cacheLlaves = new Map<string, KeyObject>();

/** Verifica token + firma del teléfono. Devuelve el id del dispositivo. */
export async function autenticar(ctx: Contexto, req: FastifyRequest): Promise<string> {
  const auth = req.headers.authorization ?? "";
  const token = auth.startsWith("Bearer ") ? auth.slice(7) : "";
  const id = token ? verificarToken(ctx.cfg.secretoTokens, token) : null;
  if (!id) throw new ErrorHttp(401, "sesion_vencida", "La sesión venció; la app la renueva sola.");

  const fecha = String(req.headers["x-fecha"] ?? "");
  const firma = String(req.headers["x-firma"] ?? "");
  if (!fecha || !firma || !fechaValida(fecha)) throw new ErrorHttp(401, "firma_invalida", "Falta la firma o la hora del teléfono está mal.");

  let llave = cacheLlaves.get(id);
  if (!llave) {
    const d = await ctx.db.uno<{ llave_publica: string }>("SELECT llave_publica FROM dispositivo WHERE id = $1", [id]);
    if (!d) throw new ErrorHttp(401, "dispositivo_desconocido", "Este teléfono ya no está registrado.");
    llave = llaveDesdeBase64(d.llave_publica);
    cacheLlaves.set(id, llave);
  }
  const canonico = textoCanonico(req.method, req.url, fecha, req.rawBody ?? "");
  if (!verificarFirma(llave, canonico, firma)) throw new ErrorHttp(401, "firma_invalida", "La firma no coincide.");
  if (req.method !== "GET" && !ctx.antiRepeticion.usar(firma)) throw new ErrorHttp(409, "repetida", "Esta solicitud ya se había recibido.");
  return id;
}

export function olvidarLlave(id: string): void {
  cacheLlaves.delete(id);
}

export function limitar(ctx: Contexto, clave: string, regla: { maximo: number; ventanaMs: number }): void {
  if (!ctx.limitador.permitir(clave, regla)) {
    throw new ErrorHttp(429, "demasiadas", "Demasiados intentos seguidos. Espera un momento y vuelve a intentar.");
  }
}

export function manejarError(error: unknown, _req: FastifyRequest, res: FastifyReply, ctx: Contexto): void {
  if (error instanceof ErrorHttp) {
    void res.status(error.status).send({ error: { codigo: error.codigo, mensaje: error.message } });
    return;
  }
  const e = error as { statusCode?: number; code?: string; message?: string };
  if (e.statusCode === 413 || e.code === "FST_ERR_CTP_BODY_TOO_LARGE") {
    void res.status(413).send({ error: { codigo: "muy_grande", mensaje: "La foto pesa demasiado." } });
    return;
  }
  if (e.statusCode && e.statusCode < 500) {
    void res.status(e.statusCode).send({ error: { codigo: "solicitud", mensaje: "Solicitud inválida." } });
    return;
  }
  ctx.log.error({ err: e.message }, "error no controlado");
  void res.status(500).send({ error: { codigo: "interno", mensaje: "Algo falló de nuestro lado. Intenta de nuevo." } });
}

/** Hora local de Celaya en texto (para que la IA sepa si es de noche). */
export function horaCelaya(d = new Date()): string {
  return new Intl.DateTimeFormat("es-MX", {
    timeZone: "America/Mexico_City",
    weekday: "long",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  }).format(d);
}

/** Celaya y alrededores. Fuera de aquí no se acepta el reporte. */
export function dentroDeCelaya(lat: number, lng: number): boolean {
  return lat >= 20.35 && lat <= 20.72 && lng >= -101.06 && lng <= -100.6;
}
