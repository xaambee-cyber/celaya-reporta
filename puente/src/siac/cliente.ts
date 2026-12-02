// Cliente del SIAC con dos transportes:
//  - real: HTTP al WebService.asmx del municipio.
//  - simulado: el mismo XML, respondido en memoria (nunca toca al municipio).
//
// Lo delicado es saber si un error fue ANTES o DESPUÉS de que el SIAC recibiera
// el reporte. Si la conexión ni se abrió, reintentar es seguro. Si ya se mandó y
// se cayó la red, el SIAC pudo haberlo creado: eso es "incierto" y NO se reintenta
// a ciegas (crearía un folio duplicado).
import http from "node:http";
import https from "node:https";
import type { Config } from "../config.js";
import { ErrorRed, ErrorSiac, extraerResultado, leerFolio, tabla } from "./lector.js";
import { leerEstatus, type EstatusLeido } from "./estatus.js";
import { ACCIONES, sobreCatalogo, sobreEstatus, sobreRegistro, type DatosRegistro, type NombreCatalogo } from "./sobres.js";
import { SiacSimulado } from "./simulado.js";

export { ErrorRed, ErrorSiac };

import type { Transporte } from "./simulado.js";
export type { Transporte };

class TransporteHttp implements Transporte {
  constructor(
    private url: string,
    private timeoutMs: number,
  ) {}

  enviar(accion: string, xml: string): Promise<string> {
    const u = new URL(this.url);
    const mod = u.protocol === "https:" ? https : http;
    const cuerpo = Buffer.from(xml, "utf8");
    return new Promise((resolver, rechazar) => {
      let conectado = false;
      const req = mod.request(
        u,
        {
          method: "POST",
          headers: {
            "Content-Type": "text/xml; charset=utf-8",
            SOAPAction: `"${accion}"`,
            "Content-Length": cuerpo.length,
            "User-Agent": "CelayaReporta-Puente/0.1",
          },
          timeout: this.timeoutMs,
        },
        (res) => {
          const trozos: Buffer[] = [];
          let total = 0;
          res.on("data", (t: Buffer) => {
            total += t.length;
            if (total > 6 * 1024 * 1024) req.destroy(new Error("respuesta demasiado grande"));
            else trozos.push(t);
          });
          res.on("end", () => {
            const texto = Buffer.concat(trozos).toString("utf8");
            // Un 500 con <soap:Fault> sí trae información útil: se deja que el lector lo interprete.
            if ((res.statusCode ?? 500) >= 400 && !/Fault/.test(texto)) {
              rechazar(new ErrorSiac(`HTTP ${res.statusCode} del SIAC`, "http", texto.slice(0, 300)));
            } else resolver(texto);
          });
          res.on("error", (e) => rechazar(new ErrorRed(`Se cortó la respuesta del SIAC: ${e.message}`, false)));
        },
      );
      req.on("socket", (s) => {
        // Un socket reusado (keep-alive) ya está conectado: no se le cuelgan más
        // escuchas, que se acumulaban en cada petición (MaxListenersExceededWarning).
        if (!s.connecting) {
          conectado = true;
          return;
        }
        s.once("connect", () => (conectado = true));
      });
      req.on("timeout", () => req.destroy(new Error("tiempo de espera agotado")));
      req.on("error", (e) => rechazar(new ErrorRed(`Red con el SIAC: ${e.message}`, !conectado)));
      req.end(cuerpo);
    });
  }
}

export interface Area {
  claveArea: number;
  nombre: string;
}
export interface ServicioCrudo {
  claveServicio: number;
  servicio: string;
  descripcion: string;
  tiempoRespuesta: string | null;
  Direccion: string;
  Departamento: string;
}
export interface ColoniaCruda {
  claveColonia: number;
  Colonia: string;
}

export class ClienteSiac {
  readonly simulado: SiacSimulado | null;
  private transporte: Transporte;
  private transporteCatalogos: Transporte;

  constructor(cfg: Pick<Config, "SIAC_MODO" | "SIAC_URL" | "SIAC_TIMEOUT_MS" | "CATALOGOS_DIR"> & { SIAC_URL_CATALOGOS?: string }, transporte?: Transporte) {
    if (transporte) {
      this.simulado = null;
      this.transporte = transporte;
      this.transporteCatalogos = transporte;
    } else if (cfg.SIAC_MODO === "simulado") {
      this.simulado = new SiacSimulado(cfg.CATALOGOS_DIR);
      this.transporte = this.simulado;
      this.transporteCatalogos = this.simulado;
    } else {
      this.simulado = null;
      this.transporte = new TransporteHttp(cfg.SIAC_URL, cfg.SIAC_TIMEOUT_MS);
      this.transporteCatalogos = cfg.SIAC_URL_CATALOGOS ? new TransporteHttp(cfg.SIAC_URL_CATALOGOS, cfg.SIAC_TIMEOUT_MS) : this.transporte;
    }
  }

  private async llamar(accion: string, operacion: string, xml: string): Promise<unknown> {
    // Los catálogos pueden leerse de otro servicio; registrar y consultar estatus, siempre del principal.
    const t = accion === ACCIONES.catalogo ? this.transporteCatalogos : this.transporte;
    const respuesta = await t.enviar(accion, xml);
    return extraerResultado(respuesta, operacion);
  }

  async areas(): Promise<Area[]> {
    const j = await this.llamar(ACCIONES.catalogo, "ConsultaCatalogosSIAC", sobreCatalogo("catalogoAreas"));
    return tabla(j) as unknown as Area[];
  }

  async servicios(claveArea: number): Promise<ServicioCrudo[]> {
    try {
      const j = await this.llamar(ACCIONES.catalogo, "ConsultaCatalogosSIAC", sobreCatalogo("catalogoServiciosxArea", String(claveArea)));
      return tabla(j) as unknown as ServicioCrudo[];
    } catch (e) {
      if (e instanceof ErrorSiac && e.tipo === "vacio") return [];
      throw e;
    }
  }

  async colonias(): Promise<ColoniaCruda[]> {
    const j = await this.llamar(ACCIONES.catalogo, "ConsultaCatalogosSIAC", sobreCatalogo("catalogoColonias"));
    return tabla(j) as unknown as ColoniaCruda[];
  }

  async catalogo(nombre: NombreCatalogo, area = ""): Promise<unknown> {
    return this.llamar(ACCIONES.catalogo, "ConsultaCatalogosSIAC", sobreCatalogo(nombre, area));
  }

  /** Registra y devuelve el folio (Column1). */
  async registrar(d: DatosRegistro): Promise<string> {
    const j = await this.llamar(ACCIONES.registro, "RegistraReporteSIAC", sobreRegistro(d));
    return leerFolio(j);
  }

  async estatus(folio: string): Promise<EstatusLeido | null> {
    try {
      const j = await this.llamar(ACCIONES.estatus, "ConsultaEstatusReporteSIAC", sobreEstatus(folio));
      return leerEstatus(j);
    } catch (e) {
      if (e instanceof ErrorSiac && e.tipo === "vacio") return null;
      throw e;
    }
  }
}
