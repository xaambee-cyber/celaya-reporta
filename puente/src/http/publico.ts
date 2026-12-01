// Páginas públicas: la que abre la cuadrilla desde la liga del SIAC (foto + mapa),
// el aviso de privacidad y la salud del servicio. Sin datos personales.
import type { FastifyInstance } from "fastify";
import type { Contexto } from "../contexto.js";
import { resumenCatalogo } from "../siac/catalogos.js";
import { escaparHtml } from "../util/texto.js";
import { describirIncidencia, textoEstado } from "./presentar.js";

const CSP = "default-src 'none'; img-src 'self'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

function pagina(titulo: string, cuerpo: string): string {
  return `<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex,nofollow"><title>${escaparHtml(titulo)}</title>
<style>
body{margin:0;font:17px/1.55 system-ui,Segoe UI,Roboto,sans-serif;background:#FBF7F1;color:#1E1A1B}
header{background:#6E1A37;color:#fff;padding:18px 20px}header b{font-size:20px}header span{display:block;color:#E9D3A3;font-size:14px}
main{max-width:720px;margin:0 auto;padding:20px}
.c{background:#fff;border:1px solid #E8DFD2;border-radius:16px;padding:16px 18px;margin:14px 0}
.k{color:#6F6A6C;font-size:13px;letter-spacing:.06em;text-transform:uppercase}
img{width:100%;border-radius:12px;display:block}
a.b{display:block;text-align:center;background:#6E1A37;color:#fff;text-decoration:none;font-weight:700;padding:14px;border-radius:12px;margin-top:10px}
.e{display:inline-block;padding:3px 10px;border-radius:99px;background:#F1E6CF;color:#6B5216;font-weight:700;font-size:14px}
footer{color:#6F6A6C;font-size:13px;text-align:center;padding:20px}
</style></head><body>${cuerpo}<footer>Celaya Reporta · Hackathon Celaya Innova 2026</footer></body></html>`;
}

