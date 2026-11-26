// AES-256-GCM para el contacto del vecino mientras el reporte espera en la cola.
// Se borra en cuanto el SIAC devuelve folio.
import { createCipheriv, createDecipheriv, randomBytes } from "node:crypto";

export function cifrar(clave: Buffer, texto: string): string {
  const iv = randomBytes(12);
  const c = createCipheriv("aes-256-gcm", clave, iv);
  const datos = Buffer.concat([c.update(texto, "utf8"), c.final()]);
  return ["v1", iv.toString("base64"), c.getAuthTag().toString("base64"), datos.toString("base64")].join(".");
}

export function descifrar(clave: Buffer, sobre: string): string {
  const [v, iv, tag, datos] = sobre.split(".");
  if (v !== "v1" || !iv || !tag || !datos) throw new Error("sobre cifrado inválido");
  const d = createDecipheriv("aes-256-gcm", clave, Buffer.from(iv, "base64"));
  d.setAuthTag(Buffer.from(tag, "base64"));
  return Buffer.concat([d.update(Buffer.from(datos, "base64")), d.final()]).toString("utf8");
}
