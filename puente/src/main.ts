// Arranque del puente:  npm run dev  (desarrollo)  ·  node dist/main.js (producción)
import { cargarConfig } from "./config.js";
import { crearContexto, crearServidor } from "./app.js";
import { arrancarTareas } from "./tareas/programador.js";

const cfg = cargarConfig();
const ctx = await crearContexto(cfg);
const app = crearServidor(ctx);
const tareas = cfg.SIN_TAREAS ? [] : arrancarTareas(ctx);

await app.listen({ port: cfg.PUERTO, host: cfg.HOST });
console.log(
  [
    `Puente Celaya Reporta escuchando en ${cfg.HOST}:${cfg.PUERTO}`,
    `  SIAC: ${cfg.SIAC_MODO}${cfg.modoPruebaSiac ? " (datos de prueba, nunca los del vecino)" : ""}`,
    `  IA: ${cfg.IA_MODO}${cfg.IA_MODO === "gemini" ? ` (${cfg.GEMINI_MODELO})` : " (palabras clave, sin llave)"}`,
    `  Base: ${cfg.DB_MODO}`,
    `  Calles: ${ctx.mapa?.totalTramos ?? 0} tramos de OpenStreetMap`,
  ].join("\n"),
);

const apagar = async () => {
  tareas.forEach(clearInterval);
  await app.close();
  await ctx.db.cerrar();
  process.exit(0);
};
process.on("SIGINT", apagar);
process.on("SIGTERM", apagar);
