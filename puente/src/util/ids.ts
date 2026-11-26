import { createHash, randomBytes } from "node:crypto";

const ALFABETO = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"; // sin 0/O ni 1/I para dictarlo por teléfono

/** Identificador corto, legible y difícil de adivinar (5 bits por carácter). */
export function idCorto(largo = 10): string {
  const b = randomBytes(largo);
  let s = "";
  for (let i = 0; i < largo; i++) s += ALFABETO[b[i]! % 32];
  return s;
}

export function idLargo(prefijo: string): string {
  return `${prefijo}_${randomBytes(12).toString("base64url")}`;
}

export function sha256(datos: string | Buffer): string {
  return createHash("sha256").update(datos).digest("hex");
}

/** Liga de Google Maps que abre el punto exacto en cualquier teléfono. */
export function ligaMaps(lat: number, lng: number): string {
  return `https://www.google.com/maps/search/?api=1&query=${lat.toFixed(6)},${lng.toFixed(6)}`;
}

/** Distancia en metros entre dos puntos (haversine). */
export function distanciaM(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const R = 6371000;
  const rad = Math.PI / 180;
  const dLat = (lat2 - lat1) * rad;
  const dLng = (lng2 - lng1) * rad;
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(lat1 * rad) * Math.cos(lat2 * rad) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.min(1, Math.sqrt(a)));
}
