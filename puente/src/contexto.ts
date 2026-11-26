// Todo lo que comparten rutas y tareas, armado una vez al arrancar.
import type { Config } from "./config.js";
import type { Db } from "./db/conexion.js";
import type { Almacen } from "./evidencias/almacen.js";
import type { Mapa, ColoniaCatalogo } from "./geo/mapa.js";
import type { Clasificador } from "./ia/clasificador.js";
import type { ClienteSiac } from "./siac/cliente.js";
import type { AntiRepeticion } from "./seguridad/firma.js";
import type { Limitador } from "./seguridad/limites.js";

export interface Contexto {
  cfg: Config;
  db: Db;
  siac: ClienteSiac;
  ia: Clasificador;
  mapa: Mapa | null;
  almacen: Almacen;
  limitador: Limitador;
  antiRepeticion: AntiRepeticion;
  /** Catálogo de colonias en memoria (se recarga al sincronizar). */
  colonias: () => ColoniaCatalogo[];
  recargarColonias: () => Promise<void>;
  log: { info: (o: unknown, m?: string) => void; warn: (o: unknown, m?: string) => void; error: (o: unknown, m?: string) => void };
}
