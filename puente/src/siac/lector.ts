// Lee las respuestas del SIAC SIN un parser XML: se busca el elemento *Result
// y se decodifican solo las 5 entidades estándar. Así no existe ataque XXE
// (no hay DTD ni entidades externas que procesar) y el tamaño queda acotado.

const MAX_BYTES = 5 * 1024 * 1024;

export class ErrorSiac extends Error {
  constructor(
    message: string,
    readonly tipo: "fault" | "formato" | "http" | "vacio",
    readonly detalle?: string,
  ) {
    super(message);
  }
}

export class ErrorRed extends Error {
  constructor(
    message: string,
    /** true = el SIAC nunca recibió la petición: es seguro reintentar. */
    readonly seguroReintentar: boolean,
  ) {
    super(message);
  }
}

function decodificarEntidades(s: string): string {
  return s
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&#(\d+);/g, (_, n: string) => String.fromCodePoint(Number(n)))
    .replace(/&#x([0-9a-f]+);/gi, (_, n: string) => String.fromCodePoint(parseInt(n, 16)))
    .replace(/&amp;/g, "&");
}

/** Devuelve el JSON que viene como texto dentro de <XResult>…</XResult>. */
export function extraerResultado(xml: string, operacion: string): unknown {
  if (xml.length > MAX_BYTES) throw new ErrorSiac("Respuesta del SIAC demasiado grande", "formato");
  if (/<!DOCTYPE|<!ENTITY/i.test(xml)) throw new ErrorSiac("Respuesta con DTD rechazada", "formato");

  const fault = /<(?:\w+:)?Fault\b[\s\S]*?<faultstring>([\s\S]*?)<\/faultstring>/i.exec(xml);
  if (fault) throw new ErrorSiac("El SIAC respondió con un error SOAP", "fault", decodificarEntidades(fault[1] ?? "").slice(0, 500));

  const re = new RegExp(`<${operacion}Result>([\\s\\S]*?)</${operacion}Result>`);
  const m = re.exec(xml);
  if (!m) {
    if (new RegExp(`<${operacion}Result\\s*/>`).test(xml)) throw new ErrorSiac("El SIAC devolvió un resultado vacío", "vacio");
    throw new ErrorSiac("Respuesta del SIAC sin resultado", "formato");
  }
  const texto = decodificarEntidades(m[1] ?? "").trim();
  if (!texto) throw new ErrorSiac("El SIAC devolvió un resultado vacío", "vacio");
  try {
    return JSON.parse(texto);
  } catch {
    throw new ErrorSiac("El resultado del SIAC no es JSON", "formato", texto.slice(0, 200));
  }
}

/** La mayoría de las respuestas son {"Table":[...]} */
export function tabla(json: unknown): Record<string, unknown>[] {
  if (json && typeof json === "object" && Array.isArray((json as { Table?: unknown }).Table)) {
    return (json as { Table: Record<string, unknown>[] }).Table;
  }
  if (Array.isArray(json)) return json as Record<string, unknown>[];
  return [];
}

/** Folio devuelto por RegistraReporteSIAC (campo Column1). */
export function leerFolio(json: unknown): string {
  const filas = tabla(json);
  const fila = filas[0] ?? (json as Record<string, unknown>);
  const v = fila?.["Column1"];
  if (v === undefined || v === null || String(v).trim() === "" || String(v) === "0") {
    throw new ErrorSiac("El SIAC no devolvió folio", "vacio", JSON.stringify(json).slice(0, 200));
  }
  return String(v).trim();
}
