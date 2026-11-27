"""Genera res/raw/centro_celaya.txt: las calles del centro de Celaya como un trazo SVG
compacto (fondo de "Mis reportes" y "Cerca de ti"). Fuente: puente/datos/osm-celaya.json
(© colaboradores de OpenStreetMap, ODbL).

Uso:  python -I android/scripts/generar_mapa_centro.py <osm-celaya.json> <salida.txt>
"""
import json, math, sys

CENTRO = (20.5222, -100.8122)          # Jardín Principal
ANCHO_KM, ALTO_KM = 2.4, 4.2           # vertical, como el teléfono
W, H = 1000, 1750                      # unidades de salida
TOL = 2.2                              # simplificación (unidades)

lat0, lng0 = CENTRO
km_lat = 110.574
km_lng = 111.320 * math.cos(math.radians(lat0))

def a_xy(lat, lng):
    x = ((lng - lng0) * km_lng / ANCHO_KM + 0.5) * W
    y = (0.5 - (lat - lat0) * km_lat / ALTO_KM) * H
    return x, y

def dentro(p, m=40):
    return -m <= p[0] <= W + m and -m <= p[1] <= H + m

def dp(pts, tol):
    if len(pts) < 3:
        return pts
    (x1, y1), (x2, y2) = pts[0], pts[-1]
    dx, dy = x2 - x1, y2 - y1
    largo = math.hypot(dx, dy) or 1e-9
    peor, i_peor = 0.0, 0
    for i in range(1, len(pts) - 1):
        x, y = pts[i]
        d = abs(dy * x - dx * y + x2 * y1 - y2 * x1) / largo
        if d > peor:
            peor, i_peor = d, i
    if peor <= tol:
        return [pts[0], pts[-1]]
    return dp(pts[: i_peor + 1], tol)[:-1] + dp(pts[i_peor:], tol)

datos = json.load(open(sys.argv[1], encoding="utf-8"))
trazos = []
for calle in datos["calles"]:
    p = calle["p"]
    pts = [a_xy(p[i], p[i + 1]) for i in range(0, len(p), 2)]
    tramo = []
    for q in pts:
        if dentro(q):
            tramo.append(q)
        else:
            if len(tramo) >= 2:
                trazos.append(tramo)
            tramo = []
    if len(tramo) >= 2:
        trazos.append(tramo)

partes = []
for t in trazos:
    s = dp(t, TOL)
    partes.append("M" + " ".join(f"{round(x)} {round(y)}" for x, y in s[:1]) + "L" + " ".join(f"{round(x)} {round(y)}" for x, y in s[1:]))
texto = "".join(partes)
open(sys.argv[2], "w", encoding="ascii").write(texto)
print(f"{len(trazos)} trazos, {len(texto) / 1024:.1f} KB")
