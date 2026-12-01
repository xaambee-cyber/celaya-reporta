"""Genera los SVG del logo oficial para el centro de mando (puente/publico/centro/) a partir de
los mismos trazos que usan las apps (android/.../ui/intro/LogoCelaya.kt).

Uso (desde la raíz del repo):  python -I puente/scripts/generar_logo_web.py
"""
import re

KT = "android/app/src/main/java/mx/celayareporta/app/ui/intro/LogoCelaya.kt"
HEX = {"Guinda": "#A02241", "Dorado": "#C69D57", "Verde": "#007435"}
CLASE = {"AVE": "ave", "SIMBOLO": "simbolo", "RAMA": "rama", "TEXTO_CELAYA": "texto", "LEMA": "lema", "GOBIERNO": "gobierno"}
piezas = re.findall(r'Pieza\(Rol\.(\w+), ColoresLogo\.(\w+), "([^"]+)"\)', open(KT, encoding="utf-8").read())

def svg(filtro, vb, claro):
    out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" role="img" aria-label="Gobierno Municipal de Celaya">']
    for rol, color, d in piezas:
        if not filtro(rol):
            continue
        relleno = HEX[color]
        # Sobre fondo oscuro el texto guinda no se lee: va en crema.
        if claro and color == "Guinda" and rol in ("TEXTO_CELAYA", "LEMA", "GOBIERNO"):
            relleno = "#F5EDE3"
        out.append(f'<path class="{CLASE[rol]}" fill="{relleno}" d="{d}"/>')
    out.append("</svg>")
    return "".join(out)

open("puente/publico/centro/logo.svg", "w", encoding="utf-8").write(svg(lambda r: True, "0 0 789.6 235.2", True))
open("puente/publico/centro/simbolo.svg", "w", encoding="utf-8").write(svg(lambda r: r in ("AVE", "SIMBOLO", "RAMA"), "0 0 320 235.2", False))
print(len(piezas), "piezas")
