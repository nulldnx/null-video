# null-video

Reproductor de video ultraligero para Android (`Video`).

## Especificaciones

- **Application ID**: `com.nulldnx.video`
- **Versión**: `1.0.0` (`versionCode = 1`)
- **SDK**: `minSdk 21` / `targetSdk 34` / `compileSdk 34`
- **Lenguaje**: Kotlin

## Características

- Diseñado como **plugin/visor puro** (sin icono en el launcher ni escáner de galería).
- Controles minimalistas con botón de velocidad **`1.0x` / `1.5x`** (`PlaybackSpeed.kt`) y soporte de subtítulos **`.srt`** (`SrtParser.kt`).
- Doble toque para bloquear/desbloquear controles (`PlayerTouchHandler.kt`) y preservación de posición al pasar a segundo plano.
- Búsqueda precisa (`SEEK_CLOSEST`) y relación de aspecto `FIT` (`ResizableSurfaceView.kt`).

## Compilación

```bash
./gradlew assembleDebug
```
