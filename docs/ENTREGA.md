# Celaya Reporta · Entrega para el Hackathon Celaya Innova 2026

**Una foto basta.** La IA llena el reporte, lo manda a la dependencia correcta por el SIAC del municipio y
el vecino ve cómo avanza hasta que se resuelve. Para el municipio, un **centro de mando** en vivo.

| | Dónde |
|---|---|
| App Android | `CelayaReporta.apk` (se instala directo, ver abajo) |
| App iPhone | Código en `ios/` + video demostrativo (autorizado por los organizadores en lugar de TestFlight) |
| Servidor en línea | https://celaya-reporta.72-60-117-132.sslip.io/salud |
| Centro de mando | https://celaya-reporta.72-60-117-132.sslip.io/centro · clave en el correo de entrega |
| Aviso de privacidad | Dentro de las dos apps (Ajustes → Aviso de privacidad) y en `/privacidad` |
| Precisión medida | [docs/MEDICION.md](MEDICION.md) |
| Contrato de la API | [contrato/openapi.yaml](../contrato/openapi.yaml) |

## 1. Los 4 pilares de la convocatoria

| Pilar | Qué entregamos |
|---|---|
| **Multiplataforma** | Dos apps **nativas** con las mismas pantallas y funciones: Android (Kotlin + Jetpack Compose) e iOS (Swift + SwiftUI, con el estilo de vidrio de iOS 26). |
| **Integración con la API municipal** | Conectadas al SIAC real: registro y estatus por el **HTTPS oficial** (`hackaton2026.celaya.gob.mx`, cifrado) y catálogos completos de `td.celaya.biz:9095`: catálogos sincronizados, registro con folio real y consulta de estatus. El SIAC no recibe foto ni coordenadas, así que la petición lleva una liga a la foto y al mapa (autorizado por el municipio). |
| **Clasificación con IA** | Foto y/o texto/voz → Gemini elige el **servicio exacto del catálogo** (no solo el área), la urgencia y explica por qué. GPS → calle, número, entre calles y colonia sin teclear. El vecino no elige nada; si quiere, corrige. |
| **Seguimiento** | Recibido → En proceso → Resuelto, con la línea de tiempo y los comentarios de la cuadrilla que trae el SIAC, avisos en el teléfono, plazo oficial del catálogo y la encuesta de satisfacción del portal. |

## 2. Instalar la app de Android

1. Pasa `CelayaReporta.apk` al teléfono (WhatsApp, correo, cable o Drive) y ábrelo.
2. Si Android lo pide, permite **"Instalar apps desconocidas"** para esa app (Ajustes → Seguridad).
3. Abre **Celaya Reporta**. Ya está conectada al servidor en línea: no hay que configurar nada.
4. Acepta cámara, ubicación y micrófono cuando los pida (se usan solo al reportar).

Requisitos: Android 8.0 o superior. Funciona sin cuenta ni registro.

**Sin internet** (por ejemplo, para presentar en un salón sin red): Ajustes → Pruebas → *Modo demostración*.
La app funciona completa con datos de ejemplo.

## 3. iPhone

El iPhone se valida con el **video demostrativo** (los organizadores lo autorizaron así porque TestFlight
exige una cuenta de pago de Apple). La app es la misma que en Android, con diseño propio de iOS:

- Código fuente en `ios/`. Se abre en Xcode con `xcodegen` (`ios/project.yml`).
- Cada cambio se compila, se prueba (12 pruebas) y se fotografía pantalla por pantalla en una Mac de
  GitHub Actions (`.github/workflows/ios.yml`). Detalles en [docs/IOS.md](IOS.md).
- Si el municipio quiere publicarla, basta subir ese proyecto con su cuenta de Apple Developer
  (el municipio ya publica "Celaya Móvil").

## 4. Centro de mando (extra)

La convocatoria pide la app del vecino. Hicimos también **lo que ve quien atiende**:

- **Mapa en vivo** con las calles reales de Celaya: cada reporte aparece segundos después de enviarse.
  Si varios vecinos reportan lo mismo, es **un solo punto** (y un solo folio).
- **Fila de atención** ordenada con **reglas fijas y públicas, sin IA**: gravedad según el plazo del
  catálogo, vecinos afectados, días hábiles contra el plazo oficial y si está sobre una avenida. Cada
  reporte muestra *por qué* va en ese lugar.
- Por dependencia (abiertos, en proceso, resueltos, vencidos), calidad de la IA, actividad en vivo,
  detalle con foto y línea de tiempo, exportar a CSV y modo sala de control (pantalla completa).
- **Solo lectura:** el SIAC sigue siendo la fuente de verdad. **Sin datos personales.**

Entrar: abre `/centro` y escribe la clave que viene en el correo de entrega.

## 5. Probar el servidor en su propia computadora

```
cd puente
npm install
npm run dev          # SIAC e IA simulados: no necesita llaves
npm test             # pruebas automáticas
npm run medir        # medición de la IA (con GEMINI_API_KEY en puente/.env)
```

En los servidores del municipio: `docker compose up -d` (servidor + PostgreSQL), con `puente/.env`
llenado a partir de `puente/.env.ejemplo`. El servidor **no arranca** si falta un secreto.

## 6. Pruebas con el SIAC real

- Los envíos del servidor de demostración llegan al SIAC de pruebas marcados
  **"PRUEBA TECNICA - NO ATENDER"** y con datos de contacto ficticios (`SIAC_PRUEBA=si`).
- `npm run extremo -- <url> <n>` (`eval/extremo.ts`) hace el recorrido completo como un teléfono real:
  firma, IA, tarjeta llenada sola, folio del SIAC y estatus.
- Pendiente de confirmar con el municipio: la clave de servicio para **baches** (el área 157 no trae
  servicios en el catálogo de pruebas; hoy se usa la 34 "Otro").

## 7. Seguridad y privacidad (resumen)

- El teléfono crea su propia llave (Keystore / Secure Enclave) y **firma cada solicitud**; el servidor
  rechaza repeticiones y firmas viejas.
- Rostros y placas se **difuminan en el teléfono** antes de subir la foto. Solo se aceptan fotos tomadas en
  el momento con la cámara de la app (no de la galería).
- Nombre, teléfono y correo son opcionales, viajan **cifrados** y se **borran** al obtener el folio.
- La IA nunca recibe datos de contacto. Las fotos se borran a los 120 días.

## 8. Fuentes y licencias

Catálogos y servicio: SIAC del Municipio de Celaya. Calles: © colaboradores de OpenStreetMap (ODbL).
Logo oficial del Gobierno Municipal de Celaya 2024–2027, tomado de la página del hackathon. Tipografía
Montserrat (OFL). Fotos de la medición: Wikimedia Commons, licencias libres (`puente/eval/fotos/creditos.json`).
