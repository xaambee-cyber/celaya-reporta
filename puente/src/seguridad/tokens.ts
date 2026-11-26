// Tokens de sesión cortos (15 min) firmados con HMAC. Sin cuentas ni contraseñas:
// la identidad es la llave del teléfono.
import { createHmac, timingSafeEqual } from "node:crypto";

export const DURACION_MS = 15 * 60_000;

export function emitirToken(secreto: Buffer, dispositivoId: string, ahora = Date.now()): { token: string; expira: string } {
  const exp = ahora + DURACION_MS;
  const cuerpo = `${dispositivoId}.${exp}`;
  const mac = createHmac("sha256", secreto).update(cuerpo).digest("base64url");
  return { token: `${Buffer.from(cuerpo).toString("base64url")}.${mac}`, expira: new Date(exp).toISOString() };
}

export function verificarToken(secreto: Buffer, token: string, ahora = Date.now()): string | null {
  const [c, mac] = token.split(".");
  if (!c || !mac) return null;
  const cuerpo = Buffer.from(c, "base64url").toString("utf8");
  const esperado = createHmac("sha256", secreto).update(cuerpo).digest();
  const dado = Buffer.from(mac, "base64url");
  if (dado.length !== esperado.length || !timingSafeEqual(dado, esperado)) return null;
  const punto = cuerpo.lastIndexOf(".");
  const id = cuerpo.slice(0, punto);
  const exp = Number(cuerpo.slice(punto + 1));
  if (!id || !Number.isFinite(exp) || exp < ahora) return null;
  return id;
}
