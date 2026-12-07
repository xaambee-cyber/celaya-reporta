"""Graba las pantallas del video demostrativo en un emulador de Android (GitHub Actions).

La app de DEPURACIÓN se maneja por adb, tocando los botones por su texto (uiautomator),
con los toques visibles. Cada toma es una grabación de pantalla nativa (screenrecord).
La foto de la escena 3 se copia como `grabacion.jpg` (ver ui/reportar/Grabacion.kt):
el emulador no tiene cámara. Todo lo demás es real: privacidad, IA, GPS y el folio del
SIAC (el servidor marca estos envíos como "PRUEBA TECNICA - NO ATENDER").

Uso: python3 scripts/grabacion/android.py <apk> <foto.jpg> <salida/> [tomas...]
"""
import os, re, subprocess, sys, time, threading
import xml.etree.ElementTree as ET

PKG = "mx.celayareporta.app"
APK, FOTO, OUT = sys.argv[1], sys.argv[2], sys.argv[3]
TOMAS = sys.argv[4:] or ["foto", "accesible", "seguimiento"]
os.makedirs(OUT, exist_ok=True)
# Calle Hidalgo, centro de Celaya (lat, lng)
GPS = (float(os.environ.get("GPS_LAT", "20.52210")), float(os.environ.get("GPS_LNG", "-100.81420")))
paso_n = 0


def sh(*a, check=False, timeout=60):
    r = subprocess.run(["adb", *a], capture_output=True, text=True, timeout=timeout)
    if check and r.returncode:
        raise RuntimeError(r.stderr)
    return r.stdout


def log(m):
    print(f"[{time.strftime('%H:%M:%S')}] {m}", flush=True)


def captura(nombre):
    global paso_n
    paso_n += 1
    p = f"{OUT}/pasos/{paso_n:03d}_{nombre}"
    os.makedirs(f"{OUT}/pasos", exist_ok=True)
    subprocess.run(f"adb exec-out screencap -p > '{p}.png'", shell=True)
    open(f"{p}.xml", "w").write(sh("exec-out", "uiautomator", "dump", "/dev/tty").replace("UI hierchary dumped to: /dev/tty", ""))


