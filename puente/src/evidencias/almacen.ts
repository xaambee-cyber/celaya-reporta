// Fotos: en disco (volumen de Docker en producción). Solo JPEG, máximo 1.5 MB.
// La foto ya llega difuminada y sin metadatos desde el teléfono.
import { mkdirSync, readFileSync, rmSync, writeFileSync, existsSync } from "node:fs";
import { join } from "node:path";
import { sha256 } from "../util/ids.js";

export const MAX_BYTES = 1_500_000;

export function esJpeg(b: Buffer): boolean {
  return b.length > 4 && b[0] === 0xff && b[1] === 0xd8 && b[2] === 0xff;
}

export class Almacen {
  constructor(private dir: string) {
    mkdirSync(dir, { recursive: true });
  }

  guardar(id: string, jpeg: Buffer): { ruta: string; sha256: string; bytes: number } {
    if (!esJpeg(jpeg)) throw new Error("La foto debe ser JPEG");
    if (jpeg.length > MAX_BYTES) throw new Error("La foto pesa demasiado");
    const ruta = `${id}.jpg`;
    writeFileSync(join(this.dir, ruta), jpeg);
    return { ruta, sha256: sha256(jpeg), bytes: jpeg.length };
  }

  leer(ruta: string): Buffer | null {
    if (!/^[A-Za-z0-9_-]+\.jpg$/.test(ruta)) return null; // nunca rutas con ../
    const p = join(this.dir, ruta);
    return existsSync(p) ? readFileSync(p) : null;
  }

  borrar(ruta: string): void {
    if (!/^[A-Za-z0-9_-]+\.jpg$/.test(ruta)) return;
    rmSync(join(this.dir, ruta), { force: true });
  }
}
