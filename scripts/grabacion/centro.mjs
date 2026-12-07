// Graba el centro de mando (y la página de la cuadrilla) para el video demostrativo.
// Chrome sin ventana + DevTools Protocol: un cursor visible que recorre el panel mientras entra
// un reporte EN VIVO al puente LOCAL (SIAC simulado). Nunca contra el servidor oficial.
//   node scripts/grabacion/centro.mjs http://localhost:8080 <clave-local> <carpeta-salida>
import { spawn, spawnSync } from "node:child_process";
import { mkdirSync, writeFileSync, rmSync, existsSync } from "node:fs";
import { join, resolve } from "node:path";
import { tmpdir } from "node:os";

const BASE = process.argv[2] ?? "http://localhost:8080";
const CLAVE = process.argv[3] ?? "";
const OUT = resolve(process.argv[4] ?? "grabacion");
if (!/^http:\/\/(localhost|127\.0\.0\.1)/.test(BASE)) throw new Error("Solo contra un puente local.");
const CHROME = process.env.CHROME ?? "C:/Program Files/Google/Chrome/Application/chrome.exe";
const PUERTO = 9333;
const espera = (ms) => new Promise((r) => setTimeout(r, ms));
mkdirSync(OUT, { recursive: true });

// ───────── Chrome + CDP
const perfil = join(tmpdir(), "celaya-grabacion-" + Date.now());
const chrome = spawn(CHROME, [
  "--headless=new", `--remote-debugging-port=${PUERTO}`, `--user-data-dir=${perfil}`, "--no-first-run",
  "--hide-scrollbars", "--mute-audio", "--window-size=1920,1080", "--force-color-profile=srgb",
  "--disable-features=Translate", "--lang=es-MX", "about:blank",
], { stdio: "ignore" });
let pagina;
for (let i = 0; i < 50 && !pagina; i++) {
  await espera(200);
  try { pagina = (await (await fetch(`http://127.0.0.1:${PUERTO}/json/list`)).json()).find((t) => t.type === "page"); } catch {}
}
if (!pagina) throw new Error("Chrome no abrió");
const ws = new WebSocket(pagina.webSocketDebuggerUrl);
await new Promise((r, e) => { ws.onopen = r; ws.onerror = e; });
let sec = 0;
const pendientes = new Map();
const oyentes = new Map();
ws.onmessage = (m) => {
  const d = JSON.parse(m.data);
  if (d.id && pendientes.has(d.id)) { const { ok, mal } = pendientes.get(d.id); pendientes.delete(d.id); d.error ? mal(new Error(JSON.stringify(d.error))) : ok(d.result); }
  else if (d.method) (oyentes.get(d.method) ?? []).forEach((f) => f(d.params));
};
const cdp = (method, params = {}) => new Promise((ok, mal) => { const id = ++sec; pendientes.set(id, { ok, mal }); ws.send(JSON.stringify({ id, method, params })); });
const al = (ev, f) => oyentes.set(ev, [...(oyentes.get(ev) ?? []), f]);
const js = async (expr) => {
  const r = await cdp("Runtime.evaluate", { expression: expr, awaitPromise: true, returnByValue: true });
  if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description ?? r.exceptionDetails.text);
  return r.result.value;
};
await cdp("Page.enable");
await cdp("Runtime.enable");

async function pantalla(w, h, dsf, movil = false) {
  await cdp("Emulation.setDeviceMetricsOverride", { width: w, height: h, deviceScaleFactor: dsf, mobile: movil });
  if (movil) await cdp("Emulation.setTouchEmulationEnabled", { enabled: false });
}
async function ir(url) {
  const listo = new Promise((r) => al("Page.loadEventFired", r));
  await cdp("Page.navigate", { url });
  await Promise.race([listo, espera(8000)]);
}

