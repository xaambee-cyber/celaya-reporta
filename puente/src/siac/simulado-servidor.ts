// Levanta el SIAC simulado como servidor SOAP en el puerto 9095, para probar
// el transporte HTTP real sin tocar al municipio:
//   npm run siac-simulado   →   SIAC_MODO=real SIAC_URL=http://localhost:9095/WebService.asmx
import http from "node:http";
import { SiacSimulado } from "./simulado.js";

const sim = new SiacSimulado(process.env.CATALOGOS_DIR ?? "./datos/siac-catalogos");
const puerto = Number(process.env.PUERTO_SIAC ?? 9095);

http
  .createServer((req, res) => {
    if (req.method !== "POST") {
      res.writeHead(405).end();
      return;
    }
    const trozos: Buffer[] = [];
    req.on("data", (t: Buffer) => trozos.push(t));
    req.on("end", async () => {
      const accion = String(req.headers["soapaction"] ?? "").replace(/"/g, "");
      try {
        const xml = await sim.enviar(accion, Buffer.concat(trozos).toString("utf8"));
        res.writeHead(200, { "Content-Type": "text/xml; charset=utf-8" }).end(xml);
      } catch (e) {
        res.writeHead(500, { "Content-Type": "text/xml; charset=utf-8" }).end(
          `<?xml version="1.0"?><soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body><soap:Fault><faultcode>soap:Server</faultcode><faultstring>${String((e as Error).message)}</faultstring></soap:Fault></soap:Body></soap:Envelope>`,
        );
      }
    });
  })
  .listen(puerto, () => console.log(`SIAC simulado escuchando en http://localhost:${puerto}/WebService.asmx`));
