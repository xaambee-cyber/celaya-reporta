// Centro de mando · Celaya Reporta
// Sin librerías: el mapa se dibuja con las calles reales de Celaya (OpenStreetMap) en un
// <canvas>, igual que el fondo de la app. Todo el texto que viene del servidor pasa por esc().
"use strict";

// ───────── utilidades
const $ = (s, r = document) => r.querySelector(s);
const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
const fmt = (n, d = 0) => (n == null || Number.isNaN(n) ? "—" : Number(n).toLocaleString("es-MX", { maximumFractionDigits: d, minimumFractionDigits: d }));
const reducir = matchMedia("(prefers-reduced-motion: reduce)").matches;

function hace(iso) {
  const s = Math.max(0, (Date.now() - Date.parse(iso)) / 1000);
  if (s < 45) return "hace un momento";
  if (s < 3600) return `hace ${Math.round(s / 60)} min`;
  if (s < 86400) return `hace ${Math.round(s / 3600)} h`;
  const d = Math.round(s / 86400);
  return d === 1 ? "ayer" : `hace ${d} días`;
}
function fechaCorta(iso) {
  return new Date(iso).toLocaleString("es-MX", { timeZone: "America/Mexico_City", day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" });
}

const GRUPOS = {
  Alumbrado: { color: "#f2c86b", icono: '<path d="M9 18h6M10 21h4M12 3a6 6 0 00-4 10.5c.8.8 1 1.6 1 2.5h6c0-.9.3-1.7 1-2.5A6 6 0 0012 3z"/>' },
  Calles: { color: "#f08a4b", icono: '<path d="M4 20L8 4M20 20L16 4M12 6v2M12 11v2M12 16v2"/>' },
  "Árboles y áreas verdes": { color: "#6fd39a", icono: '<path d="M12 22v-6M12 16l-4-1a5 5 0 01-1-9.5A5 5 0 0117 5.5 5 5 0 0116 15z"/>' },
  "Basura y limpieza": { color: "#8fb8ea", icono: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>' },
  "Camión urbano": { color: "#f0a9bd", icono: '<rect x="4" y="3" width="16" height="15" rx="2"/><path d="M4 11h16M8 21v-3M16 21v-3"/>' },
  Otros: { color: "#c9b9bc", icono: '<circle cx="12" cy="12" r="8"/>' },
};
const grupo = (g) => GRUPOS[g] ?? GRUPOS.Otros;
const svg = (cuerpo, extra = "") => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" ${extra}>${cuerpo}</svg>`;
const claseEstatus = (p) => (p.estatus ? `e${p.estatus}` : "e0");

// ───────── estado
const estado = {
  periodo: "7d",
  area: "",
  datos: null,
  vistos: null, // ids de puntos ya conocidos (para avisar de los nuevos)
  actividadVista: new Set(),
  ocultos: new Set(),
  seleccion: null,
  ultimoOk: 0,
  sonido: localStorage.getItem("centro.sonido") === "1",
  medicion: null,
};

// ───────── mapa
class Mapa {
  constructor(canvas, caja) {
    this.c = canvas;
    this.caja = caja;
    this.ctx = canvas.getContext("2d");
    this.calles = null;
    this.puntos = [];
    this.animaciones = new Map(); // id → inicio (caída de un punto nuevo)
    this.calor = false;
    this.hover = null;
    this.centro = { lat: 20.5235, lng: -100.8155 };
    this.escala = 9000; // píxeles por grado de latitud
    this.cacheCalles = document.createElement("canvas");
    this.cacheVista = "";
    this.redimensionar();
    new ResizeObserver(() => this.redimensionar()).observe(caja);
    this.eventos();
    this.bucle = this.bucle.bind(this);
    requestAnimationFrame(this.bucle);
  }

  redimensionar() {
    const r = this.caja.getBoundingClientRect();
    this.dpr = Math.min(2, window.devicePixelRatio || 1);
    this.w = Math.max(1, r.width);
    this.h = Math.max(1, r.height);
    this.c.width = Math.round(this.w * this.dpr);
    this.c.height = Math.round(this.h * this.dpr);
    this.cacheCalles.width = this.c.width;
    this.cacheCalles.height = this.c.height;
    this.cacheVista = "";
  }

  get kx() { return Math.cos((this.centro.lat * Math.PI) / 180); }
  aPantalla(lat, lng) {
    return [this.w / 2 + (lng - this.centro.lng) * this.escala * this.kx, this.h / 2 - (lat - this.centro.lat) * this.escala];
  }
  aMapa(x, y) {
    return { lat: this.centro.lat - (y - this.h / 2) / this.escala, lng: this.centro.lng + (x - this.w / 2) / (this.escala * this.kx) };
  }

  encuadrarCiudad() {
    // Mancha urbana de Celaya.
    this.encuadrar(20.468, -100.885, 20.585, -100.742);
  }
  encuadrar(lat1, lng1, lat2, lng2) {
    this.centro = { lat: (lat1 + lat2) / 2, lng: (lng1 + lng2) / 2 };
    const ex = (this.w - 60) / ((lng2 - lng1) * this.kx);
    const ey = (this.h - 60) / (lat2 - lat1);
    this.escala = Math.max(3000, Math.min(400000, Math.min(ex, ey)));
    this.cacheVista = "";
  }
  irA(lat, lng, escala) {
    const desde = { ...this.centro, e: this.escala };
    const hasta = { lat, lng, e: escala ?? Math.max(this.escala, 60000) };
    const t0 = performance.now();
    const dur = reducir ? 1 : 650;
    const paso = (t) => {
      const k = Math.min(1, (t - t0) / dur);
      const f = 1 - Math.pow(1 - k, 3);
      this.centro = { lat: desde.lat + (hasta.lat - desde.lat) * f, lng: desde.lng + (hasta.lng - desde.lng) * f };
      this.escala = desde.e * Math.pow(hasta.e / desde.e, f);
      this.cacheVista = "";
      if (k < 1) requestAnimationFrame(paso);
    };
    requestAnimationFrame(paso);
  }
  zoom(factor, x = this.w / 2, y = this.h / 2) {
    const antes = this.aMapa(x, y);
    this.escala = Math.max(3000, Math.min(400000, this.escala * factor));
    const despues = this.aMapa(x, y);
    this.centro.lat += antes.lat - despues.lat;
    this.centro.lng += antes.lng - despues.lng;
    this.cacheVista = "";
  }

  eventos() {
    let arrastre = null;
    const punteros = new Map();
    this.c.addEventListener("wheel", (e) => {
      e.preventDefault();
      const r = this.c.getBoundingClientRect();
      this.zoom(Math.exp(-e.deltaY * 0.0016), e.clientX - r.left, e.clientY - r.top);
    }, { passive: false });
    this.c.addEventListener("pointerdown", (e) => {
      this.c.setPointerCapture(e.pointerId);
      punteros.set(e.pointerId, { x: e.clientX, y: e.clientY });
      arrastre = { x: e.clientX, y: e.clientY, movio: false, dist: null };
      this.c.classList.add("arrastrando");
    });
    this.c.addEventListener("pointermove", (e) => {
      const r = this.c.getBoundingClientRect();
      if (punteros.has(e.pointerId)) punteros.set(e.pointerId, { x: e.clientX, y: e.clientY });
      if (arrastre && punteros.size === 2) {
        const [a, b] = [...punteros.values()];
        const d = Math.hypot(a.x - b.x, a.y - b.y);
        if (arrastre.dist) this.zoom(d / arrastre.dist, (a.x + b.x) / 2 - r.left, (a.y + b.y) / 2 - r.top);
        arrastre.dist = d;
        arrastre.movio = true;
        return;
      }
      if (arrastre) {
        const dx = e.clientX - arrastre.x;
        const dy = e.clientY - arrastre.y;
        if (Math.abs(dx) + Math.abs(dy) > 3) arrastre.movio = true;
        if (arrastre.movio) {
          this.centro.lng -= dx / (this.escala * this.kx);
          this.centro.lat += dy / this.escala;
          arrastre.x = e.clientX;
          arrastre.y = e.clientY;
          this.cacheVista = "";
        }
        return;
      }
      this.hover = this.puntoEn(e.clientX - r.left, e.clientY - r.top);
      this.c.style.cursor = this.hover ? "pointer" : "grab";
      mostrarGlobo(this.hover, this);
    });
    const soltar = (e) => {
      punteros.delete(e.pointerId);
      this.c.classList.remove("arrastrando");
      if (arrastre && !arrastre.movio) {
        const r = this.c.getBoundingClientRect();
        const p = this.puntoEn(e.clientX - r.left, e.clientY - r.top);
        if (p) abrirDetalle(p.id);
      }
      if (punteros.size === 0) arrastre = null;
    };
    this.c.addEventListener("pointerup", soltar);
    this.c.addEventListener("pointercancel", soltar);
    this.c.addEventListener("pointerleave", () => { this.hover = null; mostrarGlobo(null, this); });
    this.c.addEventListener("dblclick", (e) => {
      const r = this.c.getBoundingClientRect();
      this.zoom(1.8, e.clientX - r.left, e.clientY - r.top);
    });
  }

  radio(p) {
    const base = 5 + Math.min(9, (p.vecinos - 1) * 2.2);
    return base * Math.max(0.85, Math.min(1.6, Math.sqrt(this.escala / 15000)));
  }
  visibles() {
    return this.puntos.filter((p) => !estado.ocultos.has(p.grupo));
  }
  puntoEn(x, y) {
    let mejor = null;
    let dm = Infinity;
    for (const p of this.visibles()) {
      const [px, py] = this.aPantalla(p.lat, p.lng);
      const d = Math.hypot(px - x, py - y);
      if (d < this.radio(p) + 7 && d < dm) { mejor = p; dm = d; }
    }
    return mejor;
  }

  dibujarCalles() {
    const vista = `${this.centro.lat.toFixed(6)}|${this.centro.lng.toFixed(6)}|${this.escala.toFixed(1)}|${this.w}x${this.h}`;
    if (vista === this.cacheVista || !this.calles) return;
    this.cacheVista = vista;
    const g = this.cacheCalles.getContext("2d");
    g.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    g.clearRect(0, 0, this.w, this.h);
    const k = this.calles.escala;
    const s = this.escala;
    const kx = this.kx;
    const cx = this.w / 2 - this.centro.lng * s * kx;
    const cy = this.h / 2 + this.centro.lat * s;
    const capa = (lista, color, ancho) => {
      g.beginPath();
      for (const p of lista) {
        for (let i = 0; i < p.length; i += 2) {
          const x = cx + (p[i + 1] / k) * s * kx;
          const y = cy - (p[i] / k) * s;
          if (i === 0) g.moveTo(x, y); else g.lineTo(x, y);
        }
      }
      g.strokeStyle = color;
      g.lineWidth = ancho;
      g.lineJoin = "round";
      g.lineCap = "round";
      g.stroke();
    };
    const z = Math.max(0.5, Math.min(2.2, s / 20000));
    capa(this.calles.normales, "rgba(233, 211, 163, 0.12)", 0.7 * z);
    capa(this.calles.avenidas, "rgba(240, 169, 189, 0.26)", 1.5 * z);
    // Nombres de avenidas al acercarse.
    if (s > 30000) {
      g.font = `600 ${Math.min(13, 9 + s / 30000)}px Montserrat, system-ui`;
      g.fillStyle = "rgba(241, 230, 232, 0.42)";
      g.textAlign = "center";
      const puestos = [];
      for (const [nombre, p] of this.calles.nombres) {
        const m = Math.floor(p.length / 4) * 2;
        const x = cx + (p[m + 1] / k) * s * kx;
        const y = cy - (p[m] / k) * s;
        if (x < 40 || y < 20 || x > this.w - 40 || y > this.h - 20) continue;
        if (puestos.some(([a, b]) => Math.abs(a - x) < 140 && Math.abs(b - y) < 22)) continue;
        puestos.push([x, y]);
        g.fillText(nombre, x, y - 4);
        if (puestos.length > 18) break;
      }
    }
  }

  bucle(t) {
    const g = this.ctx;
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.clearRect(0, 0, this.c.width, this.c.height);
    this.dibujarCalles();
    g.drawImage(this.cacheCalles, 0, 0);
    g.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    const puntos = this.visibles();

    if (this.calor && puntos.length) {
      g.save();
      g.globalCompositeOperation = "lighter";
      for (const p of puntos) {
        if (!p.prioridad.abierto) continue;
        const [x, y] = this.aPantalla(p.lat, p.lng);
        const r = Math.max(40, this.escala / 500) * (0.7 + p.prioridad.puntaje / 140);
        const gr = g.createRadialGradient(x, y, 0, x, y, r);
        gr.addColorStop(0, "rgba(240, 120, 110, 0.32)");
        gr.addColorStop(0.5, "rgba(198, 157, 87, 0.12)");
        gr.addColorStop(1, "rgba(198, 157, 87, 0)");
        g.fillStyle = gr;
        g.fillRect(x - r, y - r, r * 2, r * 2);
      }
      g.restore();
    }

    // Resueltos abajo, críticos arriba.
    const orden = [...puntos].sort((a, b) => (a.prioridad.abierto - b.prioridad.abierto) || a.prioridad.puntaje - b.prioridad.puntaje);
    for (const p of orden) {
      let [x, y] = this.aPantalla(p.lat, p.lng);
      if (x < -30 || y < -30 || x > this.w + 30 || y > this.h + 30) continue;
      const color = grupo(p.grupo).color;
      let r = this.radio(p);
      let alfa = p.prioridad.abierto ? 1 : 0.45;

      // Caída de un punto recién llegado.
      const ini = this.animaciones.get(p.id);
      if (ini != null) {
        const k = (t - ini) / 1400;
        if (k >= 1) this.animaciones.delete(p.id);
        else {
          const caida = Math.min(1, k / 0.35);
          const rebote = 1 - Math.pow(1 - caida, 3);
          y -= (1 - rebote) * 46;
          for (let i = 0; i < 3; i++) {
            const kk = (k - i * 0.16) / 0.7;
            if (kk <= 0 || kk >= 1) continue;
            g.beginPath();
            g.arc(x, y, r + kk * 46, 0, Math.PI * 2);
            g.strokeStyle = `rgba(240, 169, 189, ${0.55 * (1 - kk)})`;
            g.lineWidth = 2;
            g.stroke();
          }
        }
      }

      // Vencido: anillo rojo que respira.
      if (p.prioridad.vencido && !reducir) {
        const k = ((t / 1600) + (p.lat * 1000) % 1) % 1;
        g.beginPath();
        g.arc(x, y, r + 3 + k * 14, 0, Math.PI * 2);
        g.strokeStyle = `rgba(255, 107, 87, ${0.6 * (1 - k)})`;
        g.lineWidth = 2;
        g.stroke();
      }

      g.save();
      g.globalAlpha = alfa;
      g.shadowColor = color;
      g.shadowBlur = p.prioridad.abierto ? 14 : 0;
      g.beginPath();
      g.arc(x, y, r, 0, Math.PI * 2);
      g.fillStyle = color;
      g.fill();
      g.restore();
      g.beginPath();
      g.arc(x, y, r, 0, Math.PI * 2);
      g.lineWidth = 1.6;
      g.strokeStyle = p.prioridad.nivel === "critica" ? "#ffd0c8" : "rgba(20, 14, 16, 0.85)";
      g.stroke();
      if (p.vecinos > 1 && r > 7) {
        g.fillStyle = "#1a1214";
        g.font = `800 ${Math.max(9, r * 0.95)}px Montserrat, system-ui`;
        g.textAlign = "center";
        g.textBaseline = "middle";
        g.fillText(String(p.vecinos), x, y + 0.5);
      }
      if ((estado.seleccion === p.id) || (this.hover && this.hover.id === p.id)) {
        g.beginPath();
        g.arc(x, y, r + 5, 0, Math.PI * 2);
        g.strokeStyle = "#fff";
        g.lineWidth = 2;
        g.stroke();
      }
    }
    requestAnimationFrame(this.bucle);
  }
}

function mostrarGlobo(p, mapa) {
  const el = $("#globo");
  if (!p) { el.classList.remove("visible"); return; }
  const [x, y] = mapa.aPantalla(p.lat, p.lng);
  el.innerHTML = `<b>${esc(p.incidencia)}${p.vecinos > 1 ? ` · ${p.vecinos} vecinos` : ""}</b>${esc(p.colonia ?? p.calle ?? "")} · ${esc(p.estatusTexto)}${p.folio ? ` · folio ${esc(p.folio)}` : ""}`;
  el.style.left = `${x}px`;
  el.style.top = `${y - mapa.radio(p)}px`;
  el.classList.add("visible");
}

async function cargarCalles(mapa) {
  $("#mapaVacio").hidden = false;
  try {
    const r = await fetch("/centro/calles.json");
    const j = await r.json();
    const avenida = /^(av(enida)?\.?|blvd\.?|bulevar|boulevard|eje|carretera|calzada|libramiento|prolongaci[oó]n|paseo)\b/i;
    const normales = [];
    const avenidas = [];
    const nombres = new Map();
    for (const [n, p] of j.calles) {
      if (avenida.test(n || "")) {
        avenidas.push(p);
        if (!nombres.has(n) || nombres.get(n).length < p.length) nombres.set(n, p);
      } else normales.push(p);
    }
    mapa.calles = { escala: j.escala, normales, avenidas, nombres: [...nombres.entries()].sort((a, b) => b[1].length - a[1].length) };
    mapa.cacheVista = "";
    $("#mapaVacio").hidden = true;
  } catch {
    $("#mapaVacio").innerHTML = "<div>No se pudieron cargar las calles.</div>";
  }
}

// ───────── indicadores
function animarNumero(el, valor, dec = 0) {
  const previo = Number(el.dataset.v ?? 0);
  el.dataset.v = valor;
  if (reducir || previo === valor || valor == null) { el.firstChild.nodeValue = fmt(valor, dec); return; }
  const t0 = performance.now();
  const paso = (t) => {
    const k = Math.min(1, (t - t0) / 900);
    const f = 1 - Math.pow(1 - k, 3);
    el.firstChild.nodeValue = fmt(previo + (valor - previo) * f, dec);
    if (k < 1) requestAnimationFrame(paso);
  };
  requestAnimationFrame(paso);
}

const ICONOS_KPI = {
  reportes: '<path d="M4 4h16v12H5.2L4 17.2z"/><path d="M8 9h8M8 12h5"/>',
  abiertos: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  vencidos: '<path d="M12 3l9.5 17h-19z"/><path d="M12 10v4M12 17.5v.01"/>',
  duplicados: '<circle cx="9" cy="9" r="4"/><path d="M3 20c0-3.3 2.7-6 6-6s6 2.7 6 6"/><path d="M16 4.5a4 4 0 010 7.6M21 20c0-2.6-1.6-4.9-4-5.7"/>',
  folio: '<path d="M13 2L4 14h7l-1 8 9-12h-7z"/>',
  resueltos: '<circle cx="12" cy="12" r="9"/><path d="M8 12.5l2.5 2.5L16 9.5"/>',
};

function pintarKpis(d) {
  const k = d.kpis;
  const tarjetas = [
    { id: "reportes", etq: "Reportes", v: k.reportes, sub: `${fmt(k.reportesHoy)} hoy · ${fmt(k.conFolio)} con folio del SIAC`, brillo: "#a02241" },
    { id: "abiertos", etq: "Abiertos", v: k.abiertos, sub: `${fmt(k.enProceso)} en proceso`, brillo: "#c69d57" },
    { id: "vencidos", etq: "Fuera de plazo", v: k.vencidos, sub: k.vencidos ? "Pasaron el plazo oficial del catálogo" : "Todo dentro del plazo oficial", clase: k.vencidos ? "alerta" : "", brillo: "#ff6b57" },
    { id: "duplicados", etq: "Duplicados evitados", v: k.duplicadosEvitados, sub: "Vecinos que se sumaron a un folio existente", brillo: "#8fb8ea" },
    { id: "folio", etq: "Del vecino al SIAC", v: k.segundosAlFolio, dec: 1, unidad: "s", sub: "Mediana del envío al folio", brillo: "#f0a9bd" },
    { id: "resueltos", etq: "Resueltos", v: k.resueltos, sub: "Según el estatus del SIAC", clase: "bien", brillo: "#007435" },
  ];
  const caja = $("#kpis");
  if (!caja.children.length) {
    caja.innerHTML = tarjetas
      .map((t) => `<article class="vidrio kpi ${t.clase ?? ""}" id="k-${t.id}"><span class="brillo" style="background:${t.brillo}"></span>
        <div class="etq">${svg(ICONOS_KPI[t.id])}${esc(t.etq)}</div>
        <div class="num"><span>0</span>${t.unidad ? `<small>${t.unidad}</small>` : ""}</div><div class="sub"></div></article>`)
      .join("");
  }
  for (const t of tarjetas) {
    const art = $(`#k-${t.id}`);
    art.className = `vidrio kpi ${t.clase ?? ""}`;
    animarNumero($(".num span", art), t.v, t.dec ?? 0);
    $(".sub", art).textContent = t.sub;
  }
}

// ───────── fila de atención
function pintarFila(d) {
  const ol = $("#fila");
  if (!d.fila.length) {
    ol.innerHTML = `<li class="vacio">${svg('<circle cx="12" cy="12" r="9"/><path d="M8 12.5l2.5 2.5L16 9.5"/>')}Sin pendientes en este periodo.</li>`;
    return;
  }
  const arriba = ol.scrollTop;
  ol.innerHTML = d.fila
    .map((p, i) => {
      const g = grupo(p.grupo);
      const chips = p.prioridad.factores
        .slice(1)
        .filter((f) => f.puntos > 0)
        .slice(0, 3)
        .map((f) => `<span class="chip ${/Vencido|Vence hoy/.test(f.texto) ? "rojo" : /vecinos/.test(f.texto) ? "oro" : ""}">${esc(f.texto)}</span>`)
        .join("");
      const plazo = p.prioridad.restan == null ? "" : p.prioridad.restan < 0 ? "" : ` · quedan ${p.prioridad.restan} d háb.`;
      return `<li><button type="button" class="item ${estado.seleccion === p.id ? "activo" : ""}" data-id="${esc(p.id)}">
        <span class="rango">${i + 1}</span>
        <span>
          <span class="tit"><i style="background:${g.color}"></i>${esc(p.incidencia)}</span>
          <span class="lug">${esc([p.calle, p.colonia].filter(Boolean).join(" · ") || "Sin calle")}${p.folio ? ` · folio ${esc(p.folio)}` : ""}</span>
          <span class="lug">${esc(p.area)} · ${esc(hace(p.creado))}${plazo}</span>
          ${chips ? `<span class="porque">${chips}</span>` : ""}
        </span>
        <span class="puntaje nivel-${p.prioridad.nivel}"><b>${p.prioridad.puntaje}</b><span>${esc(p.prioridad.nivel === "critica" ? "crítica" : p.prioridad.nivel)}</span></span>
      </button></li>`;
    })
    .join("");
  ol.scrollTop = arriba;
}

// ───────── dependencias
function pintarDependencias(d) {
  const caja = $("#dependencias");
  if (!d.dependencias.length) { caja.innerHTML = `<div class="vacio">Aún no hay reportes en este periodo.</div>`; return; }
  const max = Math.max(...d.dependencias.map((x) => x.total));
  caja.innerHTML = d.dependencias
    .slice(0, 8)
    .map((x) => {
      const pct = (n) => `${(n / max) * 100}%`;
      const recibidos = Math.max(0, x.abiertos - x.enProceso);
      return `<div class="dep">
        <span class="n">${esc(x.area)}</span>
        <span class="c">${fmt(x.abiertos)} abiertos${x.vencidos ? ` · <b class="r">${fmt(x.vencidos)} vencidos</b>` : ""} · ${fmt(x.resueltos)} resueltos</span>
        <span class="barra-apilada" aria-hidden="true">
          <span style="width:${pct(recibidos)};background:var(--dorado)"></span>
          <span style="width:${pct(x.enProceso)};background:var(--azul)"></span>
          <span style="width:${pct(x.resueltos)};background:#4cc38a"></span>
          <span style="width:${pct(x.total - x.abiertos - x.resueltos)};background:rgba(255,255,255,.18)"></span>
        </span>
      </div>`;
    })
    .join("");
}

// ───────── IA
function anillo(valor) {
  const r = 46;
  const c = 2 * Math.PI * r;
  const v = valor == null ? 0 : valor;
  return `<div class="anillo"><svg viewBox="0 0 112 112" aria-hidden="true">
      <defs><linearGradient id="gAn" x1="0" x2="1"><stop offset="0" stop-color="#a02241"/><stop offset="1" stop-color="#f0a9bd"/></linearGradient></defs>
      <circle cx="56" cy="56" r="${r}" fill="none" stroke="rgba(255,255,255,.07)" stroke-width="11"/>
      <circle cx="56" cy="56" r="${r}" fill="none" stroke="url(#gAn)" stroke-width="11" stroke-linecap="round" stroke-dasharray="${c}" stroke-dashoffset="${c * (1 - v)}" style="transition:stroke-dashoffset 1s cubic-bezier(.2,.8,.2,1)"/>
    </svg><div class="val">${valor == null ? "—" : `${fmt(v * 100)}<small>%</small>`}</div></div>`;
}

function pintarIa(d) {
  const ia = d.ia;
  const modelo = Object.entries(ia.modelos).sort((a, b) => b[1] - a[1])[0]?.[0] ?? "—";
  const med = estado.medicion;
  $("#ia").innerHTML = `
    <div class="ia-grande">
      ${anillo(ia.aceptadasSinCambio)}
      <div><b style="font:800 16px var(--titulo)">Propuestas aceptadas sin cambios</b>
      <p style="margin:4px 0 0;color:var(--texto-2);font-size:13px">De ${fmt(ia.enviadosConIa)} reportes enviados, el vecino no tuvo que corregir el tipo, la colonia ni la calle.</p></div>
    </div>
    <div class="metricas">
      <div class="metrica"><span>Clasificaciones</span><b>${fmt(ia.clasificaciones)}</b></div>
      <div class="metrica"><span>Respuesta (mediana)</span><b>${ia.latenciaP50 == null ? "—" : `${fmt(ia.latenciaP50 / 1000, 1)} s`}</b></div>
      <div class="metrica"><span>Costo de IA</span><b>US$${fmt(ia.costoUsd, 4)}</b></div>
      <div class="metrica"><span>Dudosas al modelo mayor</span><b>${fmt(ia.escaladas)}</b></div>
    </div>
    ${med ? `<div class="medicion"><b>${fmt(med.aciertoIncidencia * 100, 1)}%</b> de acierto medido
      <p>${fmt(med.casos)} casos reales y difíciles (texto, fotos y trampas) con ${esc(med.modelo)}. F1 macro ${fmt(med.macroF1, 3)}.</p></div>` : ""}
    ${ia.correcciones.length ? `<ul class="correcciones">${ia.correcciones.map((c) => `<li><span class="chip">${esc(c.campo)}</span> ${esc(c.ia ?? "—")} → <b>${esc(c.final ?? "—")}</b> <span style="color:var(--texto-3)">×${fmt(c.n)}</span></li>`).join("")}</ul>` : ""}
    <p style="margin:12px 0 0;color:var(--texto-3);font-size:11.5px">Modelo: ${esc(modelo)}${ia.errores ? ` · ${fmt(ia.errores)} fallas atendidas por el respaldo` : ""}</p>`;
  $("#verMedicion").hidden = !med;
}

// ───────── actividad
const ICONO_ACT = {
  app: '<path d="M7 3h10a1 1 0 011 1v16a1 1 0 01-1 1H7a1 1 0 01-1-1V4a1 1 0 011-1z"/><path d="M11 18h2"/>',
  siac: '<path d="M3 21h18M5 21V9l7-5 7 5v12M9 21v-6h6v6"/>',
};
function pintarActividad(d) {
  const ul = $("#actividad");
  if (!d.actividad.length) { ul.innerHTML = `<li class="vacio" style="display:block">Sin actividad todavía.</li>`; return; }
  const primera = estado.actividadVista.size === 0;
  ul.innerHTML = d.actividad
    .map((a) => {
      const clave = `${a.fecha}|${a.reporteId}|${a.texto}`;
      const nuevo = !primera && !estado.actividadVista.has(clave);
      estado.actividadVista.add(clave);
      const g = grupo(a.grupo);
      return `<li style="${nuevo ? "" : "animation:none"}"><span class="ic" style="color:${a.origen === "siac" ? "var(--dorado-claro)" : g.color}">${svg(ICONO_ACT[a.origen] ?? ICONO_ACT.app)}</span>
        <span class="t"><b>${esc(a.incidencia)}</b>${a.colonia ? ` · ${esc(a.colonia)}` : ""}<br>${esc(a.texto)}<time datetime="${esc(a.fecha)}">${esc(hace(a.fecha))} · ${esc(fechaCorta(a.fecha))}</time></span></li>`;
    })
    .join("");
}

// ───────── leyenda y dependencias del filtro
function pintarLeyenda(d) {
  const conteo = {};
  for (const p of d.puntos) conteo[p.grupo] = (conteo[p.grupo] ?? 0) + 1;
  $("#leyenda").innerHTML = Object.keys(GRUPOS)
    .filter((g) => conteo[g])
    .map((g) => `<button type="button" data-g="${esc(g)}" aria-pressed="${!estado.ocultos.has(g)}"><i style="background:${grupo(g).color}"></i>${esc(g)} · ${conteo[g]}</button>`)
    .join("");
}
function llenarDependencias(d) {
  const sel = $("#dependencia");
  const actual = sel.value;
  const conocidas = new Set([...sel.options].map((o) => o.value));
  for (const x of d.dependencias) {
    if (x.areaClave == null || conocidas.has(String(x.areaClave))) continue;
    const o = document.createElement("option");
    o.value = String(x.areaClave);
    o.textContent = x.area;
    sel.appendChild(o);
  }
  sel.value = actual;
}

// ───────── avisos y sonido
let audio = null;
function campanita() {
  if (!estado.sonido) return;
  try {
    audio ??= new AudioContext();
    const t = audio.currentTime;
    for (const [i, f] of [880, 1318.5].entries()) {
      const o = audio.createOscillator();
      const g = audio.createGain();
      o.type = "sine";
      o.frequency.value = f;
      g.gain.setValueAtTime(0, t + i * 0.12);
      g.gain.linearRampToValueAtTime(0.12, t + i * 0.12 + 0.02);
      g.gain.exponentialRampToValueAtTime(0.0001, t + i * 0.12 + 0.6);
      o.connect(g).connect(audio.destination);
      o.start(t + i * 0.12);
      o.stop(t + i * 0.12 + 0.65);
    }
  } catch { /* sin audio */ }
}
function avisar(p) {
  const el = document.createElement("div");
  el.className = "aviso";
  el.innerHTML = `<span class="ic">${svg('<path d="M12 2a7 7 0 017 7c0 5-7 13-7 13S5 14 5 9a7 7 0 017-7z"/><circle cx="12" cy="9" r="2.5"/>')}</span>
    <span><b>Nuevo reporte · ${esc(p.incidencia)}</b><span>${esc([p.calle, p.colonia].filter(Boolean).join(" · "))}${p.folio ? ` · folio ${esc(p.folio)}` : " · enviando al SIAC"}</span></span>`;
  el.addEventListener("click", () => abrirDetalle(p.id));
  $("#avisos").prepend(el);
  setTimeout(() => { el.classList.add("sale"); setTimeout(() => el.remove(), 400); }, 6500);
}

// ───────── detalle
async function abrirDetalle(id) {
  estado.seleccion = id;
  document.querySelectorAll(".item").forEach((b) => b.classList.toggle("activo", b.dataset.id === id));
  const cajon = $("#cajon");
  $("#cajonTitulo").textContent = "Cargando…";
  $("#cajonSub").textContent = "";
  $("#cajonCuerpo").innerHTML = "";
  cajon.classList.add("abierto");
  cajon.setAttribute("aria-hidden", "false");
  $("#velo").classList.add("abierto");
  $("#cerrarCajon").focus();
  try {
    const r = await fetch(`/api/centro/reporte/${encodeURIComponent(id)}`);
    if (r.status === 401) return (location.href = "/centro/entrar");
    const p = await r.json();
    if (!r.ok) throw new Error(p.mensaje ?? "Error");
    mapa.irA(p.lat, p.lng, Math.max(mapa.escala, 90000));
    $("#cajonTitulo").textContent = p.incidencia;
    $("#cajonSub").innerHTML = `<span class="estatus ${claseEstatus(p)}"><i></i>${esc(p.estatusTexto)}</span> ${p.folio ? `&nbsp;Folio SIAC <b>${esc(p.folio)}</b>` : ""}`;
    const lugar = [p.calle && `${p.calle}${p.numero && p.numero !== "S/N" ? ` ${p.numero}` : ""}`, p.entre1 && p.entre2 ? `entre ${p.entre1} y ${p.entre2}` : p.entre1 ? `esq. ${p.entre1}` : null, p.colonia].filter(Boolean).join(", ");
    const total = p.prioridad.factores.reduce((s, f) => s + f.puntos, 0);
    $("#cajonCuerpo").innerHTML = `
      ${p.foto ? `<div class="foto"><img src="${esc(p.foto)}" alt="Foto del vecino (rostros y placas difuminados)"></div>` : `<div class="foto sin">${svg('<path d="M4 7h3l2-3h6l2 3h3v12H4z"/><path d="M3 3l18 18"/>')}Sin foto: se reportó por texto o voz.</div>`}
      <div class="bloque"><h4>Dónde</h4><p>${esc(lugar || "Ver en el mapa")}</p><p style="color:var(--texto-3);font-size:12.5px;margin-top:4px">${esc(p.area)}${p.servicio ? ` · ${esc(p.servicio)}` : ""} · ${p.vecinos > 1 ? `${p.vecinos} vecinos` : "1 vecino"} · ${esc(fechaCorta(p.creado))}</p></div>
      ${p.descripcion ? `<div class="bloque"><h4>Lo que dijo el vecino</h4><p class="cita">“${esc(p.descripcion)}”</p></div>` : ""}
      ${p.prioridad.abierto ? `<div class="bloque"><h4>Por qué está en el lugar que está</h4>
        ${p.prioridad.factores.map((f) => `<div class="factor"><span>${esc(f.texto)}</span><b>${f.puntos > 0 ? "+" : ""}${f.puntos}</b></div>`).join("")}
        <div class="factor total"><span>Puntaje (máximo 100)</span><b>${Math.max(1, Math.min(100, total))}</b></div>
        <p style="color:var(--texto-3);font-size:12px;margin-top:8px">Día hábil ${p.prioridad.diasHabiles}${p.prioridad.restan != null ? ` · plazo ${p.prioridad.diasHabiles + p.prioridad.restan} d háb.` : ""}. Reglas fijas, sin IA.</p></div>` : ""}
      ${p.ia ? `<div class="bloque"><h4>Lo que vio la IA</h4>
        ${p.ia.motivo ? `<p>${esc(p.ia.motivo)}</p>` : ""}
        ${p.ia.resumenCuadrilla ? `<p style="margin-top:8px;color:var(--texto-2)"><b>Para la cuadrilla:</b> ${esc(p.ia.resumenCuadrilla)}</p>` : ""}
        ${p.ia.confianza != null ? `<div class="confianza" title="Confianza"><span style="width:${Math.round(p.ia.confianza * 100)}%"></span></div>
        <p style="color:var(--texto-3);font-size:12px;margin-top:6px">Confianza ${fmt(p.ia.confianza * 100)}% · ${esc(p.ia.modelo)} · ${fmt(p.ia.latenciaMs / 1000, 1)} s</p>` : ""}
        ${p.correcciones.length ? `<p style="margin-top:8px;font-size:12.5px">El vecino corrigió: ${p.correcciones.map((c) => `${esc(c.campo)} (${esc(c.ia)} → ${esc(c.final)})`).join(", ")}</p>` : ""}
      </div>` : ""}
      <div class="bloque"><h4>Línea de tiempo</h4><ol class="tiempo">${p.eventos.map((e) => `<li>${esc(e.texto)}${e.observaciones ? `<br><span style="color:var(--texto-2)">“${esc(e.observaciones)}”</span>` : ""}<time>${esc(fechaCorta(e.fecha))} · ${e.origen === "siac" ? "SIAC" : "App"}</time></li>`).join("")}</ol></div>
      ${p.peticion ? `<div class="bloque"><h4>Lo que recibió el SIAC</h4><p class="peticion">${esc(p.peticion)}</p></div>` : ""}
      <div class="acciones-cajon">
        <a class="boton principal" href="${esc(p.mapsUrl)}" target="_blank" rel="noopener">Abrir en Google Maps</a>
        <a class="boton" href="${esc(p.paginaCuadrilla)}" target="_blank" rel="noopener">Página de la cuadrilla</a>
        ${p.folio ? `<button class="boton" type="button" id="copiarFolio">Copiar folio</button>` : ""}
      </div>`;
    $("#copiarFolio")?.addEventListener("click", async (e) => {
      await navigator.clipboard?.writeText(p.folio);
      e.target.textContent = "Folio copiado";
    });
  } catch (e) {
    $("#cajonTitulo").textContent = "No se pudo abrir";
    $("#cajonCuerpo").innerHTML = `<div class="vacio">${esc(e.message)}</div>`;
  }
}
function cerrarDetalle() {
  estado.seleccion = null;
  $("#cajon").classList.remove("abierto");
  $("#cajon").setAttribute("aria-hidden", "true");
  $("#velo").classList.remove("abierto");
  document.querySelectorAll(".item.activo").forEach((b) => b.classList.remove("activo"));
}

// ───────── medición
function pintarMedicion() {
  const m = estado.medicion;
  if (!m) return;
  $("#medSub").textContent = `${fmt(m.casos)} casos · ${m.modelo}${m.modeloEscala ? ` + ${m.modeloEscala} en los dudosos` : ""} · ${fechaCorta(m.fecha)}`;
  const etiquetas = m.matriz.etiquetas;
  const max = Math.max(1, ...m.matriz.valores.flat());
  const celda = (v, i, j) => {
    if (!v) return `<td></td>`;
    const a = 0.12 + 0.88 * (v / max);
    return i === j ? `<td class="diag" style="background:rgba(169,211,142,${a})">${v}</td>` : `<td style="background:rgba(255,107,87,${0.15 + 0.7 * (v / max)})">${v}</td>`;
  };
  $("#medCuerpo").innerHTML = `
    <div class="metricas" style="grid-template-columns:repeat(4,1fr);margin-top:0">
      <div class="metrica"><span>Acierto (tipo de problema)</span><b>${fmt(m.aciertoIncidencia * 100, 1)}%</b></div>
      <div class="metrica"><span>Acierto (dependencia)</span><b>${fmt(m.aciertoArea * 100, 1)}%</b></div>
      <div class="metrica"><span>Respuesta p50 / p95</span><b>${fmt(m.latenciaP50 / 1000, 1)} / ${fmt(m.latenciaP95 / 1000, 1)} s</b></div>
      <div class="metrica"><span>Costo por 1,000 reportes</span><b>US$${fmt(m.costoPor1000, 2)}</b></div>
    </div>
    ${m.conjuntos?.length ? `<h4 style="font:800 12px var(--titulo);letter-spacing:.1em;text-transform:uppercase;color:var(--dorado-claro);margin:22px 0 8px">Por tipo de prueba</h4>
    <table class="tabla"><thead><tr><th>Conjunto</th><th>Qué prueba</th><th class="num">Casos</th><th class="num">Acierto</th></tr></thead><tbody>
    ${m.conjuntos.map((c) => `<tr><td><b>${esc(c.nombre)}</b></td><td style="color:var(--texto-2)">${esc(c.descripcion ?? "")}</td><td class="num">${fmt(c.n)}</td><td class="num">${fmt(c.acierto * 100, 1)}%</td></tr>`).join("")}
    </tbody></table>` : ""}
    <h4 style="font:800 12px var(--titulo);letter-spacing:.1em;text-transform:uppercase;color:var(--dorado-claro);margin:22px 0 8px">Por tipo de problema</h4>
    <table class="tabla"><thead><tr><th>Incidencia</th><th class="num">Casos</th><th class="num">Precisión</th><th class="num">Exhaustividad</th><th class="num">F1</th></tr></thead><tbody>
    ${m.porClase.map((c) => `<tr><td>${esc(c.nombre)}</td><td class="num">${fmt(c.n)}</td><td class="num">${fmt(c.precision * 100, 0)}%</td><td class="num">${fmt(c.recall * 100, 0)}%</td><td class="num">${fmt(c.f1, 2)}</td></tr>`).join("")}
    </tbody></table>
    <h4 style="font:800 12px var(--titulo);letter-spacing:.1em;text-transform:uppercase;color:var(--dorado-claro);margin:22px 0 8px">Matriz de confusión (fila = correcto, columna = lo que dijo la IA)</h4>
    <div style="overflow:auto"><table class="matriz"><thead><tr><th></th>${etiquetas.map((e) => `<th class="rot">${esc(e)}</th>`).join("")}</tr></thead>
    <tbody>${m.matriz.valores.map((fila, i) => `<tr><th style="text-align:right;white-space:nowrap">${esc(etiquetas[i])}</th>${fila.map((v, j) => celda(v, i, j)).join("")}</tr>`).join("")}</tbody></table></div>`;
}

// ───────── ciclo de datos
let mapa;
async function cargar() {
  const q = new URLSearchParams({ periodo: estado.periodo });
  if (estado.area) q.set("area", estado.area);
  try {
    const r = await fetch(`/api/centro/resumen?${q}`, { cache: "no-store" });
    if (r.status === 401) { location.href = "/centro/entrar"; return; }
    if (!r.ok) throw new Error(String(r.status));
    const d = await r.json();
    const ids = new Set(d.puntos.map((p) => p.id));
    if (estado.vistos) {
      const nuevos = d.puntos.filter((p) => !estado.vistos.has(p.id) && Date.now() - Date.parse(p.creado) < 10 * 60_000);
      const t = performance.now();
      for (const p of nuevos.slice(0, 5)) { mapa.animaciones.set(p.id, t); avisar(p); }
      if (nuevos.length) campanita();
    }
    estado.vistos = ids;
    estado.datos = d;
    estado.ultimoOk = Date.now();
    mapa.puntos = d.puntos;
    $("#pildoraPrueba").hidden = !d.siac.pruebas;
    pintarKpis(d);
    pintarFila(d);
    pintarDependencias(d);
    pintarIa(d);
    pintarActividad(d);
    pintarLeyenda(d);
    llenarDependencias(d);
    $("#vivo").classList.remove("caido");
  } catch {
    $("#vivo").classList.add("caido");
  }
}

function reloj() {
  const s = estado.ultimoOk ? Math.round((Date.now() - estado.ultimoOk) / 1000) : null;
  $("#vivoHace").textContent = s == null ? "conectando…" : s < 3 ? "actualizado ahora" : `hace ${s} s`;
  if (s != null && s > 30) $("#vivo").classList.add("caido");
}

function cambiarPeriodo(p) {
  estado.periodo = p;
  estado.vistos = null; // no avisar de "nuevos" que solo entraron por el filtro
  document.querySelectorAll("#periodo button").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.p === p)));
  $("#exportar").href = `/api/centro/exportar.csv?periodo=${p === "hoy" ? "7d" : p}`;
  cargar();
}

