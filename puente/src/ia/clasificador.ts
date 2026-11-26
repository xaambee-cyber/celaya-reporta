// Orquesta la clasificación:
//   modelo barato → (si dudó entre 0.55 y 0.80) modelo mayor → guardias.
// Si la IA de la nube falla, NO se inventa nada: se usa la regla de palabras clave
// (si hay texto) o se le pregunta al vecino, y queda marcado como "degradada".
import { ProveedorSimulado } from "./simulado.js";
import { decidir, UMBRAL_ASIGNA, UMBRAL_DUDA, type Decision } from "./guardias.js";
import { VERSION_INSTRUCCIONES } from "./instrucciones.js";
import { ErrorIa, type EntradaIa, type ProveedorIa, type RespuestaIa } from "./proveedor.js";

export interface Llamada {
  etapa: "principal" | "escala" | "respaldo";
  proveedor: string;
  modelo: string;
  versionPrompt: string;
  confianza: number | null;
  latenciaMs: number;
  tokensEntrada?: number;
  tokensSalida?: number;
  costoUsd?: number;
  salida?: unknown;
  error?: string;
}

export interface Clasificacion {
  decision: Decision;
  llamadas: Llamada[];
  /** true si la IA principal falló y se usó el respaldo. */
  degradada: boolean;
  proveedor: string;
  modelo: string;
  latenciaMs: number;
}

function registro(etapa: Llamada["etapa"], r: RespuestaIa): Llamada {
  return {
    etapa,
    proveedor: r.proveedor,
    modelo: r.modelo,
    versionPrompt: VERSION_INSTRUCCIONES,
    confianza: r.salida.confianza,
    latenciaMs: r.latenciaMs,
    tokensEntrada: r.tokensEntrada,
    tokensSalida: r.tokensSalida,
    costoUsd: r.costoUsd,
    salida: r.salida,
  };
}

export class Clasificador {
  private respaldo = new ProveedorSimulado();

  constructor(
    private proveedor: ProveedorIa,
    /** Se llama cuando la IA falla por cuota o credencial: alguien debe enterarse. */
    private alAvisar?: (e: ErrorIa) => void,
  ) {}

  get nombreProveedor(): string {
    return this.proveedor.nombre;
  }

  async clasificar(e: EntradaIa): Promise<Clasificacion> {
    const t0 = Date.now();
    const llamadas: Llamada[] = [];
    let mejor: RespuestaIa | null = null;
    let degradada = false;

    try {
      mejor = await this.proveedor.clasificar(e);
      llamadas.push(registro("principal", mejor));
    } catch (err) {
      const ei = err instanceof ErrorIa ? err : new ErrorIa(String(err), "otro");
      llamadas.push({ etapa: "principal", proveedor: this.proveedor.nombre, modelo: "?", versionPrompt: VERSION_INSTRUCCIONES, confianza: null, latenciaMs: Date.now() - t0, error: ei.message.slice(0, 300) });
      if (ei.causa === "cuota" || ei.causa === "credencial") this.alAvisar?.(ei);
    }

    // Escalar solo los casos dudosos (~10–15 %).
    const c = mejor?.salida.confianza ?? 0;
    if (mejor && this.proveedor.modeloEscala && c >= UMBRAL_DUDA && c < UMBRAL_ASIGNA) {
      try {
        const r2 = await this.proveedor.clasificar(e, this.proveedor.modeloEscala);
        llamadas.push(registro("escala", r2));
        if (r2.salida.confianza > c) mejor = r2;
      } catch (err) {
        llamadas.push({ etapa: "escala", proveedor: this.proveedor.nombre, modelo: this.proveedor.modeloEscala, versionPrompt: VERSION_INSTRUCCIONES, confianza: null, latenciaMs: 0, error: String((err as Error).message).slice(0, 300) });
      }
    }

    if (!mejor) {
      degradada = this.proveedor.nombre !== "simulado";
      mejor = await this.respaldo.clasificar({ ...e, fotoJpeg: e.fotoJpeg && e.texto ? undefined : e.fotoJpeg });
      // Sin IA real no se puede juzgar la foto: no se marca como dudosa ni ilegible.
      mejor.salida = { ...mejor.salida, calidadFoto: e.fotoJpeg ? "regular" : "sin_foto", autenticidad: e.fotoJpeg ? "foto_real" : "sin_foto" };
      llamadas.push(registro("respaldo", mejor));
    }

    const decision = decidir(mejor.salida, { texto: e.texto, tieneFoto: !!e.fotoJpeg });
    return { decision, llamadas, degradada, proveedor: mejor.proveedor, modelo: mejor.modelo, latenciaMs: Date.now() - t0 };
  }
}
