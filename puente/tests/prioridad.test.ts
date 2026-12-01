import { describe, expect, it } from "vitest";
import { calcularPrioridad, diasHabilesEntre, esAvenida } from "../src/centro/prioridad.js";
import { nombrePropio, sesionValida, crearSesion } from "../src/http/centro.js";

const lunes = new Date("2026-11-30T16:00:00Z"); // lunes 10:00 en Celaya

describe("fila de atención (reglas fijas, sin IA)", () => {
  it("cuenta solo días hábiles", () => {
    expect(diasHabilesEntre(lunes, new Date("2026-12-07T16:00:00Z"))).toBe(5); // lunes → lunes
    expect(diasHabilesEntre(new Date("2026-12-04T16:00:00Z"), new Date("2026-12-07T16:00:00Z"))).toBe(1); // viernes → lunes
  });

  it("un problema que se atiende en 1 día, con vecinos y vencido, va hasta arriba y explica por qué", () => {
    const p = calcularPrioridad(
      { plazoDias: 1, urgenciaBase: "alta", vecinos: 4, cercanosMismoTipo: 1, calle: "Avenida Irrigación", creado: lunes, estatus: 1 },
      new Date("2026-12-03T16:00:00Z"),
    );
    expect(p.vencido).toBe(true);
    expect(p.nivel).toBe("critica");
    expect(p.factores.map((f) => f.texto).join(" | ")).toMatch(/4 vecinos.*Vencido.*avenida/);
  });

  it("lo resuelto sale de la fila", () => {
    const p = calcularPrioridad({ plazoDias: 5, urgenciaBase: "media", vecinos: 1, cercanosMismoTipo: 0, calle: "Hidalgo", creado: lunes, estatus: 3 }, lunes);
    expect(p.abierto).toBe(false);
    expect(p.puntaje).toBe(0);
  });

  it("reconoce avenidas por el nombre", () => {
    expect(esAvenida("Boulevard Constituyentes")).toBe(true);
    expect(esAvenida("Av. Tecnológico")).toBe(true);
    expect(esAvenida("Calle Hidalgo")).toBe(false);
  });
});

describe("centro de mando", () => {
  it("colonias en mayúsculas se ven con nombre propio", () => {
    expect(nombrePropio("LOS PORTONES DE LA ALAMEDA")).toBe("Los Portones de la Alameda");
    expect(nombrePropio("Zona Centro")).toBe("Zona Centro");
  });

  it("la sesión firmada caduca y no se puede alterar", () => {
    const s = Buffer.from("secreto-de-prueba-de-32-caracteres!!");
    const v = crearSesion(s, 0);
    expect(sesionValida(s, v, 1000)).toBe(true);
    expect(sesionValida(s, v, 13 * 3_600_000)).toBe(false);
    expect(sesionValida(s, v.replace(/.$/, "x"), 1000)).toBe(false);
    expect(sesionValida(Buffer.from("otro"), v, 1000)).toBe(false);
  });
});