// ───────── cursor visible (inyectado en cada página)
const CURSOR = `(() => {
  if (document.getElementById('__cursor')) return;
  const c = document.createElement('div');
  c.id = '__cursor';
  c.innerHTML = '<svg width="30" height="30" viewBox="0 0 24 24"><path d="M4 2l15 11.2-6.6.9 3.9 7.6-2.8 1.4-3.9-7.7L4 20z" fill="#fff" stroke="#111" stroke-width="1.4" stroke-linejoin="round"/></svg>';
  Object.assign(c.style, { position: 'fixed', left: '0', top: '0', zIndex: 2147483647, pointerEvents: 'none', transform: 'translate(-200px,-200px)', filter: 'drop-shadow(0 2px 3px rgba(0,0,0,.45))' });
  document.documentElement.appendChild(c);
  const st = document.createElement('style');
  st.textContent = '@keyframes __onda{from{transform:translate(-50%,-50%) scale(.2);opacity:.9}to{transform:translate(-50%,-50%) scale(1.6);opacity:0}} .__onda{position:fixed;width:46px;height:46px;border-radius:50%;border:3px solid rgba(255,255,255,.95);box-shadow:0 0 0 2px rgba(0,0,0,.25);pointer-events:none;z-index:2147483646;animation:__onda .55s ease-out forwards}';
  document.head.appendChild(st);
  window.__mover = (x, y) => { c.style.transform = 'translate(' + (x - 4) + 'px,' + (y - 2) + 'px)'; };
  window.__onda = (x, y) => { const o = document.createElement('div'); o.className = '__onda'; o.style.left = x + 'px'; o.style.top = y + 'px'; document.documentElement.appendChild(o); setTimeout(() => o.remove(), 700); };
})()`;
let px = 960, py = 1200;
const suave = (t) => t * t * (3 - 2 * t);
async function mover(x, y, ms = 700) {
  await js(CURSOR);
  const x0 = px, y0 = py, pasos = Math.max(8, Math.round(ms / 16));
  // pequeño arco, como una mano
  const cx = (x0 + x) / 2 + (y - y0) * 0.12, cy = (y0 + y) / 2 - (x - x0) * 0.12;
  for (let i = 1; i <= pasos; i++) {
    const t = suave(i / pasos), u = 1 - t;
    const nx = u * u * x0 + 2 * u * t * cx + t * t * x, ny = u * u * y0 + 2 * u * t * cy + t * t * y;
    await cdp("Input.dispatchMouseEvent", { type: "mouseMoved", x: nx, y: ny });
    await js(`window.__mover(${nx},${ny})`);
    await espera(ms / pasos);
  }
  px = x; py = y;
}
async function clic(x, y, ms = 700) {
  await mover(x, y, ms);
  await espera(120);
  await js(`window.__onda(${x},${y})`);
  await cdp("Input.dispatchMouseEvent", { type: "mousePressed", x, y, button: "left", clickCount: 1 });
  await espera(70);
  await cdp("Input.dispatchMouseEvent", { type: "mouseReleased", x, y, button: "left", clickCount: 1 });
}
async function caja(sel) {
  return js(`(() => { const e = document.querySelector(${JSON.stringify(sel)}); if (!e) return null; const r = e.getBoundingClientRect(); return { x: r.x + r.width / 2, y: r.y + r.height / 2, w: r.width, h: r.height, t: r.y, l: r.x }; })()`);
}
async function clicEn(sel, ms) { const b = await caja(sel); if (!b) throw new Error("no está " + sel); await clic(b.x, b.y, ms); return b; }
async function hasta(expr, ms = 30000) {
  const fin = Date.now() + ms;
  while (Date.now() < fin) { if (await js(expr)) return true; await espera(150); }
  return false;
}
async function desplaza(sel, dy, ms = 1600) {
  const b = await caja(sel);
  if (b) await mover(b.x, b.y, 500);
  await js(`document.querySelector(${JSON.stringify(sel)}).scrollBy({ top: ${dy}, behavior: 'smooth' })`);
  await espera(ms);
}
async function recentrar() {
  await js(`window.scrollTo(0, 0)`);
  await clicEn("#zCentro", 700);
  await espera(900);
}
async function rueda(x, y, dy, pasos = 12, ms = 1400) {
  await mover(x, y, 400);
  for (let i = 0; i < pasos; i++) { await cdp("Input.dispatchMouseEvent", { type: "mouseWheel", x, y, deltaX: 0, deltaY: dy / pasos }); await espera(ms / pasos); }
}

