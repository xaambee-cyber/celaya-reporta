// Acceso al centro de mando + fondo con las calles reales de Celaya que se van dibujando.
"use strict";
const forma = document.getElementById("forma");
const error = document.getElementById("error");
const boton = document.getElementById("entrar");

forma.addEventListener("submit", async (e) => {
  e.preventDefault();
  error.hidden = true;
  boton.disabled = true;
  boton.textContent = "Entrando…";
  try {
    const r = await fetch("/api/centro/entrar", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ clave: document.getElementById("clave").value }),
    });
    if (r.ok) { location.href = "/centro"; return; }
    const j = await r.json().catch(() => ({}));
    error.textContent = j.mensaje ?? "No se pudo entrar.";
    error.hidden = false;
    forma.classList.remove("sacude");
    void forma.offsetWidth;
    forma.classList.add("sacude");
  } catch {
    error.textContent = "Sin conexión con el servidor.";
    error.hidden = false;
  } finally {
    boton.disabled = false;
    boton.textContent = "Entrar";
  }
});

(async () => {
  const c = document.getElementById("calles");
  const g = c.getContext("2d");
  const dpr = Math.min(2, devicePixelRatio || 1);
  const ajustar = () => { c.width = innerWidth * dpr; c.height = innerHeight * dpr; };
  ajustar();
  addEventListener("resize", ajustar);
  let calles = [];
  try {
    const j = await (await fetch("/centro/calles.json")).json();
    calles = j.calles.map(([, p]) => p).sort(() => Math.random() - 0.5);
    var k = j.escala;
  } catch { return; }
  const centro = { lat: 20.5235, lng: -100.8155 };
  const t0 = performance.now();
  const reducir = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const cuadro = (t) => {
    const w = innerWidth, h = innerHeight;
    const s = Math.max(w, h) / 0.075;
    const kx = Math.cos((centro.lat * Math.PI) / 180);
    const deriva = reducir ? 0 : (t - t0) / 1000;
    const cx = w / 2 - (centro.lng + Math.sin(deriva / 40) * 0.004) * s * kx;
    const cy = h / 2 + (centro.lat + Math.cos(deriva / 50) * 0.003) * s;
    g.setTransform(dpr, 0, 0, dpr, 0, 0);
    g.clearRect(0, 0, w, h);
    const n = reducir ? calles.length : Math.min(calles.length, Math.floor(((t - t0) / 2600) * calles.length));
    g.beginPath();
    for (let i = 0; i < n; i++) {
      const p = calles[i];
      for (let j = 0; j < p.length; j += 2) {
        const x = cx + (p[j + 1] / k) * s * kx;
        const y = cy - (p[j] / k) * s;
        if (j === 0) g.moveTo(x, y); else g.lineTo(x, y);
      }
    }
    g.strokeStyle = "rgba(233, 211, 163, 0.10)";
    g.lineWidth = 0.8;
    g.stroke();
    requestAnimationFrame(cuadro);
  };
  requestAnimationFrame(cuadro);
})();
