// Una sola interfaz para dos motores:
//  - PGlite: PostgreSQL completo dentro del proceso (desarrollo y pruebas, sin instalar nada).
//  - PostgreSQL real (producción, docker-compose).
// Las consultas son las mismas en los dos; por eso NO se usa PostGIS: a la escala de
// Celaya (~1,000 reportes al mes) la distancia se calcula con la fórmula de haversine.
import { mkdirSync } from "node:fs";
import type { Config } from "../config.js";

export interface Db {
  q<T = Record<string, unknown>>(sql: string, params?: unknown[]): Promise<T[]>;
  uno<T = Record<string, unknown>>(sql: string, params?: unknown[]): Promise<T | undefined>;
  ejecutar(sqlVarias: string): Promise<void>;
  transaccion<T>(fn: (tx: Db) => Promise<T>): Promise<T>;
  cerrar(): Promise<void>;
}

export async function conectar(cfg: Pick<Config, "DB_MODO" | "DATABASE_URL" | "PGLITE_DIR">, memoria = false): Promise<Db> {
  if (cfg.DB_MODO === "postgres") return conectarPostgres(cfg.DATABASE_URL!);
  return conectarPglite(memoria ? undefined : cfg.PGLITE_DIR);
}

async function conectarPglite(dir?: string): Promise<Db> {
  const { PGlite } = await import("@electric-sql/pglite");
  if (dir) mkdirSync(dir, { recursive: true });
  const pg = dir ? new PGlite(dir) : new PGlite();
  await pg.waitReady;
  // PGlite tiene una sola conexión: las transacciones se serializan con una cola.
  let cola: Promise<unknown> = Promise.resolve();
  const enCola = <T>(fn: () => Promise<T>): Promise<T> => {
    const p = cola.then(fn, fn);
    cola = p.catch(() => undefined);
    return p;
  };
  const crudo: Db = {
    async q(sql, params = []) {
      const r = await pg.query(sql, params as unknown[]);
      return r.rows as never[];
    },
    async uno(sql, params = []) {
      const r = await pg.query(sql, params as unknown[]);
      return r.rows[0] as never;
    },
    async ejecutar(sql) {
      await pg.exec(sql);
    },
    transaccion: async () => {
      throw new Error("no anidar transacciones");
    },
    async cerrar() {
      await pg.close();
    },
  };
  return {
    q: (s, p) => enCola(() => crudo.q(s, p)),
    uno: (s, p) => enCola(() => crudo.uno(s, p)),
    ejecutar: (s) => enCola(() => crudo.ejecutar(s)),
    transaccion: (fn) =>
      enCola(async () => {
        await pg.exec("BEGIN");
        try {
          const r = await fn(crudo);
          await pg.exec("COMMIT");
          return r;
        } catch (e) {
          await pg.exec("ROLLBACK");
          throw e;
        }
      }),
    cerrar: () => crudo.cerrar(),
  };
}

async function conectarPostgres(url: string): Promise<Db> {
  const pgMod = await import("pg");
  const pool = new pgMod.default.Pool({ connectionString: url, max: 10 });
  const sobre = (c: { query: (s: string, p?: unknown[]) => Promise<{ rows: unknown[] }> }): Omit<Db, "transaccion" | "cerrar"> => ({
    async q(sql, params = []) {
      return (await c.query(sql, params)).rows as never[];
    },
    async uno(sql, params = []) {
      return (await c.query(sql, params)).rows[0] as never;
    },
    async ejecutar(sql) {
      await c.query(sql);
    },
  });
  return {
    ...sobre(pool),
    async transaccion(fn) {
      const cliente = await pool.connect();
      try {
        await cliente.query("BEGIN");
        const tx: Db = {
          ...sobre(cliente),
          transaccion: async () => {
            throw new Error("no anidar transacciones");
          },
          cerrar: async () => undefined,
        };
        const r = await fn(tx);
        await cliente.query("COMMIT");
        return r;
      } catch (e) {
        await cliente.query("ROLLBACK");
        throw e;
      } finally {
        cliente.release();
      }
    },
    async cerrar() {
      await pool.end();
    },
  };
}