function iniciar() {
  mapa = new Mapa($("#mapa"), $("#mapaCaja"));
  mapa.encuadrarCiudad();
  cargarCalles(mapa);

  $("#periodo").addEventListener("click", (e) => { const b = e.target.closest("button"); if (b) cambiarPeriodo(b.dataset.p); });
  $("#dependencia").addEventListener("change", (e) => { estado.area = e.target.value; estado.vistos = null; cargar(); });
  $("#fila").addEventListener("click", (e) => { const b = e.target.closest(".item"); if (b) abrirDetalle(b.dataset.id); });
  $("#leyenda").addEventListener("click", (e) => {
    const b = e.target.closest("button");
    if (!b) return;
    const g = b.dataset.g;
    if (estado.ocultos.has(g)) estado.ocultos.delete(g); else estado.ocultos.add(g);
    b.setAttribute("aria-pressed", String(!estado.ocultos.has(g)));
  });
  $("#zMas").addEventListener("click", () => mapa.zoom(1.6));
  $("#zMenos").addEventListener("click", () => mapa.zoom(1 / 1.6));
  $("#zCentro").addEventListener("click", () => mapa.encuadrarCiudad());
  $("#zCalor").addEventListener("click", (e) => {
    mapa.calor = !mapa.calor;
    e.currentTarget.setAttribute("aria-pressed", String(mapa.calor));
  });
  $("#cerrarCajon").addEventListener("click", cerrarDetalle);
  $("#velo").addEventListener("click", cerrarDetalle);
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") cerrarDetalle(); });

  const pintarSonido = () => {
    $("#sonido").setAttribute("aria-pressed", String(estado.sonido));
    $("#ondas").setAttribute("opacity", estado.sonido ? "1" : ".35");
  };
  pintarSonido();
  $("#sonido").addEventListener("click", () => {
    estado.sonido = !estado.sonido;
    localStorage.setItem("centro.sonido", estado.sonido ? "1" : "0");
    pintarSonido();
    campanita();
  });
  $("#sala").addEventListener("click", async () => {
    document.body.classList.toggle("sala");
    try {
      if (!document.fullscreenElement) await document.documentElement.requestFullscreen();
      else await document.exitFullscreen();
    } catch { /* el navegador no lo permite */ }
  });
  document.addEventListener("fullscreenchange", () => { if (!document.fullscreenElement) document.body.classList.remove("sala"); });
  $("#salir").addEventListener("click", async () => {
    await fetch("/api/centro/salir", { method: "POST" });
    location.href = "/centro/entrar";
  });
  $("#verMedicion").addEventListener("click", () => { pintarMedicion(); $("#ventanaMedicion").showModal(); });
  $("#cerrarMedicion").addEventListener("click", () => $("#ventanaMedicion").close());

  fetch("/api/centro/medicion").then((r) => (r.ok ? r.json() : null)).then((m) => { estado.medicion = m; if (estado.datos) pintarIa(estado.datos); }).catch(() => {});
  cargar();
  setInterval(() => { if (!document.hidden) cargar(); }, 4000);
  setInterval(reloj, 1000);
  document.addEventListener("visibilitychange", () => { if (!document.hidden) cargar(); });
}

document.addEventListener("DOMContentLoaded", iniciar);
