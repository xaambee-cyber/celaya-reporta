"""Regenera ios/CelayaReporta/UI/Logo/LogoCelaya.swift y ios/scripts/icono.svg a partir de los
trazos oficiales que usa la app de Android (android/.../ui/intro/LogoCelaya.kt), para que las dos
apps dibujen exactamente el mismo logo.

Uso (desde la raíz del repo):  python -I ios/scripts/generar_logo.py
"""
import re

KT = "android/app/src/main/java/mx/celayareporta/app/ui/intro/LogoCelaya.kt"
SWIFT = "ios/CelayaReporta/UI/Logo/LogoCelaya.swift"
SVG = "ios/scripts/icono.svg"

ROL = {"AVE": "ave", "SIMBOLO": "simbolo", "RAMA": "rama", "TEXTO_CELAYA": "textoCelaya", "LEMA": "lema", "GOBIERNO": "gobierno"}
COLOR = {"Guinda": "guinda", "Dorado": "dorado", "Verde": "verde"}
HEX = {"Guinda": "#A02241", "Dorado": "#C69D57", "Verde": "#007435"}

piezas = re.findall(r'Pieza\(Rol\.(\w+), ColoresLogo\.(\w+), "([^"]+)"\)', open(KT, encoding="utf-8").read())

swift = '''// GENERADO a partir del logo oficial "Gobierno Municipal de Celaya 2024-2027 · Es la esperanza"
// publicado en la página oficial del Hackathon Celaya Innova 2026
// (td.celaya.biz:8018/hackathon2026/assets/img/logo-celaya.svg). Mismos trazos y colores que la app
// de Android (ios/scripts/generar_logo.py). Su uso en la app final queda sujeto a autorización del municipio.
import SwiftUI

enum ColorLogo {
    static let guinda = Color(red: 0xA0 / 255, green: 0x22 / 255, blue: 0x41 / 255)
    static let dorado = Color(red: 0xC6 / 255, green: 0x9D / 255, blue: 0x57 / 255)
    static let verde = Color(red: 0x00 / 255, green: 0x74 / 255, blue: 0x35 / 255)
}

/// Para animar el logo por partes.
enum RolPieza { case ave, simbolo, rama, textoCelaya, lema, gobierno }

struct PiezaLogo {
    let rol: RolPieza
    let color: Color
    let trazo: String
}

enum LogoCelaya {
    /// viewBox del SVG oficial.
    static let ancho: CGFloat = 789.6
    static let alto: CGFloat = 235.2
    /// Solo el símbolo (ave, C y rama), sin texto: x 0–320.
    static let anchoSimbolo: CGFloat = 320

    static let piezas: [PiezaLogo] = [
'''
for r, c, t in piezas:
    swift += f'        PiezaLogo(rol: .{ROL[r]}, color: ColorLogo.{COLOR[c]}, trazo: "{t}"),\n'
swift += "    ]\n}\n"
open(SWIFT, "w", encoding="utf-8", newline="\n").write(swift)

# Ícono: el símbolo oficial (ave, C y rama) sobre blanco, centrado.
trazos = "".join(f'<path fill="{HEX[c]}" d="{t}"/>' for r, c, t in piezas if r in ("AVE", "SIMBOLO", "RAMA"))
svg = (
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="-60 -102.4 440 440" width="1024" height="1024">'
    f'<rect x="-60" y="-102.4" width="440" height="440" fill="#ffffff"/>{trazos}</svg>'
)
open(SVG, "w", encoding="utf-8").write(svg)
print(f"{len(piezas)} piezas")
