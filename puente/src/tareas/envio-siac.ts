// Cola de envío al SIAC. Reglas:
//  - Solo se reintenta si el SIAC NUNCA recibió la petición (no se abrió la conexión).
//  - Si se mandó y se cayó la red, queda "incierto": no se reenvía a ciegas,
//    porque el SIAC no acepta llave de idempotencia y crearía un folio duplicado.
//  - El vecino ve "Recibido" SOLO cuando hay folio en la mano (regla de honestidad).
//  - En cuanto hay folio, el contacto cifrado se borra.
import type { Contexto } from "../contexto.js";
import { descifrar } from "../seguridad/cifrado.js";
import { ErrorRed, ErrorSiac } from "../siac/lector.js";
import { proximaConsulta } from "../siac/estatus.js";
import { telefono10 } from "../util/texto.js";

const ESPERAS_MIN = [1, 5, 15, 60, 180, 360];
const MAX_INTENTOS = 8;

export interface Contacto {
  nombre?: string;
  domicilio?: string;
  telefono?: string;
  correo?: string;
}

interface FilaEnvio {
  id: number;
  reporte_id: string;
  intentos: number;
  contacto_cifrado: string | null;
}

interface FilaRep {
  id: string;
  servicio_clave: number | null;
  colonia_clave: number | null;
  calle: string | null;
  numero: string | null;
  entre1: string | null;
  entre2: string | null;
  peticion_enviada: string;
  creado: Date | string;
  cluster_id: string | null;
}

export type ResultadoEnvio = "enviado" | "pendiente" | "incierto" | "fallido" | "sin_cambio";

async function evento(ctx: Contexto, reporteId: string, texto: string, estatus: number | null = null) {
  await ctx.db.q("INSERT INTO reporte_evento (reporte_id, origen, estatus, texto) VALUES ($1,'app',$2,$3)", [reporteId, estatus, texto]);
}

