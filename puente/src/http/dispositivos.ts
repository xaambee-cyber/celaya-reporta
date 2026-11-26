// Alta del teléfono: sin cuentas ni contraseñas. El teléfono manda su llave
// pública y firma la solicitud con la privada (prueba que la tiene). Se devuelve
// un token de 15 minutos; al vencer, la app repite este mismo paso.
import type { FastifyInstance } from "fastify";
import { z } from "zod";
import type { Contexto } from "../contexto.js";
import { fechaValida, llaveDesdeBase64, textoCanonico, verificarFirma } from "../seguridad/firma.js";
import { LIMITES } from "../seguridad/limites.js";
import { emitirToken } from "../seguridad/tokens.js";
import { sha256 } from "../util/ids.js";
import { autenticar, ErrorHttp, limitar, olvidarLlave, validar } from "./comun.js";

const alta = z.object({
  llavePublica: z.string().min(80).max(400),
  plataforma: z.enum(["android", "ios"]),
  modelo: z.string().max(80).optional(),
  versionApp: z.string().max(20).optional(),
});

export function rutasDispositivos(app: FastifyInstance, ctx: Contexto): void {
  app.post("/v1/dispositivos", async (req) => {
    limitar(ctx, `ip:${req.ip}:registro`, LIMITES.registro);
    const b = validar(alta, req.body);
    const fecha = String(req.headers["x-fecha"] ?? "");
    const firma = String(req.headers["x-firma"] ?? "");
    if (!fechaValida(fecha)) throw new ErrorHttp(401, "hora_invalida", "La hora del teléfono no coincide. Revisa la fecha y hora automáticas.");
    let llave;
    try {
      llave = llaveDesdeBase64(b.llavePublica);
    } catch (e) {
      throw new ErrorHttp(400, "llave_invalida", (e as Error).message);
    }
    if (!verificarFirma(llave, textoCanonico("POST", req.url, fecha, req.rawBody ?? ""), firma)) {
      throw new ErrorHttp(401, "firma_invalida", "La firma no coincide con la llave.");
    }
    if (!ctx.antiRepeticion.usar(firma)) throw new ErrorHttp(409, "repetida", "Solicitud repetida.");

    const id = `d_${sha256(b.llavePublica).slice(0, 24)}`;
    await ctx.db.q(
      `INSERT INTO dispositivo (id, llave_publica, plataforma, modelo) VALUES ($1,$2,$3,$4)
       ON CONFLICT (id) DO UPDATE SET ultimo_uso = now(), modelo = COALESCE($4, dispositivo.modelo)`,
      [id, b.llavePublica, b.plataforma, b.modelo ?? null],
    );
    return { dispositivoId: id, ...emitirToken(ctx.cfg.secretoTokens, id) };
  });

  // Derecho a borrar mis datos: se rompe el vínculo teléfono ↔ reportes y se borran fotos.
  // Los reportes que ya están en el SIAC siguen allá (son del municipio).
  app.delete("/v1/dispositivos/yo", async (req) => {
    const yo = await autenticar(ctx, req);
    const fotos = await ctx.db.q<{ ruta: string }>(
      "DELETE FROM evidencia WHERE reporte_id IN (SELECT id FROM reporte WHERE dispositivo_id = $1) OR borrador_id IN (SELECT id FROM borrador WHERE dispositivo_id = $1) RETURNING ruta",
      [yo],
    );
    for (const f of fotos) ctx.almacen.borrar(f.ruta);
    await ctx.db.q("UPDATE envio_siac SET contacto_cifrado = NULL WHERE reporte_id IN (SELECT id FROM reporte WHERE dispositivo_id = $1)", [yo]);
    await ctx.db.q("UPDATE reporte SET dispositivo_id = NULL, descripcion = NULL WHERE dispositivo_id = $1", [yo]);
    await ctx.db.q("DELETE FROM dispositivo WHERE id = $1", [yo]);
    olvidarLlave(yo);
    return { borrado: true };
  });
}
