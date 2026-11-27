# Cómo probar Celaya Reporta

Todo funciona **sin llaves y sin tocar el sistema real del municipio**: el SIAC y la IA tienen
modo simulado. Las llaves reales se agregan al final (sección 5).

## 1. Servidor puente (en tu PC)

```
cd puente
npm install
npm run dev
```

Debe decir `Puente Celaya Reporta escuchando en 0.0.0.0:8080`, con `SIAC: simulado` e `IA: simulado`.
Revisa en el navegador: <http://localhost:8080/salud>

- **SIAC simulado**: usa los catálogos reales (24 áreas, 147 servicios, 423 colonias) y los
  reportes avanzan solos: *Recibido* → *En proceso* a los 2 min → *Resuelto* a los 6 min.
- **IA simulada**: clasifica por palabras del texto. Con solo foto pregunta con 3 opciones
  (no inventa). Con la llave de Gemini, ve las fotos de verdad.
- **Base de datos**: PostgreSQL dentro del proceso (PGlite) en `puente/datos/pg`. No hay que instalar nada.

Pruebas automáticas del servidor (48): `npm test`.
Medir la IA con los casos de Celaya: `npm run medir`.

## 2. App en tu Android

1. En el teléfono: Ajustes → Acerca del teléfono → toca 7 veces "Número de compilación" →
   Opciones de desarrollador → activa **Depuración USB**.
2. Conéctalo por USB a la PC y acepta "¿Permitir depuración USB?".
3. Instala la app (desde la carpeta del proyecto):
   ```
   .herramientas\sdk\platform-tools\adb install -r docs\apk\celaya-reporta-debug.apk
   ```
4. Une el teléfono con el servidor de tu PC **por el cable** (la versión de pruebas apunta a 127.0.0.1:8080):
   ```
   .herramientas\sdk\platform-tools\adb reverse tcp:8080 tcp:8080
   ```
   Hay que repetirlo cada vez que desconectes el cable.

### Qué probar
| Prueba | Qué esperar |
|---|---|
| Reportar con foto de una lámpara + texto "lámpara apagada" | Propuesta "Lámpara apagada → Alumbrado Público", calle y colonia llenas, folio 9000x |
| Foto tapando la cámara con el dedo | "La foto salió muy oscura…" → Tomar otra / Hacerlo a mano |
| Escribir "hay una fuga de agua" | Guía de JUMAPA con teléfono, WhatsApp y ligas |
| Escribir "el poste echa chispas" | Alerta roja para llamar al 911 |
| Modo "Ya no estoy ahí" | Buscar "Irrigación" y mover el mapa |
| Modo avión → reportar | "Sin señal, pero no se perdió"; al volver la señal llega un aviso para revisarlo |
| Esperar 2 y 6 minutos | Avisos "En proceso" y "Resuelto"; luego la encuesta |
| Ajustes → Modo fácil, Alto contraste, Leer en voz alta | Letra grande, colores fuertes, la app habla |

**Sin servidor**: Ajustes → Pruebas → *Modo demostración* (todo funciona con datos de ejemplo).

## 3. Compilar la app (si cambias código)

```
bash .herramientas/gradle.sh assembleDebug          # APK en android/app/build/outputs/apk/debug/
bash .herramientas/gradle.sh testDebugUnitTest      # pruebas de la app (33)
bash .herramientas/gradle.sh recordRoborazziDebug   # capturas de cada pantalla en android/app/build/capturas/
```
Java 21 y el SDK de Android están en `.herramientas/` (no se instaló nada en Windows).

## 4. Probar contra el SIAC REAL del municipio (con cuidado)

El entorno de pruebas del municipio **parece tener datos reales**. Por eso, fuera de producción el
puente manda SIEMPRE datos ficticios ("USUARIO DE PRUEBA", "PRUEBA TECNICA - NO ATENDER") y nunca
los del vecino. Aun así, haz pocas pruebas.

En `puente/.env`:
```
SIAC_MODO=real
SIAC_URL=http://td.celaya.biz:9095/WebService.asmx
```

## 5. Activar la IA real (Gemini)

Modelos: **gemini-3.5-flash-lite** (todos los reportes) y **gemini-3.8-flash** (solo los dudosos).
La familia 2.5 ya no se da a proyectos nuevos y 2.5 Flash se apaga el 1-dic-2026.

1. Entra a <https://aistudio.google.com/apikey> con tu cuenta de Google.
2. **Create API key** → **Create new project** (nombre: `celaya-reporta`). Copia la llave.
3. Pégala en `puente/.env`, después de `GEMINI_API_KEY=` (el archivo ya está listo, con `IA_MODO=gemini`).
   La llave nunca va en un chat, en una foto ni en git (`.env` está ignorado).
4. Reinicia el servidor (Ctrl+C y `npm run dev`). Debe decir `IA: gemini (gemini-3.5-flash-lite)`.
5. `npm run medir`: acierto, latencia y costo por cada 1,000 reportes.

**Nivel gratis o de pago.** Sin tarjeta ya funciona, con límites por minuto y por día, pero Google usa
lo que mandas para mejorar sus productos. Sirve para probar. Para la demo con fotos de vecinos:
en la lista de llaves, columna *Billing Tier* → **Set up billing**. Luego, en **Spend**, pon un
tope mensual (US$5 sobra). Precio: US$0.30 por millón de tokens de entrada y US$2.50 de salida;
un reporte con foto cuesta ~US$0.002 (≈ US$2 por cada 1,000).

Si algo falla, el servidor no se cae: usa el clasificador de palabras, marca el reporte como degradado
y escribe en la consola `LA IA ESTÁ FALLANDO` con la causa.
- `Falta: GEMINI_API_KEY` → la llave no quedó guardada en `.env`.
- `HTTP 400 API key not valid` / `403` → llave mal copiada o de otro proyecto.
- `HTTP 429` → se acabó el cupo gratis del minuto o del día; espera o activa facturación.
- `HTTP 404 model not found` → ese modelo no está en tu cuenta; cambia `GEMINI_MODELO`.

## 6. Preguntas pendientes para los organizadores
- ¿Qué `claveServicio` usar para **baches**? (el área 157 no tiene servicios en pruebas). Mientras, se
  configura con `SIAC_SERVICIO_BACHES`.
- ¿Animales muertos y basura en la calle van a 62 "OTROS" y 60 "Recolección especial"?
- Largo máximo del campo `peticion` (se ajusta con `PETICION_MAX`).
- Entrega de iOS sin TestFlight.
