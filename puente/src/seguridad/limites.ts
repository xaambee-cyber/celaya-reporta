// Límites por teléfono e IP (ventana deslizante en memoria: el puente es un solo proceso).
export interface Regla {
  maximo: number;
  ventanaMs: number;
}

export const LIMITES = {
  registro: { maximo: 20, ventanaMs: 60 * 60_000 }, // por IP
  clasificar: { maximo: 40, ventanaMs: 60 * 60_000 }, // por teléfono
  reportar: { maximo: 10, ventanaMs: 24 * 60 * 60_000 }, // por teléfono
  geo: { maximo: 240, ventanaMs: 60 * 60_000 },
  general: { maximo: 600, ventanaMs: 60 * 60_000 },
} satisfies Record<string, Regla>;

export class Limitador {
  private golpes = new Map<string, number[]>();

  /** true si todavía puede; registra el intento. */
  permitir(clave: string, r: Regla, ahora = Date.now()): boolean {
    const l = (this.golpes.get(clave) ?? []).filter((t) => ahora - t < r.ventanaMs);
    if (l.length >= r.maximo) {
      this.golpes.set(clave, l);
      return false;
    }
    l.push(ahora);
    this.golpes.set(clave, l);
    if (this.golpes.size > 100_000) this.golpes.clear();
    return true;
  }
}