// ───────── grabación por screencast → MP4 a 30 cps constantes
async function grabar(nombre, w, h, fn) {
  const dir = join(OUT, "_cuadros_" + nombre);
  rmSync(dir, { recursive: true, force: true });
  mkdirSync(dir, { recursive: true });
  const cuadros = [];
  const marcas = [];
  let t0 = null;
  const marca = (m) => marcas.push({ m, t: t0 == null ? 0 : Date.now() / 1000 - t0 });
  al("Page.screencastFrame", async (p) => {
    const t = p.metadata.timestamp;
    if (t0 == null) t0 = t;
    const f = join(dir, String(cuadros.length).padStart(6, "0") + ".jpg");
    writeFileSync(f, Buffer.from(p.data, "base64"));
    cuadros.push({ f, t: t - t0 });
    cdp("Page.screencastFrameAck", { sessionId: p.sessionId }).catch(() => {});
  });
  await cdp("Page.startScreencast", { format: "jpeg", quality: 92, maxWidth: w, maxHeight: h, everyNthFrame: 1 });
  await fn(marca);
  await espera(400);
  await cdp("Page.stopScreencast");
  oyentes.delete("Page.screencastFrame");
  // lista para el concat de ffmpeg con la duración real de cada cuadro
  let lista = "";
  for (let i = 0; i < cuadros.length; i++) {
    const d = i + 1 < cuadros.length ? cuadros[i + 1].t - cuadros[i].t : 1 / 30;
    lista += `file '${cuadros[i].f.replace(/\\/g, "/")}'\nduration ${Math.max(0.001, d).toFixed(4)}\n`;
  }
  lista += `file '${cuadros.at(-1).f.replace(/\\/g, "/")}'\n`;
  writeFileSync(join(dir, "lista.txt"), lista);
  const mp4 = join(OUT, nombre + ".mp4");
  const r = spawnSync("ffmpeg", ["-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", join(dir, "lista.txt"),
    "-vf", `fps=30,scale=${w}:${h}:flags=lanczos,format=yuv420p`, "-c:v", "libx264", "-crf", "14", "-preset", "slow", mp4], { stdio: "inherit" });
  if (r.status !== 0) throw new Error("ffmpeg falló en " + nombre);
  writeFileSync(join(OUT, nombre + ".marcas.json"), JSON.stringify(marcas, null, 1));
  rmSync(dir, { recursive: true, force: true });
  console.log("✓", nombre, cuadros.length, "cuadros", cuadros.at(-1).t.toFixed(1), "s");
}

// ───────── recorrido
await pantalla(1920, 1080, 1);
await ir(BASE + "/centro/entrar");
const ok = await js(`fetch('/api/centro/entrar',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({clave:${JSON.stringify(CLAVE)}})}).then(r=>r.ok)`);
if (!ok) throw new Error("La clave local no entró");
await ir(BASE + "/centro");
await hasta(`document.querySelectorAll('#fila .item').length > 3`, 20000);
await espera(2500);

