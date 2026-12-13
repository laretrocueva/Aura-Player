<div align="center">

# Aura Player Ultimate — Retro Modular & Aurora Glass OLED Hi-Fi Player

**Reproductor nativo Hi-Fi multiplataforma para Android, Windows, macOS y Linux — 100 % privado, sin anuncios y sin suscripciones.**

[![Releases](https://img.shields.io/github/v/release/laretrocueva/Aura-Player?style=for-the-badge&color=00E5FF)](https://github.com/laretrocueva/Aura-Player/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0--15%20APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/laretrocueva/Aura-Player/releases/latest)
[![Windows](https://img.shields.io/badge/Windows-Setup%20EXE%20%2F%20MSI-0078D6?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/laretrocueva/Aura-Player/releases/latest)
[![macOS](https://img.shields.io/badge/macOS-DMG-111111?style=for-the-badge&logo=apple&logoColor=white)](https://github.com/laretrocueva/Aura-Player/releases/latest)
[![Linux](https://img.shields.io/badge/Linux-DEB%20%2F%20JAR-FCC624?style=for-the-badge&logo=linux&logoColor=black)](https://github.com/laretrocueva/Aura-Player/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-FF3D9A?style=for-the-badge)](LICENSE)

[**Descargar Última Release (Android APK + Windows EXE/MSI + macOS DMG + Linux DEB)**](https://github.com/laretrocueva/Aura-Player/releases/latest)

</div>

---

## Dos ediciones en un mismo repositorio

### 1. Aura Player Ultimate Desktop (`:desktop` — Windows, macOS y Linux)
Estética retro modular de consola Hi-Fi clásica potenciada con un motor DSP flotante moderno y 4 skins instantáneos (*Aura Retro Classic*, *Aurora Glass OLED*, *Hi-Fi Amber VFD* y *Stealth Studio*):

- **Formatos nativos sin plugins externos**: MP3, FLAC, WAV, OGG, AIFF y **Radio Online (Icecast / MP3 Streams)**.
- **Ecualizador gráfico paramétrico de 10 bandas (`31 Hz`–`16 kHz`) + Preamp (`±12 dB`)** con curva spline y 8 presets curados.
- **Mastering Studio DSP en tiempo real**: Reverb Schroeder/Freeverb (*Habitación, Sala, Concierto, Catedral*), **`✦ SLOWED+REVERB`** en 1 clic, Bass Boost, 3D Stereo Widener (Mid/Side), Normalizador, Balance L/R, Mono, Skip Silence, Crossfade Dual-Stream (`0–12 s`), Velocidad/Pitch independientes y **efecto Tape-Stop (frenado de vinilo)**.
- **Visualizador Real FFT a 60 FPS (5 modos)**: **Retro LED**, **Osciloscopio CRT**, **Plasma Vortex** (incluye vista grande con tecla `M`), **Aurora Halo** y **VU Analógico Doble**.
- **Atajos de teclado rápidos**: `Z` (Anterior), `X` (Play), `C` (Pausa), `V` (Stop), `B` (Siguiente), `Espacio`, **`J` (Jump to File)**, `M` (Plasma Vortex), `S` (Shuffle), `R` (Repeat), `↑/↓` (Volumen), `←/→` (±5 s).
- **Productividad y herramientas**: **WindowShade** (barra compacta), **Always-on-Top**, **Drag & Drop** de archivos y carpetas, letras `.lrc` clicables, editor real de etiquetas **ID3/FLAC/OGG en disco**, recortador WAV A-B, marcadores, detector de duplicados, **AURA Wrapped**, Sleep Timer, `.M3U8` y Backup `.JSON`.

### 2. Aura Player Mobile (`:app` — Android 8.0 – 15)
Reproductor nativo Jetpack Compose + Media3 ExoPlayer/HLS con estética **Aurora Glass OLED (`#000000`)**, paleta dinámica por carátula, reproducción con pantalla bloqueada (`MediaSessionService` + `WAKE_MODE_NETWORK`), Auto-EQ por dispositivo (Bluetooth/Cable/Altavoz), Reverb, visualizador FFT real, Modo Conducción OLED, Agitar para saltar y Widget de escritorio Android.

---

## Compilar desde código fuente

Requisitos: **JDK 17** (y **Android SDK API 35** para el módulo `:app`).

```bash
git clone https://github.com/laretrocueva/Aura-Player.git
cd Aura-Player

# Ejecutar Aura Player Ultimate Desktop en Windows / macOS / Linux
./gradlew :desktop:run

# Generar instalador nativo para tu sistema operativo actual (.exe/.msi, .dmg o .deb)
./gradlew :desktop:packageDistributionForCurrentOS

# Compilar APK de Android
./gradlew :app:assembleDebug
```

## Licencia

Distribuido bajo licencia **MIT**. Consulta [LICENSE](LICENSE).
