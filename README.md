<div align="center">

# AURA — Aurora Glass OLED Hi-Fi Player for Android

**Reproductor nativo de audio Hi-Fi para Android más moderno, fluido y funcional que Spotify — 100 % privado, sin anuncios y sin suscripciones.**

[![Android](https://img.shields.io/badge/Android-8.0%20--%2015%20(API%2026--35)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/laretrocueva/AURA-Player/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Media3](https://img.shields.io/badge/Media3-ExoPlayer%20%2B%20HLS-00E5FF?style=for-the-badge)](https://developer.android.com/media/media3)
[![License: MIT](https://img.shields.io/badge/License-MIT-FF3D9A?style=for-the-badge)](LICENSE)

[**Descargar APK (v2.0.0-Ultra)**](https://github.com/laretrocueva/AURA-Player/releases/latest)

</div>

---

## Por qué AURA destaca frente a otros reproductores

| Característica | AURA v2.0 Ultra | Reproductores Streaming Típicos |
| :--- | :---: | :---: |
| **Estética Aurora Glass OLED (`#000000`) con paleta dinámica por carátula** | Sí | Limitado |
| **Formatos Lossless locales (FLAC, WAV, MP3, OGG, M4A, AAC, Opus)** | Sí | No / Limitado |
| **Ecualizador Multibanda Hardware + Auto-EQ por dispositivo (BT/Cable/Altavoz)** | Sí | Básico |
| **Reverb de Estudio + Slowed & Reverb en vivo + Velocidad y Pitch independientes** | Sí | No |
| **Crossfade Dual-Player real (0–12 s) con curva equal-power** | Sí | Básico |
| **Visualizador FFT Real (3 estilos) + Waveform Seekbar interactiva** | Sí | No |
| **Modo Conducción OLED + Gestos Pro + Agitar para saltar + Widget OLED** | Sí | Parcial |
| **Editor de metadatos/carátula/letras `.lrc` + Recortador WAV A-B** | Sí | No |
| **AURA Wrapped privado local + Radio Online por URL + M3U8 + Backup JSON** | Sí | En la nube / No |

---

## Suite Completa v2.0 Ultra

### 1. Audio Audiófilo & Mastering DSP
- **Ecualizador Multibanda por Hardware** con curva de frecuencia interactiva y 7 presets (*Plano*, *Bass Boost*, *Aurora Vocal*, *Studio Hi-Fi*, *Club / EDM*, *Acústico*, *Noche OLED*) + perfil *Personalizado*.
- **Auto-EQ por Dispositivo de Salida**: recuerda automáticamente perfiles independientes al cambiar entre **Bluetooth**, **Auriculares con cable** y **Altavoz**.
- **Reverb de Estudio (`PresetReverb`)** (*Habitación*, *Sala Media*, *Concierto*, *Estudio Plate*) + botón 1-toque **"Slowed + Reverb en vivo"**.
- **Balance Estéreo (L/R)** y **Modo Mono** en tiempo real sobre PCM 16-bit (`StereoBalanceMonoProcessor`).
- **Normalización Inteligente + Limitador (`DynamicsProcessing`)**, **Bass Boost**, **Virtualizer 3D**, **Loudness Enhancer** y **Salto de Silencios (*Skip Silence*)**.
- **Crossfade Dual-Player real (0–12 s)** con mezcla simultánea de dos instancias `ExoPlayer`.
- **Velocidad (`0.50x–2.00x`)** y **Tono/Pitch (`0.70x–1.50x`)** independientes.

### 2. Inmersión Visual, Pantalla de Bloqueo y Gestos
- **Reproducción con móvil bloqueado (`MediaSessionService` + `WAKE_MODE_NETWORK`)**: controles completos (Play/Pause, Siguiente/Anterior, barra de progreso y carátula) en pantalla de bloqueo, auriculares Bluetooth y coche.
- **Visualizador FFT Real (`android.media.audiofx.Visualizer`)** con 3 modos conmutables: **Halo Aurora**, **Barras Neón** y **Onda Líquida**.
- **Interactive Waveform Seekbar** de 56 barras con marcadores de **Bucle A-B** y **Letras sincronizadas `.lrc`** interactivas.
- **Modo Conducción OLED (*Drive Mode*)** con controles gigantes y gestos horizontales.
- **Gestos Pro**: desliza portada izquierda/derecha para cambiar pista, doble toque lateral para `-10 s / +10 s` y **Agitar para saltar (*Shake to Skip*)**.
- **Widget de Escritorio Android (`AURA OLED Player`)** translúcido.

### 3. Biblioteca Pro, Metadatos y Portabilidad
- **4 pistas Studio Demo WAV** sintetizadas al primer inicio con letras `.lrc` para probar todo al instante (ocultables con un interruptor).
- **Editor de Metadatos, Carátula y Letras `.lrc`**.
- **Recortador de Tono / Clip WAV (A-B Trimmer)** exportado directo a `Music/AURA Clips/`.
- **Importar Carpeta Completa**, **Lista Negra de Carpetas** (oculta notas de voz de WhatsApp o grabaciones) y **Detector de Duplicados**.
- **Exportar / Importar Playlists `.M3U8`** y **Backup / Restauración completa en `.JSON`**.
- **AURA Wrapped (100 % privado)**, **Radio Online & Streams URL (MP3/AAC/OGG/HLS)**, **Marcadores (*Bookmarks*)** y **Sleep Timer Ultra** (minutos, fin de pista o tras X canciones).

---

## Instalación

1. Descarga **`AURA-Player-v2.0-Ultra.apk`** desde la sección [**Releases**](https://github.com/laretrocueva/AURA-Player/releases/latest).
2. Instálalo en tu teléfono Android (Android 8.0 Oreo hasta Android 15).
3. Concede permiso de **Audio** y **Notificaciones** para escanear tu biblioteca y activar los controles en pantalla de bloqueo.
4. *(Opcional)* Activa **FFT Real** desde la pestaña *Ultra* o tocando *ACTIVAR FFT* en el espectro, y añade el widget **AURA OLED Player** en tu pantalla de inicio.

## Compilar desde código fuente

Requisitos: **JDK 17** y **Android SDK (API 35)**.

```bash
git clone https://github.com/laretrocueva/AURA-Player.git
cd AURA-Player
./gradlew assembleDebug
```

El APK generado quedará en `app/build/outputs/apk/debug/app-debug.apk`.

## Licencia

Distribuido bajo licencia **MIT**. Consulta [LICENSE](LICENSE) para más detalles.
