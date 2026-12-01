import { describe, expect, it } from "vitest";
import { escaparXml, sobreRegistro } from "../src/siac/sobres.js";
import { extraerResultado, leerFolio, ErrorSiac } from "../src/siac/lector.js";
import { leerEstatus, proximaConsulta } from "../src/siac/estatus.js";
import { limpiarCatalogos, limpiarTiempo, nombreArea } from "../src/siac/catalogos.js";
import { SiacSimulado } from "../src/siac/simulado.js";
import { ClienteSiac } from "../src/siac/cliente.js";

describe("sobres SOAP", () => {
  it("escapa todo lo que escribe el vecino", () => {
    expect(escaparXml(`<b>"x" & 'y'</b>`)).toBe("&lt;b&gt;&quot;x&quot; &amp; &apos;y&apos;&lt;/b&gt;");
    const xml = sobreRegistro({ claveServicio: "57", claveColonia: "47", calle: "A</calle><x>", numero: "0", entrecalle1: "", entrecalle2: "", peticion: "]]>", nombreSolicitante: "", domicilioSolicitante: "", telefono: "", mail: "" });
    expect(xml).not.toContain("</calle><x>");
    expect(xml.indexOf("<claveServicio>")).toBeLessThan(xml.indexOf("<mail>"));
  });
});

describe("lector de respuestas", () => {
  const envolver = (op: string, json: string) => `<soap:Envelope><soap:Body><${op}Response><${op}Result>${json}</${op}Result></${op}Response></soap:Body></soap:Envelope>`;

  it("saca el JSON que viene como texto dentro del XML", () => {
    const j = extraerResultado(envolver("RegistraReporteSIAC", "{&quot;Table&quot;:[{&quot;Column1&quot;:49294}]}"), "RegistraReporteSIAC");
    expect(leerFolio(j)).toBe("49294");
  });

  it("rechaza DTD (sin ataques XXE)", () => {
    expect(() => extraerResultado(`<!DOCTYPE x [<!ENTITY a SYSTEM "file:///etc/passwd">]>` + envolver("X", "{}"), "X")).toThrow(ErrorSiac);
  });

  it("interpreta un SOAP Fault", () => {
    try {
      extraerResultado("<soap:Fault><faultcode>x</faultcode><faultstring>Server was unable</faultstring></soap:Fault>", "X");
      throw new Error("no lanzó");
    } catch (e) {
      expect((e as ErrorSiac).tipo).toBe("fault");
    }
  });

  it("toma la fila más reciente del historial y junta observaciones", () => {
    const e = leerEstatus({
      Table: [
        { claveReporte: 1, estatus: 2, estatus1: "EN PROCESO", Observaciones: "CUADRILLA", fechaModificacion: "2026-11-20T10:00:00" },
        { claveReporte: 1, estatus: 3, estatus1: "TERMINADO", Observaciones: "LISTO YA QUEDO !!!", fechaModificacion: "2026-11-21T10:00:00" },
        { claveReporte: 1, estatus: 3, estatus1: "TERMINADO", Observaciones: "", fechaModificacion: "2026-11-21T10:00:00" },
      ],
    });
    expect(e?.estatus).toBe(3);
    expect(e?.texto).toBe("Resuelto");
    expect(e?.observaciones).toEqual(["CUADRILLA", "LISTO YA QUEDO !!!"]);
    expect(e?.fechaModificacion).toBe("2026-11-21T10:00:00-06:00");
  });

  it("deja de preguntar por reportes cerrados", () => {
    expect(proximaConsulta(3, new Date())).toBeNull();
    expect(proximaConsulta(1, new Date())).toBeInstanceOf(Date);
  });
});

describe("limpieza de catálogos (datos sucios reales del SIAC de pruebas)", () => {
  it("limpia tiempos", () => {
    expect(limpiarTiempo("5    ")).toBe(5);
    expect(limpiarTiempo("10 DÍ")).toBe(10);
    expect(limpiarTiempo(null)).toBeNull();
    expect(limpiarTiempo("     ")).toBeNull();
  });

  it("pone nombres legibles", () => {
    expect(nombreArea("ReportedeAlumbradoPublico")).toBe("Alumbrado Público");
    expect(nombreArea("Reporte de Transito y Policia Vial")).toBe("Tránsito y Policía Vial");
    expect(nombreArea("ReportedeParquesyJardines")).toBe("Parques y Jardines");
    // Un área nueva que no conocemos se sigue separando por mayúsculas.
    expect(nombreArea("ReportedeMovilidadUrbana")).toBe("Movilidad Urbana");
  });

  it("une la clave 105 repetida, quita servicios duplicados y la colonia 'SELECCIONE', sin perder colonias", () => {
    const c = limpiarCatalogos(
      [{ claveArea: 105, nombre: "ReportedeEcologia" }, { claveArea: 105, nombre: "ReportedeParquesyJardines" }],
      new Map([[105, [149, 150].map((k) => ({ claveServicio: k, servicio: "RETIRO DE ENJAMBRES DE ABEJAS ", descripcion: "RETIRO DE ENJAMBRE DE ABEJAS EN VIALIDAD PUBLICA ", tiempoRespuesta: "10 DÍ", Direccion: "", Departamento: "" }))]]),
      [{ claveColonia: 1, Colonia: " SELECCIONE UNA COLONIA" }, { claveColonia: 3, Colonia: "ALAMEDA" }, { claveColonia: 99, Colonia: "Alameda" }],
    );
    expect(c.areas).toHaveLength(1);
    expect(c.areas[0]!.nombreLimpio).toBe("Ecología / Parques y Jardines");
    expect(c.servicios).toHaveLength(1);
    expect(c.servicios[0]!.tiempoDias).toBe(10);
    expect(c.colonias.map((x) => x.clave).sort()).toEqual([3, 99]);
    expect(c.colonias.map((x) => x.nombre)).toContain("ALAMEDA (clave 3)");
  });
});

describe("cliente con el SIAC simulado", () => {
  it("descarga catálogos reales, registra y sigue un folio", async () => {
    const siac = new ClienteSiac({ SIAC_MODO: "simulado", SIAC_URL: "http://x", SIAC_TIMEOUT_MS: 1000, CATALOGOS_DIR: "./datos/siac-catalogos" });
    const areas = await siac.areas();
    expect(areas.length).toBe(24);
    expect((await siac.servicios(109)).length).toBe(38);
    expect((await siac.colonias()).length).toBe(424);
    const folio = await siac.registrar({ claveServicio: "15", claveColonia: "3", calle: "X", numero: "S/N", entrecalle1: "", entrecalle2: "", peticion: "prueba", nombreSolicitante: "", domicilioSolicitante: "", telefono: "", mail: "" });
    expect(Number(folio)).toBeGreaterThan(90000);
    (siac.simulado as SiacSimulado).avance = { enProceso: 0, terminado: 0 };
    const e = await siac.estatus(folio);
    expect(e?.estatus).toBe(3);
  });
});