export async function enviarReporte(ctx: Contexto, reporteId: string): Promise<ResultadoEnvio> {
  // Tomarlo de forma atómica: si la tarea de fondo y la solicitud del vecino llegan
  // a la vez, solo una lo manda.
  const envio = await ctx.db.uno<FilaEnvio>(
    `UPDATE envio_siac SET estado = 'enviando', intentos = intentos + 1, actualizado = now()
     WHERE reporte_id = $1 AND estado = 'pendiente' AND siguiente_intento <= now()
     RETURNING id, reporte_id, intentos, contacto_cifrado`,
    [reporteId],
  );
  if (!envio) return "sin_cambio";
  const r = await ctx.db.uno<FilaRep>(
    "SELECT id, servicio_clave, colonia_clave, calle, numero, entre1, entre2, peticion_enviada, creado, cluster_id FROM reporte WHERE id = $1",
    [reporteId],
  );
  if (!r || r.servicio_clave === null || r.colonia_clave === null) {
    await ctx.db.q("UPDATE envio_siac SET estado = 'esperando_clave', actualizado = now() WHERE id = $1", [envio.id]);
    return "fallido";
  }

  let contacto: Contacto = {};
  if (envio.contacto_cifrado) {
    try {
      contacto = JSON.parse(descifrar(ctx.cfg.claveCifrado, envio.contacto_cifrado)) as Contacto;
    } catch {
      contacto = {};
    }
  }
  // SIAC real fuera de producción: SIEMPRE datos de prueba, nunca los del vecino.
  const datosContacto = ctx.cfg.modoPruebaSiac
    ? { nombreSolicitante: "USUARIO DE PRUEBA", domicilioSolicitante: "DOMICILIO FICTICIO", telefono: "0000000000", mail: "prueba@example.com" }
    : {
        nombreSolicitante: contacto.nombre?.trim() || "VECINO (APP CELAYA REPORTA)",
        domicilioSolicitante: contacto.domicilio?.trim() || "NO PROPORCIONADO",
        telefono: telefono10(contacto.telefono) || "0000000000",
        mail: contacto.correo?.trim() || "",
      };

  try {
    const folio = await ctx.siac.registrar({
      claveServicio: String(r.servicio_clave),
      claveColonia: String(r.colonia_clave),
      calle: r.calle ?? "SIN NOMBRE",
      numero: r.numero || "S/N",
      entrecalle1: r.entre1 ?? "",
      entrecalle2: r.entre2 ?? "",
      peticion: r.peticion_enviada,
      ...datosContacto,
    });
    const prox = proximaConsulta(1, new Date(r.creado));
    await ctx.db.transaccion(async (tx) => {
      await tx.q(
        `UPDATE reporte SET folio_siac = $2, estado_local = 'enviado', estatus_siac = 1, estatus_texto = 'Recibido',
           actualizado = now(), proxima_consulta = $3 WHERE id = $1`,
        [r.id, folio, prox],
      );
      await tx.q("UPDATE envio_siac SET estado = 'enviado', contacto_cifrado = NULL, ultimo_error = NULL, actualizado = now() WHERE id = $1", [envio.id]);
      await tx.q("INSERT INTO reporte_evento (reporte_id, origen, estatus, texto) VALUES ($1,'siac',1,$2)", [r.id, `Recibido por el municipio · folio ${folio}`]);
      if (r.cluster_id) await tx.q("UPDATE cluster SET folio_principal = COALESCE(folio_principal, $2) WHERE id = $1", [r.cluster_id, folio]);
    });
    ctx.log.info({ reporte: r.id, folio }, "reporte registrado en el SIAC");
    return "enviado";
  } catch (e) {
    const msg = (e as Error).message.slice(0, 300);
    if (e instanceof ErrorRed && e.seguroReintentar && envio.intentos < MAX_INTENTOS) {
      const espera = ESPERAS_MIN[Math.min(envio.intentos - 1, ESPERAS_MIN.length - 1)]!;
      await ctx.db.q(
        `UPDATE envio_siac SET estado = 'pendiente', ultimo_error = $2, siguiente_intento = now() + ($3 || ' minutes')::interval, actualizado = now() WHERE id = $1`,
        [envio.id, msg, String(espera)],
      );
      await ctx.db.q("UPDATE reporte SET estado_local = 'enviando', actualizado = now() WHERE id = $1", [r.id]);
      ctx.log.warn({ reporte: r.id, intento: envio.intentos, msg }, "SIAC no disponible; se reintenta");
      return "pendiente";
    }
    const incierto = (e instanceof ErrorRed && !e.seguroReintentar) || (e instanceof ErrorSiac && e.tipo !== "fault");
    const estado = incierto ? "incierto" : "fallido";
    await ctx.db.q("UPDATE envio_siac SET estado = $2, ultimo_error = $3, actualizado = now() WHERE id = $1", [envio.id, estado, msg]);
    await ctx.db.q("UPDATE reporte SET estado_local = $2, actualizado = now() WHERE id = $1", [r.id, incierto ? "verificando" : "fallido"]);
    await evento(
      ctx,
      r.id,
      incierto
        ? "Se perdió la conexión al enviar. Estamos verificando con el municipio si llegó; no lo reenviamos para no duplicarlo."
        : "El sistema del municipio rechazó el reporte. El equipo lo revisará.",
    );
    ctx.log.error({ reporte: r.id, estado, msg }, "envío al SIAC sin folio");
    return estado;
  }
}

/** Procesa todo lo pendiente cuya hora de reintento ya llegó. */
export async function procesarCola(ctx: Contexto, max = 20): Promise<number> {
  const filas = await ctx.db.q<{ reporte_id: string }>(
    "SELECT reporte_id FROM envio_siac WHERE estado = 'pendiente' AND siguiente_intento <= now() ORDER BY id LIMIT $1",
    [max],
  );
  let n = 0;
  for (const f of filas) if ((await enviarReporte(ctx, f.reporte_id)) === "enviado") n++;
  return n;
}

/** Un envío "enviando" de hace más de 5 min quedó a medias (el proceso se reinició). */
export async function rescatarAtorados(ctx: Contexto): Promise<void> {
  const atorados = await ctx.db.q<{ reporte_id: string }>(
    "UPDATE envio_siac SET estado = 'incierto', ultimo_error = 'proceso reiniciado durante el envío', actualizado = now() WHERE estado = 'enviando' AND actualizado < now() - interval '5 minutes' RETURNING reporte_id",
  );
  for (const a of atorados) {
    await ctx.db.q("UPDATE reporte SET estado_local = 'verificando', actualizado = now() WHERE id = $1", [a.reporte_id]);
  }
}
