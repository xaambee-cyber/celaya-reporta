// Adaptador de Gemini (API REST generateContent). Usa salida JSON con esquema:
// el modelo SOLO puede responder valores de la taxonomía.
// Se usa la versión de PAGO: en la gratuita Google usa el contenido para mejorar
// sus productos, y aquí viajan fotos de la calle de ciudadanos.
import { esquemaGemini, salidaIa } from "./esquema.js";
import { INSTRUCCIONES, partesVariables } from "./instrucciones.js";
import { ErrorIa, type EntradaIa, type ProveedorIa, type RespuestaIa } from "./proveedor.js";

/** USD por millón de tokens (entrada, salida). Revisar en la página de precios. */
const PRECIOS: Record<string, [number, number]> = {
  "gemini-2.5-flash-lite": [0.1, 0.4],
  "gemini-3.1-flash-lite": [0.25, 1.5],
  "gemini-2.5-flash": [0.3, 2.5],
  "gemini-3-flash-preview": [0.5, 3.0],
};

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

    const generationConfig: Record<string, unknown> = {
      responseMimeType: "application/json",
      responseSchema: esquemaGemini,
      temperature: 0.1,
      maxOutputTokens: 700,
    };
    // En la familia 2.5 el "pensamiento" agrega latencia y costo que aquí no hace falta.
    if (modelo.startsWith("gemini-2.5")) generationConfig.thinkingConfig = { thinkingBudget: 0 };

    const cuerpo = {
      systemInstruction: { parts: [{ text: INSTRUCCIONES }] },
      contents: [{ role: "user", parts: partes }],
      generationConfig,
    };

    const t0 = Date.now();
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
    const latenciaMs = Date.now() - t0;
    const texto = await res.text();
    if (!res.ok) {
      const causa = res.status === 429 ? "cuota" : res.status === 401 || res.status === 403 ? "credencial" : "otro";
      throw new ErrorIa(`Gemini HTTP ${res.status}: ${texto.slice(0, 200)}`, causa);
    }
    let datos: {
      candidates?: { content?: { parts?: { text?: string }[] }; finishReason?: string }[];
      usageMetadata?: { promptTokenCount?: number; candidatesTokenCount?: number };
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
    const tokensSalida = datos.usageMetadata?.candidatesTokenCount;
    const precio = PRECIOS[modelo];
    const costoUsd = precio && tokensEntrada !== undefined && tokensSalida !== undefined
      ? (tokensEntrada * precio[0] + tokensSalida * precio[1]) / 1_000_000
      : undefined;
    return { salida, proveedor: this.nombre, modelo, latenciaMs, tokensEntrada, tokensSalida, costoUsd };
  }
}
