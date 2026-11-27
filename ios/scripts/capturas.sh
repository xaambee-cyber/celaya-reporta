#!/bin/bash
# Toma las capturas de cada pantalla en el simulador (modo "-captura <nombre>" de la app).
#   ios/scripts/capturas.sh <id-del-simulador> <ruta-de-CelayaReporta.app> <carpeta-de-salida>
set -uo pipefail
SIM="$1"; APP="$2"; SALIDA="$3"
ID=mx.celayareporta.app
mkdir -p "$SALIDA"
xcrun simctl boot "$SIM" 2>/dev/null || true
xcrun simctl bootstatus "$SIM" -b
xcrun simctl status_bar "$SIM" override --time "9:41" --batteryState charged --batteryLevel 100 --cellularBars 4 --wifiBars 3 || true
xcrun simctl install "$SIM" "$APP"
for s in location microphone speech-recognition; do xcrun simctl privacy "$SIM" grant "$s" "$ID" 2>/dev/null || true; done
# Primer arranque en frío (cachés de fuentes, Metal y Vision) antes de medir nada.
xcrun simctl launch "$SIM" "$ID" -captura 03-inicio >/dev/null; sleep 8

foto() { # nombre, segundos de espera, archivo
  xcrun simctl terminate "$SIM" "$ID" 2>/dev/null || true
  sleep 0.5
  xcrun simctl launch "$SIM" "$ID" -captura "$1" >/dev/null
  sleep "$2"
  xcrun simctl io "$SIM" screenshot --type=png "$SALIDA/$3.png" >/dev/null
  # Una captura casi vacía (solo el color de arranque) pesa muy poco: se reintenta con más tiempo.
  if [ "$(stat -f%z "$SALIDA/$3.png")" -lt 120000 ]; then
    sleep 6
    xcrun simctl io "$SIM" screenshot --type=png "$SALIDA/$3.png" >/dev/null
    if [ "$(stat -f%z "$SALIDA/$3.png")" -lt 120000 ]; then
      echo "  $3: SIGUE EN BLANCO"
      xcrun simctl spawn "$SIM" launchctl list | grep -i celayareporta || echo "  (la app ya no está corriendo)"
    else
      echo "  $3 (al segundo intento)"
    fi
  else
    echo "  $3"
  fi
}

for n in 01-intro 02-bienvenida 03-inicio 04-inicio-guia-activa 05-foto-no-se-ve 06-foto-lista 07-analizando \
         08-revisar-propuesta 09-revisar-pregunta 10-revisar-jumapa 11-enviado 12-mis-reportes 13-detalle \
         14-modo-texto 15-guia-jumapa 16-ajustes 17-inicio-facil-contraste 18-inicio-oscuro 19-revisar-modo-facil \
         20-detalle-resuelto 21-cerca-de-ti 22-guias 27-guia-cfe; do
  espera=5
  [ "$n" = "01-intro" ] && espera=3
  foto "$n" "$espera" "$n"
done
# Fotogramas de las animaciones (reducir movimiento apagado).
for t in 1 2 4; do foto 24-enviado-anim "$t" "24-enviado-${t}s"; done
for t in 1 2 3; do foto 25-seguimiento-anim "$t" "25-seguimiento-${t}s"; done
for t in 1 2; do foto 26-inicio-anim "$t" "26-inicio-${t}s"; done
xcrun simctl terminate "$SIM" "$ID" || true
# Si la app se cayó en alguna captura, el reporte del fallo va con las capturas.
mkdir -p "$SALIDA/fallos"
cp ~/Library/Logs/DiagnosticReports/CelayaReporta* "$SALIDA/fallos/" 2>/dev/null || true
ls "$SALIDA/fallos" | head