export function rutasPublicas(app: FastifyInstance, ctx: Contexto): void {
  app.addHook("onSend", async (_req, res, carga) => {
    res.header("X-Content-Type-Options", "nosniff");
    res.header("Referrer-Policy", "no-referrer");
    res.header("Cache-Control", res.getHeader("Cache-Control") ?? "no-store");
    return carga;
  });

  app.get<{ Params: { token: string } }>("/e/:token", async (req, res) => {
    const t = req.params.token;
    if (!/^[A-Z2-9]{10}$/.test(t)) return res.status(404).type("text/plain").send("No encontrado");
    const r = await ctx.db.uno<{ id: string; taxonomia_id: string; estado_local: string; estatus_texto: string | null; folio_siac: string | null; calle: string | null; entre1: string | null; entre2: string | null; colonia_nombre: string | null; maps_url: string; prioridad: string; creado: Date }>(
      "SELECT id, taxonomia_id, estado_local, estatus_texto, folio_siac, calle, entre1, entre2, colonia_nombre, maps_url, prioridad, creado FROM reporte WHERE token_publico = $1",
      [t],
    );
    if (!r) return res.status(404).type("text/plain").send("No encontrado");
    const foto = await ctx.db.uno("SELECT 1 AS si FROM evidencia WHERE reporte_id = $1", [r.id]);
    const inc = await describirIncidencia(ctx, r.taxonomia_id);
    const lugar = [r.calle, r.entre1 && r.entre2 ? `entre ${r.entre1} y ${r.entre2}` : r.entre1 ? `esq. ${r.entre1}` : null, r.colonia_nombre].filter(Boolean).join(", ");
    const cuerpo = `<header><b>${escaparHtml(inc?.nombre ?? "Reporte ciudadano")}</b><span>${escaparHtml(inc?.area ?? "")}${r.folio_siac ? ` · Folio ${escaparHtml(r.folio_siac)}` : ""}</span></header>
<main>
<div class="c"><div class="k">Estado</div><span class="e">${escaparHtml(r.estatus_texto ?? textoEstado(r.estado_local))}</span> · Prioridad ${escaparHtml(r.prioridad)}</div>
${foto ? `<div class="c"><div class="k">Foto del vecino (rostros y placas difuminados)</div><img src="/e/${t}/foto.jpg" alt="Foto del problema reportado"></div>` : ""}
<div class="c"><div class="k">Dónde</div>${escaparHtml(lugar || "Ver en el mapa")}<a class="b" href="${escaparHtml(r.maps_url)}" rel="noopener">Abrir en Google Maps</a></div>
<div class="c"><div class="k">Reportado</div>${escaparHtml(new Date(r.creado).toLocaleString("es-MX", { timeZone: "America/Mexico_City" }))}</div>
</main>`;
    return res.type("text/html; charset=utf-8").header("Content-Security-Policy", CSP).send(pagina(inc?.nombre ?? "Reporte", cuerpo));
  });

  app.get<{ Params: { token: string } }>("/e/:token/foto.jpg", async (req, res) => {
    const t = req.params.token;
    if (!/^[A-Z2-9]{10}$/.test(t)) return res.status(404).send();
    const e = await ctx.db.uno<{ ruta: string }>(
      "SELECT e.ruta FROM evidencia e JOIN reporte r ON r.id = e.reporte_id WHERE r.token_publico = $1 AND e.expira > now()",
      [t],
    );
    const datos = e ? ctx.almacen.leer(e.ruta) : null;
    if (!datos) return res.status(404).send();
    return res.type("image/jpeg").header("Cache-Control", "private, max-age=3600").send(datos);
  });

  app.get("/privacidad", async (_req, res) => {
    // Mismo texto que la pantalla de privacidad de las apps (PrivacidadScreen.kt / PrivacidadView.swift).
    const secciones: [string, string[]][] = [
      ["Quién es el responsable", ["El Municipio de Celaya, Guanajuato, a través de la dependencia que opere el Sistema de Atención Ciudadana (SIAC), es responsable del tratamiento de los datos que se registran con esta app."]],
      ["Qué datos usamos", ["La foto del problema. Antes de salir del teléfono se difuminan los rostros y las placas.", "La ubicación del problema y la descripción que escribes o dictas.", "Solo si tú lo decides: nombre, domicilio, teléfono y correo.", "Un identificador técnico del teléfono para que solo tú veas tus reportes. No pedimos CURP, INE ni ningún documento."]],
      ["Para qué", ["Registrar tu reporte en el SIAC y enviarlo a la dependencia que corresponde.", "Que la cuadrilla llegue al punto exacto y vea la foto.", "Avisarte cómo va tu reporte y preguntarte, al final, cómo te atendieron.", "Con datos sin nombre, sacar estadísticas para mejorar los servicios."]],
      ["Inteligencia artificial", ["La foto y la descripción se envían a un servicio de inteligencia artificial (Google Gemini) solo para saber qué problema es y a quién le toca. Nunca recibe tus datos de contacto.", "La IA propone y tú decides: puedes cambiar cualquier dato antes de enviar."]],
      ["Con quién se comparte", ["Solo con el SIAC del Municipio de Celaya. No se venden ni se ceden a nadie más. La página que abre la cuadrilla muestra la foto y el lugar, sin tus datos."]],
      ["Cuánto tiempo", ["Tus datos de contacto se borran del servidor en cuanto el SIAC da el folio.", `Las fotos se borran a los ${ctx.cfg.EVIDENCIAS_DIAS} días.`, "El reporte registrado en el SIAC se conserva según las reglas del municipio."]],
      ["Tus derechos", ["Puedes pedir acceso, corrección, cancelación u oposición (derechos ARCO) ante la Unidad de Transparencia del Municipio de Celaya.", "Desde Ajustes → Borrar mis datos desvinculas este teléfono de tus reportes y se borran tus fotos."]],
      ["Fundamento", ["Ley General de Protección de Datos Personales en Posesión de Sujetos Obligados (DOF 20-mar-2025) y Ley de Protección de Datos Personales en Posesión de Sujetos Obligados para el Estado de Guanajuato.", "Si este aviso cambia, te lo diremos en la app."]],
    ];
    const cuerpo = `<header><b>Aviso de privacidad</b><span>Celaya Reporta · versión 1.0, diciembre de 2026</span></header><main>
<div class="c"><b>En corto.</b> Usamos lo mínimo para que tu reporte llegue a quien lo arregla. Tus datos de contacto son opcionales, viajan cifrados y se borran en cuanto hay folio.</div>
${secciones.map(([t, ps]) => `<div class="c"><div class="k">${escaparHtml(t)}</div>${ps.map((x) => `<p>${escaparHtml(x)}</p>`).join("")}</div>`).join("")}
<div class="c" style="color:#6F6A6C;font-size:14px">Texto propuesto por el equipo de Celaya Reporta para que el municipio lo revise y lo adopte.</div>
</main>`;
    return res.type("text/html; charset=utf-8").header("Content-Security-Policy", CSP).send(pagina("Aviso de privacidad", cuerpo));
  });

  app.get("/", async () => ({ servicio: "Celaya Reporta · puente", salud: "/salud", privacidad: "/privacidad", contrato: "contrato/openapi.yaml" }));

  app.get("/salud", async () => {
    const cat = await resumenCatalogo(ctx.db);
    const cola = await ctx.db.q<{ estado: string; n: number }>("SELECT estado, count(*)::int AS n FROM envio_siac GROUP BY estado");
    return {
      ok: true,
      siac: ctx.cfg.SIAC_MODO,
      modoPruebaSiac: ctx.cfg.modoPruebaSiac,
      ia: ctx.ia.nombreProveedor,
      calles: ctx.mapa?.totalTramos ?? 0,
      catalogo: cat,
      cola: Object.fromEntries(cola.map((c) => [c.estado, c.n])),
    };
  });
}
