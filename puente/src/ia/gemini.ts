// Adaptador de Gemini (API REST generateContent). Usa salida JSON con esquema:
// el modelo SOLO puede responder valores de la taxonomía.
// Se usa la versión de PAGO: en la gratuita Google usa el contenido para mejorar
// sus productos, y aquí viajan fotos de la calle de ciudadanos.
import { esquemaGemini, salidaIa } from "./esquema.js";
import { INSTRUCCIONES, partesVariables } from "./instrucciones.js";
import { ErrorIa, type EntradaIa, type ProveedorIa, type RespuestaIa } from "./proveedor.js";

/** USD por millón de tokens (entrada, salida). La salida incluye el "pensamiento".
 *  Hoja oficial de precios al 26-nov-2026; 3.8 Flash sube a 1.50 / 7.50 el 1-ene-2027.
 *  La familia 2.5 queda para quien ya la usaba: Google ya no la da a proyectos nuevos
 *  y 2.5 Flash se apaga el 1-dic-2026. */
const PRECIOS: Record<string, [number, number]> = {
  "gemini-3.5-flash-lite": [0.3, 2.5],
  "gemini-3.8-flash": [0.75, 3.75],
  "gemini-3.1-flash-lite": [0.25, 1.5],
  "gemini-2.5-flash-lite": [0.1, 0.4],
  "gemini-2.5-flash": [0.3, 2.5],
};

const esFamilia25 = (modelo: string) => modelo.startsWith("gemini-2.5");

/** El mínimo de "pensamiento" que acepta cada familia. Clasificar una foto no lo necesita
 *  y cada token de pensamiento se cobra como salida y agrega latencia. */
export function configPensamiento(modelo: string): Record<string, unknown> | undefined {
  if (esFamilia25(modelo)) return { thinkingBudget: 0 };
  // Flash-Lite acepta "minimal"; Flash empieza en "low".
  if (/^gemini-\d/.test(modelo)) return { thinkingLevel: modelo.includes("flash-lite") ? "minimal" : "low" };
  return undefined;
}

export class ProveedorGemini implements ProveedorIa {
  readonly nombre = "gemini";
  constructor(
    private llave: string,
    private modeloBase: string,
    readonly modeloEscala: string | null,
    private timeoutMs: number,
    private fetchFn: typeof fetch = fetch,
  ) {}

  async clasificar(e: EntradaIa, modelo = this.modeloBase): Promise<RespuestaIa> {
    const partes: unknown[] = [];
    if (e.fotoJpeg) partes.push({ inlineData: { mimeType: "image/jpeg", data: e.fotoJpeg.toString("base64") } });
    partes.push({ text: partesVariables({ ...e, tieneFoto: !!e.fotoJpeg }) });

    const pensamiento = this.sinPensamiento.has(modelo) ? undefined : configPensamiento(modelo);
    const generationConfig: Record<string, unknown> = {
      responseMimeType: "application/json",
      responseSchema: esquemaGemini,
      // En la familia 3 el pensamiento cuenta dentro de este tope: con 700 podría cortar el JSON.
      maxOutputTokens: esFamilia25(modelo) ? 700 : 2048,
    };
    // Google pide dejar la familia 3 en su temperatura por defecto: bajarla la hace repetirse.
    if (esFamilia25(modelo)) generationConfig.temperature = 0.1;
    if (pensamiento) generationConfig.thinkingConfig = pensamiento;

    const cuerpo = {
      systemInstruction: { parts: [{ text: INSTRUCCIONES }] },
      contents: [{ role: "user", parts: partes }],
      generationConfig,
    };

    const t0 = Date.now();
    let { res, texto } = await this.pedir(modelo, cuerpo);
    // Si el modelo no acepta ese ajuste de pensamiento, se repite UNA vez sin él y se recuerda:
    // es mejor un reporte un poco más lento que una IA muda por un parámetro.
    if (res.status === 400 && pensamiento && /thinking/i.test(texto)) {
      this.sinPensamiento.add(modelo);
      delete generationConfig.thinkingConfig;
      ({ res, texto } = await this.pedir(modelo, cuerpo));
    }
    const latenciaMs = Date.now() - t0;
    if (!res.ok) {
      const causa = res.status === 429 ? "cuota" : res.status === 401 || res.status === 403 ? "credencial" : "otro";
      throw new ErrorIa(`Gemini HTTP ${res.status}: ${texto.slice(0, 200)}`, causa);
    }
    let datos: {
      candidates?: { content?: { parts?: { text?: string }[] }; finishReason?: string }[];
      usageMetadata?: { promptTokenCount?: number; candidatesTokenCount?: number; thoughtsTokenCount?: number };
    };
    try {
      datos = JSON.parse(texto);
    } catch {
      throw new ErrorIa("Gemini devolvió algo que no es JSON", "formato");
    }
    const crudo = datos.candidates?.[0]?.content?.parts?.map((p) => p.text ?? "").join("") ?? "";
    let salida;
    try {
      salida = salidaIa.parse(JSON.parse(crudo));
    } catch (err) {
      throw new ErrorIa(`Respuesta de Gemini fuera del esquema: ${(err as Error).message.slice(0, 200)}`, "formato");
    }
    const tokensEntrada = datos.usageMetadata?.promptTokenCount;
    const respuesta = datos.usageMetadata?.candidatesTokenCount;
    const tokensSalida = respuesta === undefined ? undefined : respuesta + (datos.usageMetadata?.thoughtsTokenCount ?? 0);
    const precio = PRECIOS[modelo];
    const costoUsd = precio && tokensEntrada !== undefined && tokensSalida !== undefined
      ? (tokensEntrada * precio[0] + tokensSalida * precio[1]) / 1_000_000
      : undefined;
    return { salida, proveedor: this.nombre, modelo, latenciaMs, tokensEntrada, tokensSalida, costoUsd };
  }

  /** Modelos que rechazaron el ajuste de pensamiento (se pregunta una sola vez por proceso). */
  private sinPensamiento = new Set<string>();

  private async pedir(modelo: string, cuerpo: unknown): Promise<{ res: Response; texto: string }> {
    let res: Response;
    try {
      res = await this.fetchFn(`https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelo)}:generateContent`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-goog-api-key": this.llave },
        body: JSON.stringify(cuerpo),
        signal: AbortSignal.timeout(this.timeoutMs),
      });
    } catch (err) {
      const nombre = (err as Error).name;
      throw new ErrorIa(`Gemini no respondió: ${(err as Error).message}`, nombre === "TimeoutError" || nombre === "AbortError" ? "tiempo" : "red");
    }
    return { res, texto: await res.text() };
  }
}
