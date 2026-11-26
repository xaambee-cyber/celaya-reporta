// Contrato común de los proveedores de IA. Cambiar de Gemini a otro (o a un
// modelo propio del municipio) es escribir otra clase que cumpla esto.
import type { SalidaIa } from "./esquema.js";

export interface EntradaIa {
  fotoJpeg?: Buffer;
  texto?: string;
  horaLocal: string;
  colonia?: string;
  enElLugar: boolean;
}

export interface RespuestaIa {
  salida: SalidaIa;
  proveedor: string;
  modelo: string;
  latenciaMs: number;
  tokensEntrada?: number;
  tokensSalida?: number;
  costoUsd?: number;
}

export interface ProveedorIa {
  readonly nombre: string;
  clasificar(e: EntradaIa, modelo?: string): Promise<RespuestaIa>;
  /** Modelo mayor para casos dudosos, o null si no hay. */
  readonly modeloEscala: string | null;
}

export class ErrorIa extends Error {
  constructor(
    message: string,
    readonly causa: "tiempo" | "cuota" | "credencial" | "formato" | "red" | "otro",
  ) {
    super(message);
  }
}
