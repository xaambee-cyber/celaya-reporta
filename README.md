# Celaya Reporta

App de reporte ciudadano para el **Hackathon Celaya Innova 2026**: una foto basta; la IA llena el
reporte, lo manda al área correcta del municipio por el SIAC y avisa cuando lo arreglan.

```
celaya-reporta/
├── contrato/openapi.yaml   ← contrato único entre apps y servidor
├── puente/                 ← servidor (Node + TypeScript): SIAC, IA, base de datos, seguridad
├── android/                ← app Android (Kotlin + Jetpack Compose)
├── ios/                    ← app iOS (Swift + SwiftUI): se compila en GitHub Actions (docs/IOS.md)
├── docs/                   ← propuesta, guía de pruebas, capturas
├── investigacion/siac/     ← catálogos reales del SIAC descargados el 25-nov-2026
└── docker-compose.yml      ← servidor + PostgreSQL en un comando
```

## Probarlo en 3 pasos

Detalle completo en [docs/PRUEBAS.md](docs/PRUEBAS.md).

1. **Servidor** (no necesita llaves: SIAC e IA simulados)
   ```
   cd puente
   npm install
   npm run dev
   ```
2. **App**: instala `docs/apk/celaya-reporta-debug.apk` en un Android y conéctalo por USB.
3. **Unirlos por el cable**: `adb reverse tcp:8080 tcp:8080`

Sin servidor también funciona: en la app, Ajustes → Pruebas → **Modo demostración**.

## Lo que hace

| Pilar | Cómo |
|---|---|
| Se llena solo | Foto → IA (Gemini) elige el servicio exacto del SIAC; GPS → calle, entre calles y colonia (OpenStreetMap) |
| IA medida | `npm run medir` reporta acierto, confusiones, latencia y costo por cada 1,000 reportes |
| Seguimiento | Sondeo del SIAC con ritmo según la edad del reporte; avisos locales; encuesta de 3 preguntas |
| Integración | Cola de envío que solo reintenta si es seguro (nunca duplica folios); catálogos sincronizados y limpios |
| Privacidad | Rostros y placas difuminados en el teléfono; el servidor no guarda nombre ni teléfono |
| Seguridad | Llave del teléfono en el Keystore, cada solicitud firmada, TLS, anti-repetición, límites |
| Para todos | Modo fácil, leer en voz alta, alto contraste, tema oscuro, dictado, TalkBack |
| Sin señal | El reporte se guarda y se analiza cuando vuelve el internet |
| Lo que no es del municipio | Guías de JUMAPA, CFE y 911 con números y ligas oficiales |

## Estado (26-nov-2026)
- **Servidor puente**: completo. 48 pruebas automáticas. SIAC e IA simulados o reales por configuración.
- **App Android**: completa (Kotlin + Compose). 33 pruebas (lógica, cliente firmado y 23 capturas de pantalla
  en `docs/capturas/`). APK de pruebas en `docs/apk/` (no se sube a git).
- **App iOS** (27-nov-2026): completa en SwiftUI con el estilo de vidrio de iOS (Liquid Glass en iOS 26).
  Mismas pantallas, misma API firmada y mismo modo demostración que Android. Se compila, se prueba y se
  fotografía pantalla por pantalla en una Mac de GitHub Actions; el `.ipa` se instala con Sideloadly.
  Ver [docs/IOS.md](docs/IOS.md).
- Pendiente de los organizadores: clave de baches, servicios de animal muerto y basura, largo de `peticion`.

## Fuentes de datos
- Catálogos y contrato SOAP: SIAC del Municipio de Celaya (entorno de pruebas).
- Calles y colonias: © colaboradores de OpenStreetMap (ODbL).
- Logo: oficial del Gobierno Municipal de Celaya 2024–2027 («es la esperanza»), tomado del SVG publicado
  en la página del Hackathon Celaya Innova 2026. Se usa tal cual (mismos trazos y colores) en la intro animada,
  el inicio y el ícono. Su uso en una app publicada queda sujeto a autorización del municipio.
- Tipografía: Montserrat (SIL Open Font License).

## Diseño y movimiento
- Fondos con identidad: trama de palomas oficiales (inicio, bienvenida), las calles reales del centro de
  Celaya que se revelan desde el Jardín (mis reportes, cerca de ti; `android/scripts/generar_mapa_centro.py`),
  y luz + grano en las pantallas de trabajo. Cada guía tiene su fondo vivo: olas (JUMAPA), corriente (CFE),
  ondas de alerta (911).
- La paloma oficial acompaña el seguimiento: baja por la línea de tiempo hasta el paso en que va el reporte.
- Animaciones: entradas escalonadas, resortes al tocar, contadores, anillo de confianza de la IA, folio que
  rueda y confeti hecho con piezas del logo. Todo se apaga con "Reducir movimiento"; con "Alto contraste"
  los fondos quedan lisos. Sin emojis: solo vectores.
