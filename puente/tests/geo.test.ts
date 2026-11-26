import { describe, expect, it } from "vitest";
import { Mapa, ubicar } from "../src/geo/mapa.js";
import { normalizarNombre, parecido, telefono10 } from "../src/util/texto.js";

// Una cuadrícula inventada: la calle "Juárez" corre de oeste a este y la cruzan
// "Hidalgo" (al oeste) y "Morelos" (al este).
const mapa = new Mapa({
  calles: [
    { n: "Juárez", p: [20.52, -100.82, 20.52, -100.81, 20.52, -100.8] },
    { n: "Hidalgo", p: [20.51, -100.815, 20.53, -100.815] },
    { n: "Morelos", p: [20.51, -100.805, 20.53, -100.805] },
  ],
  cruces: [
    { a: "Juárez", b: "Hidalgo", lat: 20.52, lng: -100.815 },
    { a: "Juárez", b: "Morelos", lat: 20.52, lng: -100.805 },
  ],
  lugares: [{ n: "Zona Centro", lat: 20.5205, lng: -100.81, tipo: "neighbourhood" }],
});

describe("ubicación sin teclear", () => {
  it("encuentra la calle y los dos cruces", () => {
    const u = ubicar(mapa, 20.5202, -100.81, [{ clave: 2, nombre: "ZONA CENTRO", lat: null, lng: null }]);
    expect(u.calle).toBe("Juárez");
    expect(new Set([u.entre1, u.entre2])).toEqual(new Set(["Hidalgo", "Morelos"]));
    expect(u.colonias[0]?.clave).toBe(2);
  });

  it("sin calle cerca no inventa", () => {
    expect(ubicar(mapa, 20.6, -100.9, []).calle).toBeNull();
  });

  it("busca calles por nombre (modo 'ya no estoy ahí')", () => {
    expect(mapa.buscar("juarez", [])[0]?.nombre).toBe("Juárez");
  });

  it("con los datos reales de Celaya resuelve el centro", () => {
    const real = Mapa.cargar("./datos/osm-celaya.json");
    if (!real) return; // sin descarga de OSM la prueba no aplica
    const u = ubicar(real, 20.5222, -100.8122, []);
    expect(u.calle).toBeTruthy();
    expect(u.distanciaCalleM).toBeLessThan(90);
  });
});

describe("texto", () => {
  it("normaliza nombres de colonias", () => {
    expect(normalizarNombre("FRACC. El Vergel")).toBe("EL VERGEL");
    expect(parecido("Fraccionamiento Las Insurgentes", "LAS INSURGENTES")).toBe(1);
  });
  it("teléfono a 10 dígitos", () => {
    expect(telefono10("+52 1 461 123 4567")).toBe("4611234567");
    expect(telefono10("123")).toBe("");
  });
});
