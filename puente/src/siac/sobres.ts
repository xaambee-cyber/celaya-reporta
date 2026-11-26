// Arma los sobres SOAP del SIAC. TODO texto del vecino pasa por escaparXml:
// nunca se concatena crudo dentro del XML.
export const NS = "http://siacApp.gob/";

export function escaparXml(s: string): string {
  return s
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&apos;");
}

function sobre(cuerpo: string): string {
  return (
    '<?xml version="1.0" encoding="utf-8"?>' +
    '<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">' +
    `<soap:Body>${cuerpo}</soap:Body></soap:Envelope>`
  );
}

function campos(obj: Record<string, string>): string {
  return Object.entries(obj)
    .map(([k, v]) => `<${k}>${escaparXml(v)}</${k}>`)
    .join("");
}

export type NombreCatalogo = "catalogoAreas" | "catalogoServiciosxArea" | "catalogoColonias";

export function sobreCatalogo(nombre: NombreCatalogo, claveArea = ""): string {
  // Ojo: el WSDL del municipio escribe el parámetro "calveArea" (sic). Se respeta tal cual.
  return sobre(`<ConsultaCatalogosSIAC xmlns="${NS}">${campos({ nombreCatalogo: nombre, calveArea: claveArea })}</ConsultaCatalogosSIAC>`);
}

export interface DatosRegistro {
  claveServicio: string;
  claveColonia: string;
  calle: string;
  numero: string;
  entrecalle1: string;
  entrecalle2: string;
  peticion: string;
  nombreSolicitante: string;
  domicilioSolicitante: string;
  telefono: string;
  mail: string;
}

export function sobreRegistro(d: DatosRegistro): string {
  // El orden importa: es el de la secuencia del WSDL.
  const orden: (keyof DatosRegistro)[] = [
    "claveServicio", "claveColonia", "calle", "numero", "entrecalle1", "entrecalle2",
    "peticion", "nombreSolicitante", "domicilioSolicitante", "telefono", "mail",
  ];
  const ordenado = Object.fromEntries(orden.map((k) => [k, d[k] ?? ""]));
  return sobre(`<RegistraReporteSIAC xmlns="${NS}">${campos(ordenado)}</RegistraReporteSIAC>`);
}

export function sobreEstatus(folio: string): string {
  return sobre(`<ConsultaEstatusReporteSIAC xmlns="${NS}">${campos({ Column1: folio })}</ConsultaEstatusReporteSIAC>`);
}

export const ACCIONES = {
  catalogo: `${NS}ConsultaCatalogosSIAC`,
  registro: `${NS}RegistraReporteSIAC`,
  estatus: `${NS}ConsultaEstatusReporteSIAC`,
} as const;
