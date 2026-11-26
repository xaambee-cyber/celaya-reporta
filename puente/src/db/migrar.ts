// Aplica las migraciones SQL en orden, una sola vez cada una.
import { readdirSync, readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import type { Db } from "./conexion.js";

const carpeta = join(dirname(fileURLToPath(import.meta.url)), "migraciones");

export async function migrar(db: Db, log: (m: string) => void = () => undefined): Promise<void> {
  await db.ejecutar(`CREATE TABLE IF NOT EXISTS migraciones (
    nombre text PRIMARY KEY, aplicada timestamptz NOT NULL DEFAULT now())`);
  const hechas = new Set((await db.q<{ nombre: string }>("SELECT nombre FROM migraciones")).map((r) => r.nombre));
  const archivos = readdirSync(carpeta).filter((f) => f.endsWith(".sql")).sort();
  for (const f of archivos) {
    if (hechas.has(f)) continue;
    const sql = readFileSync(join(carpeta, f), "utf8");
    await db.transaccion(async (tx) => {
      await tx.ejecutar(sql);
      await tx.q("INSERT INTO migraciones (nombre) VALUES ($1)", [f]);
    });
    log(`migración aplicada: ${f}`);
  }
}

// Uso directo: npm run migrar
if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const { cargarConfig } = await import("../config.js");
  const { conectar } = await import("./conexion.js");
  const cfg = cargarConfig();
  const db = await conectar(cfg);
  await migrar(db, console.log);
  await db.cerrar();
}
