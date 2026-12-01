// Arma el contexto (base, SIAC, IA, mapa) y el servidor HTTP. Lo usan main.ts y las pruebas.
import Fastify, { type FastifyInstance } from "fastify";
import type { Config } from "./config.js";
import type { Contexto } from "./contexto.js";
import { conectar, type Db } from "./db/conexion.js";
import { migrar } from "./db/migrar.js";
import { Almacen } from "./evidencias/almacen.js";
import { Mapa, type ColoniaCatalogo } from "./geo/mapa.js";
import { Clasificador } from "./ia/clasificador.js";
import { ProveedorGemini } from "./ia/gemini.js";
import type { ProveedorIa } from "./ia/proveedor.js";
import { ProveedorSimulado } from "./ia/simulado.js";
import { TAXONOMIA } from "./ia/taxonomia.js";
import { ClienteSiac, type Transporte } from "./siac/cliente.js";
import { AntiRepeticion } from "./seguridad/firma.js";
import { Limitador } from "./seguridad/limites.js";
import { sincronizarCatalogos } from "./tareas/programador.js";
import { manejarError } from "./http/comun.js";
import { rutasDispositivos } from "./http/dispositivos.js";
import { rutasClasificar } from "./http/clasificar.js";
import { rutasReportes } from "./http/reportes.js";
import { rutasCatalogos } from "./http/catalogos.js";
import { rutasPublicas } from "./http/publico.js";
import { rutasCentro } from "./http/centro.js";

export interface Opciones {
  memoria?: boolean;
  proveedorIa?: ProveedorIa;
  transporteSiac?: Transporte;
  log?: Contexto["log"];
}

export async function crearContexto(cfg: Config, op: Opciones = {}): Promise<Contexto> {
  const log = op.log ?? {
    info: (o: unknown, m?: string) => console.log(m ?? "", o),
    warn: (o: unknown, m?: string) => console.warn(m ?? "", o),
    error: (o: unknown, m?: string) => console.error(m ?? "", o),
  };
  const db: Db = await conectar(cfg, op.memoria);
  await migrar(db, (m) => log.info({}, m));

  const proveedor =
    op.proveedorIa ??
    (cfg.IA_MODO === "gemini"
      ? new ProveedorGemini(cfg.GEMINI_API_KEY!, cfg.GEMINI_MODELO, cfg.GEMINI_MODELO_ESCALA || null, cfg.IA_TIMEOUT_MS)
      : new ProveedorSimulado());
  const ia = new Clasificador(proveedor, (e) => log.error({ causa: e.causa, msg: e.message }, "LA IA ESTÁ FALLANDO: revisar cuota o llave de Gemini"));

  let colonias: ColoniaCatalogo[] = [];
  const recargarColonias = async () => {
    colonias = await db.q<ColoniaCatalogo>("SELECT clave, nombre, lat, lng FROM catalogo_colonia WHERE activo");
  };

  const ctx: Contexto = {
    cfg,
    db,
    siac: new ClienteSiac(cfg, op.transporteSiac),
    ia,
    mapa: Mapa.cargar(cfg.OSM_ARCHIVO),
    almacen: new Almacen(cfg.EVIDENCIAS_DIR),
    limitador: new Limitador(),
    antiRepeticion: new AntiRepeticion(),
    colonias: () => colonias,
    recargarColonias,
    log,
  };

  for (const t of TAXONOMIA) {
    await db.q(
      `INSERT INTO taxonomia (id, nombre, canal, area_clave, servicio_clave, urgencia_base, plazo_dias) VALUES ($1,$2,$3,$4,$5,$6,$7)
       ON CONFLICT (id) DO UPDATE SET nombre=$2, canal=$3, area_clave=$4, servicio_clave=$5, urgencia_base=$6, plazo_dias=$7`,
      [t.id, t.nombre, t.canal, t.areaClave, t.servicioClave, t.urgenciaBase, t.plazoDias],
    );
  }

  const hay = await db.uno<{ n: number }>("SELECT count(*)::int AS n FROM catalogo_servicio");
  try {
    await sincronizarCatalogos(ctx);
  } catch (e) {
    if (!hay?.n) throw new Error(`No hay catálogos y el SIAC no respondió: ${(e as Error).message}`);
    log.warn({ err: (e as Error).message }, "no se pudo sincronizar con el SIAC; se usa la copia guardada");
  }
  await recargarColonias();
  if (!ctx.mapa) log.warn({}, "sin datos de calles (npm run importar-osm): la app pedirá la calle a mano");
  return ctx;
}

export function crearServidor(ctx: Contexto): FastifyInstance {
  const app = Fastify({
    logger: false,
    bodyLimit: 256 * 1024,
    trustProxy: true, // detrás de Traefik/Dokploy
  });
  // Guarda el cuerpo crudo: la firma del teléfono se verifica sobre esos bytes exactos.
  app.addContentTypeParser("application/json", { parseAs: "string" }, (req, cuerpo, listo) => {
    req.rawBody = cuerpo as string;
    try {
      listo(null, cuerpo ? JSON.parse(cuerpo as string) : {});
    } catch {
      const e = new Error("JSON inválido") as Error & { statusCode: number };
      e.statusCode = 400;
      listo(e, undefined);
    }
  });
  app.setErrorHandler((err, req, res) => manejarError(err, req, res, ctx));
  rutasPublicas(app, ctx);
  rutasCentro(app, ctx, ctx.cfg.CENTRO_DIR);
  rutasDispositivos(app, ctx);
  rutasClasificar(app, ctx);
  rutasReportes(app, ctx);
  rutasCatalogos(app, ctx);
  return app;
}