let idVivo = null;
await grabar("centro", 1920, 1080, async (marca) => {
  await js(CURSOR);
  await espera(1500);
  marca("mapa");
  // recorre el mapa despacio
  const m = await caja("#mapa");
  await mover(m.l + m.w * 0.42, m.t + m.h * 0.55, 1600);
  await mover(m.l + m.w * 0.58, m.t + m.h * 0.42, 1800);
  await espera(800);

  // reporte en vivo
  marca("vivo_envio");
  const hijo = spawn(process.execPath, ["--import", "tsx", "eval/reporte-vivo.ts", BASE, "../scripts/grabacion/farola.jpg"], { cwd: resolve("puente"), stdio: ["ignore", "pipe", "inherit"], shell: false });
  let salida = "";
  hijo.stdout.on("data", (d) => (salida += d));
  const terminoHijo = new Promise((r) => hijo.on("exit", r)); // se escucha YA: puede terminar antes de que lo esperemos
  await mover(m.l + m.w * 0.5, m.t + m.h * 0.5, 1200);
  if (!(await hasta(`!!document.querySelector('#avisos .aviso')`, 45000))) throw new Error("No llegó el aviso del reporte en vivo");
  marca("vivo_aviso");
  await espera(1600);
  await clicEn("#avisos .aviso", 900);
  marca("cajon_vivo");
  await hasta(`!!document.querySelector('#cajonCuerpo .bloque')`, 15000);
  await espera(2600);
  await desplaza("#cajonCuerpo", 520, 3000);
  await espera(1200);
  await desplaza("#cajonCuerpo", 700, 3200);
  await espera(1400);
  await desplaza("#cajonCuerpo", 2000, 3400);
  await espera(2200);
  await Promise.race([terminoHijo, espera(20000)]);
  try { idVivo = JSON.parse(salida.trim().split("\n").at(-1)).id; } catch {}
  await clicEn("#cerrarCajon", 800);
  await espera(800);
  await recentrar();

  // fila de atención
  marca("fila");
  const items = await js(`[...document.querySelectorAll('#fila .item')].slice(0,4).map(e=>{const r=e.getBoundingClientRect();return {x:r.x+r.width/2,y:r.y+r.height/2}})`);
  for (const it of items.slice(0, 3)) { await mover(it.x, it.y, 700); await espera(500); }
  await clic(items[0].x, items[0].y, 500);
  marca("cajon_fila");
  await hasta(`!!document.querySelector('#cajonCuerpo .bloque')`, 15000);
  await espera(2500);
  await desplaza("#cajonCuerpo", 480, 2600);
  await espera(1800);
  await clicEn("#cerrarCajon", 800);
  await espera(700);
  await recentrar();

  // dependencias
  marca("dependencias");
  const dep = await caja("#dependencias");
  if (dep) { await mover(dep.x, dep.t + 40, 900); await espera(1800); }

  // medición
  marca("medicion");
  await clicEn("#verMedicion", 900);
  await espera(3000);
  await desplaza("#ventanaMedicion", 520, 2600);
  await espera(1600);
  await js(`document.getElementById('ventanaMedicion').close()`);
  await espera(900);

  // sala de control
  marca("sala");
  await clicEn("#sala", 900);
  await mover(1900, 1060, 900);
  await espera(6500);
  marca("fin");
});

// página de la cuadrilla, en tamaño teléfono
if (idVivo) {
  const p = await js(`fetch('/api/centro/reporte/${idVivo}').then(r=>r.json())`);
  writeFileSync(join(OUT, "reporte_vivo.json"), JSON.stringify(p, null, 1));
  await pantalla(390, 844, 3, true);
  await ir(BASE + p.paginaCuadrilla);
  await espera(1500);
  await grabar("cuadrilla", 1170, 2532, async (marca) => {
    marca("inicio");
    await espera(2500);
    await js(`window.scrollBy({ top: 330, behavior: 'smooth' })`);
    await espera(2600);
    await js(`window.scrollBy({ top: 420, behavior: 'smooth' })`);
    await espera(3000);
  });
}

ws.close();
chrome.kill();
await espera(500);
try { rmSync(perfil, { recursive: true, force: true }); } catch {}
console.log("listo", OUT);
