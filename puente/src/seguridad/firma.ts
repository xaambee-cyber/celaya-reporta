// Cada solicitud la firma el teléfono con su llave privada (Keystore en Android,
// Secure Enclave en iOS); la llave nunca sale del chip. El puente verifica con
// la llave pública registrada. Así un token robado no basta para hacerse pasar
// por otro teléfono, y una solicitud capturada no se puede repetir.
import { createHash, createPublicKey, verify, type KeyObject } from "node:crypto";

export const VENTANA_MS = 5 * 60_000;

/** Texto canónico que firman las apps. Debe ser idéntico en Kotlin y Swift. */
export function textoCanonico(metodo: string, ruta: string, fecha: string, cuerpo: string): string {
  const h = createHash("sha256").update(cuerpo, "utf8").digest("hex");
  return `${metodo.toUpperCase()}\n${ruta}\n${fecha}\n${h}`;
}

export function llaveDesdeBase64(spkiBase64: string): KeyObject {
  const der = Buffer.from(spkiBase64, "base64");
  if (der.length < 60 || der.length > 200) throw new Error("llave pública con tamaño inválido");
  const k = createPublicKey({ key: der, format: "der", type: "spki" });
  if (k.asymmetricKeyType !== "ec") throw new Error("se esperaba una llave EC");
  const curva = k.asymmetricKeyDetails?.namedCurve;
  if (curva && curva !== "prime256v1") throw new Error("se esperaba la curva P-256");
  return k;
}

export function verificarFirma(llave: KeyObject, canonico: string, firmaBase64: string): boolean {
  try {
    return verify("sha256", Buffer.from(canonico, "utf8"), { key: llave, dsaEncoding: "der" }, Buffer.from(firmaBase64, "base64"));
  } catch {
    return false;
  }
}

export function fechaValida(fecha: string, ahora = Date.now()): boolean {
  const t = Date.parse(fecha);
  return Number.isFinite(t) && Math.abs(ahora - t) <= VENTANA_MS;
}

/** Recuerda firmas ya usadas durante la ventana para impedir repeticiones. */
export class AntiRepeticion {
  private vistas = new Map<string, number>();
  usar(firma: string, ahora = Date.now()): boolean {
    if (this.vistas.size > 50_000) {
      for (const [k, t] of this.vistas) if (ahora - t > VENTANA_MS * 2) this.vistas.delete(k);
    }
    if (this.vistas.has(firma)) return false;
    this.vistas.set(firma, ahora);
    return true;
  }
}
