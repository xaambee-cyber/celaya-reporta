// Captura una página completa en tamaño de teléfono (390 px a 3x) con Chrome sin ventana + CDP.
//   node scripts/grabacion/pagina-movil.mjs <url-local> <salida.png>
import { spawn } from "node:child_process";
import { writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
const [url, salida] = process.argv.slice(2);
if (!/^http:\/\/(localhost|127\.0\.0\.1)/.test(url)) throw new Error("Solo páginas locales.");
const chrome = spawn(process.env.CHROME ?? "C:/Program Files/Google/Chrome/Application/chrome.exe",
  ["--headless=new", "--remote-debugging-port=9334", `--user-data-dir=${join(tmpdir(), "celaya-movil-" + Date.now())}`, "--hide-scrollbars", "about:blank"], { stdio: "ignore" });
const espera = (ms) => new Promise((r) => setTimeout(r, ms));
let p;
for (let i = 0; i < 50 && !p; i++) { await espera(200); try { p = (await (await fetch("http://127.0.0.1:9334/json/list")).json()).find((t) => t.type === "page"); } catch {} }
const ws = new WebSocket(p.webSocketDebuggerUrl);
await new Promise((r) => (ws.onopen = r));
let id = 0; const pend = new Map();
ws.onmessage = (m) => { const d = JSON.parse(m.data); if (d.id && pend.has(d.id)) { pend.get(d.id)(d.result); pend.delete(d.id); } };
const cdp = (method, params = {}) => new Promise((r) => { pend.set(++id, r); ws.send(JSON.stringify({ id, method, params })); });
await cdp("Emulation.setDeviceMetricsOverride", { width: 390, height: 844, deviceScaleFactor: 3, mobile: true });
await cdp("Page.enable");
await cdp("Page.navigate", { url });
await espera(2500);
const { result } = await cdp("Runtime.evaluate", { expression: "document.documentElement.scrollHeight", returnByValue: true });
const alto = Math.max(844, result.value);
const shot = await cdp("Page.captureScreenshot", { format: "png", captureBeyondViewport: true, clip: { x: 0, y: 0, width: 390, height: alto, scale: 1 } });
writeFileSync(salida, Buffer.from(shot.data, "base64"));
console.log("ok", alto);
ws.close(); chrome.kill();
