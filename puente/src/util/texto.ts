// Utilidades de texto: normalizar nombres de colonias y calles para compararlos,
// escapar HTML y recortar sin romper palabras.

/** "FRACC. El Vergel" → "EL VERGEL". Quita acentos, prefijos y signos. */
export function normalizarNombre(s: string): string {
  let t = s
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .toUpperCase()
    .replace(/[.,;:"'()]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
  const prefijos = [
    "FRACCIONAMIENTO", "FRACC", "COLONIA", "COL", "CONJUNTO HABITACIONAL", "CONJ HAB", "UNIDAD HABITACIONAL",
    "BARRIO DE", "BARRIO", "RESIDENCIAL", "PRIVADA", "EX HDA", "EX-HDA", "EXHACIENDA", "EX HACIENDA",
    "CALLE", "AVENIDA", "AV", "BLVD", "BOULEVARD", "CALZADA", "PROLONGACION", "PROL", "CARRETERA", "CARR",
  ];
  let cambio = true;
  while (cambio) {
    cambio = false;
    for (const p of prefijos) {
      if (t.startsWith(p + " ")) {
        t = t.slice(p.length + 1).trim();
        cambio = true;
      }
    }
  }
  return t;
}

function distanciaEdicion(a: string, b: string): number {
  if (a === b) return 0;
  const m = a.length;
  const n = b.length;
  if (!m) return n;
  if (!n) return m;
  let prev = Array.from({ length: n + 1 }, (_, j) => j);
  for (let i = 1; i <= m; i++) {
    const cur = [i];
    for (let j = 1; j <= n; j++) {
      const costo = a[i - 1] === b[j - 1] ? 0 : 1;
      cur[j] = Math.min(prev[j]! + 1, cur[j - 1]! + 1, prev[j - 1]! + costo);
    }
    prev = cur;
  }
  return prev[n]!;
}

/** Parecido entre 0 y 1 combinando edición y palabras en común. */
export function parecido(a: string, b: string): number {
  const x = normalizarNombre(a);
  const y = normalizarNombre(b);
  if (!x || !y) return 0;
  if (x === y) return 1;
  const ed = 1 - distanciaEdicion(x, y) / Math.max(x.length, y.length);
  const px = new Set(x.split(" "));
  const py = new Set(y.split(" "));
  const comunes = [...px].filter((p) => py.has(p)).length;
  const jac = comunes / new Set([...px, ...py]).size;
  const contiene = x.includes(y) || y.includes(x) ? 0.85 : 0;
  return Math.max(ed, jac, contiene);
}

export function escaparHtml(s: string): string {
  return s.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]!);
}

/** Recorta a `max` caracteres sin cortar una palabra a la mitad. */
export function recortar(s: string, max: number): string {
  if (s.length <= max) return s;
  const corte = s.slice(0, max - 1);
  const ultimo = corte.lastIndexOf(" ");
  return (ultimo > max * 0.6 ? corte.slice(0, ultimo) : corte).trimEnd() + "…";
}

/** Quita caracteres de control y espacios repetidos de lo que escribe el vecino. */
export function limpiarEntrada(s: string | undefined | null, max = 600): string {
  if (!s) return "";
  return s.replace(/[\u0000-\u0008\u000B-\u001F\u007F]/g, " ").replace(/\s+/g, " ").trim().slice(0, max);
}

/** Teléfono mexicano a 10 dígitos (quita +52, 521, espacios). Devuelve "" si no sirve. */
export function telefono10(s: string | undefined | null): string {
  const d = (s ?? "").replace(/\D/g, "");
  if (d.length === 10) return d;
  if (d.length === 12 && d.startsWith("52")) return d.slice(2);
  if (d.length === 13 && d.startsWith("521")) return d.slice(3);
  return "";
}
