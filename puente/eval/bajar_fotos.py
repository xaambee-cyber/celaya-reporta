"""Baja fotos con licencia libre de Wikimedia Commons para medir la IA con imágenes reales.
Guarda eval/fotos/<incidencia>/<n>.jpg y eval/fotos/creditos.json (autor, licencia, liga).
Uso: python -I eval/bajar_fotos.py   (desde puente/)
Después se revisan a mano: una foto mal etiquetada se borra o se mueve antes de medir."""
import json, os, re, time, urllib.error, urllib.parse, urllib.request

UA = "CelayaReportaEval/1.0 (evaluacion de hackathon; sin uso comercial)"
CATEGORIAS = {
    "bache": ["pothole road", "potholes street", "pothole asphalt"],
    "arbol_caido": ["fallen tree road", "fallen tree street storm", "uprooted tree street"],
    "basura_via_publica": ["illegal dumping street", "rubbish dumped pavement", "garbage pile street"],
    "animal_muerto": ["roadkill dog", "roadkill cat road", "dead dog road"],
    "poste_danado": ["damaged street light pole", "knocked down lamp post", "broken lamppost"],
    "graffiti_puente": ["graffiti bridge", "graffiti overpass", "graffiti footbridge"],
    "juegos_danados": ["broken playground", "vandalized playground", "damaged swing playground"],
    "lampara_apagada": ["broken street light", "street lamp broken glass", "streetlight not working"],
    "no_incidencia": ["Celaya Guanajuato", "Mexico street clean", "plaza Guanajuato"],
}
POR_CATEGORIA = 14
dir_base = os.path.join("eval", "fotos")
ruta_creditos = os.path.join(dir_base, "creditos.json")
# Reanudable: conserva lo ya bajado (y revisado a mano) y sigue donde se quedó.
creditos = [c for c in (json.load(open(ruta_creditos, encoding="utf-8")) if os.path.exists(ruta_creditos) else []) if os.path.exists(c["archivo"])]

def api(params):
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)

def bajar(url, archivo, original=None):
    # Las miniaturas que Commons no tiene listas dan 429: se baja el original y se reduce aquí.
    if original and _bajar(original, archivo, intentos=2):
        try:
            from PIL import Image
            im = Image.open(archivo).convert("RGB")
            im.thumbnail((960, 960))
            im.save(archivo, "JPEG", quality=85)
            return True
        except Exception:
            pass
    return _bajar(url, archivo, intentos=3)

def _bajar(url, archivo, intentos=6):
    for intento in range(intentos):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA})
            with urllib.request.urlopen(req, timeout=60) as r, open(archivo, "wb") as f:
                f.write(r.read())
            return True
        except urllib.error.HTTPError as e:
            if e.code != 429:
                return False
            time.sleep(15 * (intento + 1))
    return False

def limpio(html):
    return re.sub(r"<[^>]+>", "", html or "").strip()

for cat, consultas in CATEGORIAS.items():
    carpeta = os.path.join(dir_base, cat)
    os.makedirs(carpeta, exist_ok=True)
    vistos = {c["titulo"] for c in creditos}
    if os.path.exists(os.path.join(carpeta, ".revisada")):
        continue
    n = len([c for c in creditos if c["esperado"] == cat])
    for q in consultas:
        if n >= POR_CATEGORIA:
            break
        j = api({"action": "query", "format": "json", "generator": "search", "gsrsearch": f"filetype:bitmap {q}",
                 "gsrnamespace": 6, "gsrlimit": 30, "prop": "imageinfo", "iiprop": "url|extmetadata|mime|size", "iiurlwidth": 960})
        for p in sorted(j.get("query", {}).get("pages", {}).values(), key=lambda p: p.get("index", 0)):
            if n >= POR_CATEGORIA:
                break
            ii = (p.get("imageinfo") or [{}])[0]
            meta = ii.get("extmetadata", {})
            lic = limpio(meta.get("LicenseShortName", {}).get("value"))
            if ii.get("mime") != "image/jpeg" or p["title"] in vistos:
                continue
            if not re.search(r"CC|Public domain|CC0", lic, re.I) or re.search(r"NC|ND", lic):
                continue
            vistos.add(p["title"])
            k = n + 1
            while os.path.exists(os.path.join(carpeta, f"{k:02d}.jpg")):
                k += 1
            archivo = os.path.join(carpeta, f"{k:02d}.jpg")
            original = ii["url"] if ii.get("size", 9e9) < 6_000_000 else None
            if not bajar(ii["thumburl"], archivo, original):
                continue
            n += 1
            creditos.append({"archivo": archivo.replace("\\", "/"), "esperado": cat, "titulo": p["title"],
                             "autor": limpio(meta.get("Artist", {}).get("value"))[:120], "licencia": lic,
                             "fuente": ii.get("descriptionurl")})
            json.dump(creditos, open(ruta_creditos, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
            time.sleep(3)
    print(cat, n)

json.dump(creditos, open(ruta_creditos, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
