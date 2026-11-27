# App de iPhone (iOS)

Misma app que Android (mismas pantallas, mismo puente, misma firma del teléfono), escrita en
Swift + SwiftUI, con el estilo de iOS: vidrio (Liquid Glass en iOS 26, material translúcido en
iOS 17–25), barras de navegación nativas, hojas nativas y mapas de Apple.

## Cómo se compila sin Mac

Windows no puede compilar apps de iPhone. El proyecto se compila en una Mac de GitHub Actions
(`.github/workflows/ios.yml`) cada vez que cambia algo en `ios/`:

1. Genera el proyecto de Xcode con XcodeGen (`ios/project.yml`).
2. Compila y corre las pruebas (`ios/CelayaReportaTests`).
3. Abre la app en el simulador y toma una captura de cada pantalla (`ios/scripts/capturas.sh`).
4. Arma `CelayaReporta.ipa` sin firmar.

Los resultados quedan en la pestaña **Actions** del repositorio (artefactos `capturas-ios`,
`CelayaReporta-ipa` y `compilacion-log`).

## Instalar en tu iPhone (sin pagar los US$99 de Apple)

Con **Sideloadly** (Windows) y tu Apple ID gratuito:

1. Si tienes **iTunes o iCloud de la Microsoft Store**, desinstálalos (Configuración → Aplicaciones).
   Sideloadly necesita las versiones **web** (instalador clásico); las de la Store no le sirven.
2. Desde la página de descarga de Sideloadly (sideloadly.io) instala **Web iTunes 64-bit** y **Web iCloud**.
   No hace falta iniciar sesión en ninguno: solo traen los controladores del iPhone.
3. Instala **Sideloadly** (botón "I'm ready — Download Sideloadly").
4. Conecta el iPhone por cable y toca **Confiar** en el teléfono.
5. Arrastra `CelayaReporta.ipa` a Sideloadly, escribe tu Apple ID y presiona **Start**.
   La contraseña la escribes tú en Sideloadly; nunca la compartas.
6. En el iPhone: **Ajustes → General → VPN y gestión de dispositivos** → confía en tu Apple ID.
7. En iOS 16 o más nuevo, activa **Ajustes → Privacidad y seguridad → Modo de desarrollador** (pide reiniciar).

Límites de la cuenta gratuita de Apple: la app caduca a los **7 días** (se vuelve a instalar igual
con Sideloadly) y máximo 3 apps instaladas así. Las notificaciones son locales (igual que en
Android), así que funcionan sin la cuenta de pago.

## Conectarla al puente

En Android se usa `adb reverse` para que el teléfono llegue a la PC por el cable. En iPhone eso no
existe, así que la app arranca en **modo demostración** y el servidor se escribe a mano:

1. En la PC corre el puente (`cd puente`, `npm run dev`). Escucha en todas las interfaces (`0.0.0.0:8080`).
2. Busca la IP de la PC en tu red: `ipconfig` → "Dirección IPv4" (ej. `192.168.1.50`).
3. Si Windows pregunta por el firewall para Node.js, permite **redes privadas**.
4. En el iPhone (misma red Wi-Fi): **Ajustes de la app → Pruebas → Servidor** → `http://192.168.1.50:8080` → Guardar.
   iOS pedirá permiso de **red local**: acéptalo.

Para la entrega final, el puente debe estar en internet con HTTPS y su dirección se escribe ahí mismo.

## Equivalencias con Android

| Android | iOS |
|---|---|
| Jetpack Compose | SwiftUI |
| CameraX + ML Kit (rostros y texto) | AVFoundation + Vision |
| Android Keystore (StrongBox) | Secure Enclave (llave P-256 que no sale del chip) |
| Room | Archivos JSON con protección de datos de iOS |
| WorkManager | BGTaskScheduler + revisión al abrir la app |
| MapLibre + OpenFreeMap | MapKit (mapas de Apple) |
| TextToSpeech / RecognizerIntent | AVSpeechSynthesizer / Speech |
| Roborazzi (capturas) | Simulador + `simctl io screenshot` |

La firma de cada solicitud es idéntica (ECDSA P-256 con SHA-256 en DER, llave pública SPKI), así
que el puente no distingue entre las dos apps salvo por `plataforma: "ios"`.