def nodos():
    x = sh("exec-out", "uiautomator", "dump", "/dev/tty").replace("UI hierchary dumped to: /dev/tty", "")
    try:
        raiz = ET.fromstring(x)
    except ET.ParseError:
        return []
    out = []
    for n in raiz.iter("node"):
        b = re.findall(r"\d+", n.get("bounds", ""))
        if len(b) != 4:
            continue
        x0, y0, x1, y1 = map(int, b)
        out.append({"t": n.get("text", ""), "d": n.get("content-desc", ""), "c": n.get("clickable") == "true",
                    "x": (x0 + x1) // 2, "y": (y0 + y1) // 2, "b": (x0, y0, x1, y1)})
    # el emulador sin GPU a veces congela el launcher y Android tapa todo con "isn't responding":
    # se contesta "Wait" y quien llamó vuelve a intentar con la pantalla limpia
    if any("isn't responding" in n["t"] or "no responde" in n["t"] for n in out):
        esperar_n = next((n for n in out if n["t"] in ("Wait", "Esperar")), None)
        if esperar_n:
            log("diálogo de ANR: toco Wait")
            sh("shell", "input", "tap", str(esperar_n["x"]), str(esperar_n["y"]))
            time.sleep(1.0)
        return []
    return out


def buscar(texto, exacto=False):
    for n in nodos():
        for v in (n["t"], n["d"]):
            if v and ((v == texto) if exacto else (texto.lower() in v.lower())):
                return n
    return None


def esperar(texto, t=20, exacto=False):
    fin = time.time() + t
    while time.time() < fin:
        n = buscar(texto, exacto)
        if n:
            return n
        time.sleep(0.4)
    captura("no_encontre_" + re.sub(r"\W+", "_", texto)[:30])
    raise RuntimeError(f"no apareció: {texto}")


def tocar(texto, t=20, exacto=False, antes=0.5):
    n = buscar_o_xy(texto, t) if texto in XY else esperar(texto, t, exacto)
    time.sleep(antes)
    log(f"toco «{texto}» en {n['x']},{n['y']}")
    # un toque con duración, para que el indicador de toques se vea
    sh("shell", "input", "swipe", str(n["x"]), str(n["y"]), str(n["x"]), str(n["y"]), "90")
    return n


def tocar_xy(x, y):
    sh("shell", "input", "swipe", str(x), str(y), str(x), str(y), "90")


def deslizar(y0, y1, ms=900, x=540):
    sh("shell", "input", "swipe", str(x), str(y0), str(x), str(y1), str(ms))


def escribir(texto, pausa=0.07):
    # letra por letra, como escribe una persona (input text no admite acentos: el texto no los lleva)
    for ch in texto:
        sh("shell", "input", "text", "%s" if ch == " " else ch)
        time.sleep(pausa)


class Grabacion:
    def __init__(self, nombre):
        self.nombre = nombre

    def __enter__(self):
        sh("shell", "rm", "-f", f"/sdcard/{self.nombre}.mp4")
        self.p = subprocess.Popen(["adb", "shell", "screenrecord", "--bit-rate", "24000000", "--time-limit", "180",
                                   f"/sdcard/{self.nombre}.mp4"])
        time.sleep(1.2)
        log(f"grabando {self.nombre}")
        return self

    def __exit__(self, *e):
        time.sleep(0.8)
        sh("shell", "pkill", "-INT", "screenrecord")
        try:
            self.p.wait(15)
        except subprocess.TimeoutExpired:
            self.p.kill()
        time.sleep(2)
        sh("pull", f"/sdcard/{self.nombre}.mp4", f"{OUT}/{self.nombre}.mp4", timeout=120)
        log(f"listo {self.nombre}.mp4")
        return False


def abrir_app(limpia=False):
    sh("shell", "am", "force-stop", PKG)
    if limpia:
        sh("shell", "pm", "clear", PKG)
        permisos()
    sh("shell", "am", "start", "-n", f"{PKG}/.MainActivity")


def permisos():
    for p in ["CAMERA", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "RECORD_AUDIO", "POST_NOTIFICATIONS"]:
        sh("shell", "pm", "grant", PKG, f"android.permission.{p}")


def gps():
    sh("emu", "geo", "fix", str(GPS[1]), str(GPS[0]))


# Pantallas con animación infinita (bienvenida, inicio) a veces no dejan volcar la jerarquía
# ("null root node"): ahí se toca por coordenadas fijas del Pixel 7 (1080 × 2400), medidas en capturas.
XY = {
    "Saltar": (960, 210),             # bienvenida, arriba a la derecha
    "Reportar con foto": (585, 1260),  # tarjeta principal del inicio
    "Escribir o dictar": (585, 1437),  # debajo, 67 dp más abajo
    "Ajustes y accesibilidad": (996, 231),  # engrane arriba a la derecha
}


def buscar_o_xy(texto, t=20):
    """Busca por texto; si la jerarquía no se deja leer en todo ese tiempo, regresa la coordenada fija."""
    fin = time.time() + t
    vacios = 0
    while time.time() < fin:
        ns = nodos()
        if not ns:
            vacios += 1
        for n in ns:
            for v in (n["t"], n["d"]):
                if v and texto.lower() in v.lower():
                    return n
        if vacios >= 6 and texto in XY:
            x, y = XY[texto]
            log(f"sin jerarquía: «{texto}» por coordenada {x},{y}")
            return {"x": x, "y": y, "t": texto, "d": ""}
        time.sleep(0.4)
    captura("no_encontre_" + re.sub(r"\W+", "_", texto)[:30])
    raise RuntimeError(f"no apareció: {texto}")


def pasar_bienvenida():
    """Primera vez: bienvenida y guía de botones. Se salta todo hasta el inicio limpio."""
    time.sleep(5)  # la intro del logo
    fin = time.time() + 90
    vacios = 0
    while time.time() < fin:
        ns = nodos()
        textos = [v for n in ns for v in (n["t"], n["d"]) if v]
        if not ns:
            vacios += 1
            if vacios % 5 == 0:  # bienvenida animada: "Saltar" por coordenada
                tocar_xy(*XY["Saltar"])
                log("bienvenida sin jerarquía: toco Saltar por coordenada")
            time.sleep(0.8)
            continue
        hecho = False
        for b in ("Saltar guía", "Entendido", "Terminar", "Listo", "Omitir", "Saltar"):
            if any(b.lower() in v.lower() for v in textos):
                tocar(b, antes=0.2)
                time.sleep(1.2)
                hecho = True
                break
        if hecho:
            continue
        if any("Reportar con foto" in v for v in textos):
            return
        if any(v == "Siguiente" for v in textos):
            tocar("Siguiente", exacto=True, antes=0.2)
        time.sleep(1)
    captura("bienvenida_atorada")


def toma_foto():
    abrir_app()
    buscar_o_xy("Reportar con foto", 40)
    time.sleep(1)
    abrir_app()  # de nuevo, para que la grabación empiece con la intro del logo
    with Grabacion("android_foto"):
        n = buscar_o_xy("Reportar con foto", 30)
        time.sleep(1.6)
        log("toco «Reportar con foto»")
        tocar_xy(n["x"], n["y"])
        esperar("Tomar foto", 20)
        time.sleep(2.2)  # el visor con la ubicación lista
        captura("visor")
        tocar("Tomar foto", antes=0.3)
        time.sleep(4)  # «Protegiendo la privacidad…» en pantalla
    # El emulador de CI no tiene GPU: ML Kit tarda minutos en difuminar. La espera queda
    # FUERA de la grabación (screenrecord corta a los 180 s) y se sigue en otro clip.
    esperar("Analizar y continuar", 480)
    with Grabacion("android_foto2"):
        time.sleep(1.8)
        captura("foto_tomada")
        # el detalle opcional: con la foto sola la IA duda entre "apagada" y "por caer"
        tocar("Agrega un detalle (opcional)")
        time.sleep(0.8)
        escribir("no prende desde el lunes")
        time.sleep(0.6)
        sh("shell", "input", "keyevent", "111")  # cierra el teclado sin salir de la pantalla
        time.sleep(1.2)
        tocar("Analizar y continuar")
        esperar("Enviar reporte", 60)
        time.sleep(2.5)
        captura("revisar")
        # recorrer la tarjeta despacio para que se lea la calle y el servicio
        deslizar(1700, 1100, 1400)
        time.sleep(1.4)
        deslizar(1700, 1000, 1400)
        time.sleep(1.2)
        n = buscar("Enviar reporte")
        if not n:
            deslizar(1800, 900, 900)
            time.sleep(1)
        tocar("Enviar reporte")
        esperar("Ver seguimiento", 90)
        time.sleep(4.5)
        captura("folio")


def toma_accesible():
    abrir_app()
    buscar_o_xy("Reportar con foto", 40)
    time.sleep(1)
    with Grabacion("android_ajustes"):
        time.sleep(0.8)
        tocar("Ajustes y accesibilidad")
        esperar("Modo fácil")
        time.sleep(1.2)
        tocar("Modo fácil", antes=0.2)
        time.sleep(1.8)
        tocar("Leer en voz alta", antes=0.2)
        time.sleep(1.5)
        tocar("Alto contraste", antes=0.2)
        time.sleep(2.2)
        captura("ajustes")
        # se apagan para las demás tomas
        tocar("Alto contraste", antes=0.1)
        time.sleep(0.6)
        tocar("Leer en voz alta", antes=0.1)
        time.sleep(0.6)
        tocar("Modo fácil", antes=0.1)
        time.sleep(1.0)
    sh("shell", "input", "keyevent", "4")
    buscar_o_xy("Reportar con foto")
    time.sleep(1)
    with Grabacion("android_fuga"):
        time.sleep(0.6)
        tocar("Escribir o dictar")
        n = esperar("Ej. La lámpara", 20)
        tocar_xy(n["x"], n["y"])
        time.sleep(0.8)
        escribir("hay una fuga de agua en la calle")
        sh("shell", "input", "keyevent", "111")  # cierra el teclado
        time.sleep(1.2)
        tocar("Analizar y continuar")
        time.sleep(7)
        captura("fuga")
    sh("shell", "input", "keyevent", "4")
    time.sleep(1)
    abrir_app()
    buscar_o_xy("Reportar con foto", 40)
    time.sleep(1)
    sh("shell", "cmd", "connectivity", "airplane-mode", "enable")
    time.sleep(2)
    with Grabacion("android_sinsenal"):
        time.sleep(0.6)
        tocar("Escribir o dictar")
        n = esperar("Ej. La lámpara", 20)
        tocar_xy(n["x"], n["y"])
        time.sleep(0.8)
        escribir("hay un bache grande frente a la escuela")
        sh("shell", "input", "keyevent", "111")
        time.sleep(1.2)
        tocar("Analizar y continuar")
        try:
            esperar("Sin señal", 40)
        except RuntimeError:
            pass
        time.sleep(4)
        captura("sinsenal")
    sh("shell", "cmd", "connectivity", "airplane-mode", "disable")
    time.sleep(3)


def toma_seguimiento():
    abrir_app()
    buscar_o_xy("Reportar con foto", 40)
    time.sleep(1)
    with Grabacion("android_seguimiento"):
        time.sleep(0.8)
        n = buscar("Ver todos") or buscar("Mis reportes")
        tocar_xy(n["x"], n["y"])
        time.sleep(2.5)
        captura("mis_reportes")
        n = buscar("Lámpara") or buscar("Alumbrado") or buscar("Recibido")
        if n:
            tocar_xy(n["x"], n["y"])
        time.sleep(4)
        deslizar(1700, 900, 1500)
        time.sleep(2.5)
        captura("detalle")

def toma_demo():
    """Modo demostración: se manda un reporte de ejemplo y avanza solo
    Recibido → En proceso (1 min) → Resuelto (3 min), sin servidor (RepositorioDemo)."""
    abrir_app()
    buscar_o_xy("Reportar con foto", 40)
    tocar("Ajustes y accesibilidad")
    esperar("Modo fácil")
    for _ in range(6):
        if buscar("Modo demostración"):
            break
        deslizar(1800, 700, 600)
        time.sleep(0.8)
    tocar("Modo demostración")
    time.sleep(1.5)
    abrir_app()
    buscar_o_xy("Reportar con foto", 40)
    time.sleep(1)
    tocar("Escribir o dictar")
    n = esperar("Ej. La lámpara", 20)
    tocar_xy(n["x"], n["y"])
    time.sleep(0.5)
    escribir("la lampara de la esquina no prende desde el lunes", pausa=0.02)
    sh("shell", "input", "keyevent", "111")
    time.sleep(1)
    tocar("Analizar y continuar")
    esperar("Enviar reporte", 90)
    time.sleep(1)
    if not buscar("Enviar reporte"):
        deslizar(1800, 900, 600)
    tocar("Enviar reporte")
    esperar("Ver seguimiento", 90)
    captura("demo_enviado")
    log("esperando a que el reporte de ejemplo llegue a Resuelto")
    time.sleep(200)
    # SIN reiniciar la app: el modo demostración guarda sus reportes en memoria
    tocar("Volver al inicio", 30)
    buscar_o_xy("Reportar con foto", 40)
    time.sleep(1.5)
    with Grabacion("android_demo"):
        time.sleep(0.8)
        n = buscar("Ver todos") or buscar("Mis reportes")
        tocar_xy(n["x"], n["y"])
        time.sleep(2.5)
        captura("demo_lista")
        n = buscar("Resuelto") or buscar("Lámpara") or buscar("Alumbrado")
        if n:
            tocar_xy(n["x"], n["y"])
        time.sleep(3.5)
        captura("demo_detalle_arriba")
        deslizar(1700, 900, 1500)
        time.sleep(2)
        captura("demo_detalle")
        n = buscar("Responder encuesta")
        if n:
            tocar_xy(n["x"], n["y"])
            time.sleep(3)
            captura("encuesta")


def main():
    log("instalando")
    sh("install", "-r", "-g", APK, check=True, timeout=300)
    sh("shell", "settings", "put", "system", "show_touches", "1")
    # sin diálogos de "la app no responde" encima de la grabación
    sh("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    sh("shell", "settings", "put", "global", "anr_show_background", "0")
    sh("shell", "settings", "put", "global", "window_animation_scale", "1")
    # barra de estado limpia: modo demostración del sistema (12:00, batería llena, wifi lleno)
    sh("shell", "settings", "put", "global", "sysui_demo_allowed", "1")
    sh("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "enter")
    for c in ["clock -e hhmm 1900", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e mobile show -e datatype none -e level 4", "notifications -e visible false"]:
        a = c.split(" ", 1)
        sh("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", a[0], *a[1].split(" "))
    sh("shell", "mkdir", "-p", f"/sdcard/Android/data/{PKG}/files")
    sh("push", FOTO, f"/sdcard/Android/data/{PKG}/files/grabacion.jpg")
    gps()
    abrir_app(limpia=True)
    sh("shell", "mkdir", "-p", f"/sdcard/Android/data/{PKG}/files")
    sh("push", FOTO, f"/sdcard/Android/data/{PKG}/files/grabacion.jpg")
    time.sleep(6)
    captura("arranque")
    pasar_bienvenida()
    captura("inicio")
    for t in TOMAS:
        log(f"== toma {t}")
        try:
            gps()
            {"foto": toma_foto, "accesible": toma_accesible, "seguimiento": toma_seguimiento, "demo": toma_demo}[t]()
        except Exception as e:  # noqa: BLE001
            log(f"FALLÓ {t}: {e}")
            captura(f"fallo_{t}")
            sh("shell", "pkill", "-INT", "screenrecord")
            sh("shell", "cmd", "connectivity", "airplane-mode", "disable")
    log("fin")


if __name__ == "__main__":
    main()
