<div align="center">

<img src="assets/icon.svg" width="112" height="112" alt="nekobeat logo" />

# nekobeat

**An understated, customizable Android music player built with Kotlin and Jetpack Compose.**

[![Download v1.0.0](https://img.shields.io/badge/download-v1.0.0%20APK-c4b5fd?style=flat-square&logo=android&logoColor=111111)](https://github.com/Vishvjeetdahiya/nekobeat/releases/download/v1.0.0/nekobeat-v1.0.0-universal-foss.apk)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-111111?style=flat-square&logo=android&logoColor=white)](BUILDING.md)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-111111?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-111111?style=flat-square)](https://developer.android.com/compose)
[![License](https://img.shields.io/badge/license-GPL--3.0-111111?style=flat-square)](LICENSE)
[![Website](https://img.shields.io/badge/website-GitHub%20Pages-111111?style=flat-square)](https://vishvjeetdahiya.github.io/nekobeat/)

[Download APK](https://github.com/Vishvjeetdahiya/nekobeat/releases/download/v1.0.0/nekobeat-v1.0.0-universal-foss.apk) · [Website](https://vishvjeetdahiya.github.io/nekobeat/) · [Features](FEATURES.md) · [Build from Source](BUILDING.md) · [Privacy](PRIVACY.md) · [Legal](LEGAL.md)

</div>

---

## Screenshots

### Core Experience
<p align="center">
  <img src="assets/screenshots/home.png" width="23%" alt="Home screen" />
  <img src="assets/screenshots/player.png" width="23%" alt="Full player" />
  <img src="assets/screenshots/lyrics.png" width="23%" alt="Synchronized lyrics" />
  <img src="assets/screenshots/queue.png" width="23%" alt="Queue" />
</p>

### Ambient Mode
<p align="center">
  <img src="assets/screenshots/ambient_mode.png" width="88%" alt="Landscape Ambient Mode" />
</p>

### Discovery & Library
<p align="center">
  <img src="assets/screenshots/search.png" width="23%" alt="Search" />
  <img src="assets/screenshots/library.png" width="23%" alt="Library" />
  <img src="assets/screenshots/downloaded.png" width="23%" alt="Downloaded songs" />
  <img src="assets/screenshots/stats.png" width="23%" alt="Listening stats" />
</p>

### Customization & Audio
<p align="center">
  <img src="assets/screenshots/equalizer.png" width="23%" alt="Equalizer" />
  <img src="assets/screenshots/app_icons.png" width="23%" alt="Custom app icons" />
  <img src="assets/screenshots/home_branding.png" width="23%" alt="Home header branding" />
  <img src="assets/screenshots/about.png" width="23%" alt="About screen" />
</p>

### 12 Custom Launcher Icons
<p align="center">
  <img src="assets/icons_showcase.svg" width="94%" alt="All 12 custom nekobeat launcher icons" />
</p>

<details>
<summary>More screenshots (More menu, Settings, Sleep timer, Extensions, History)</summary>
<p align="center">
  <img src="assets/screenshots/more_menu.png" width="18%" alt="More menu" />
  <img src="assets/screenshots/settings.png" width="18%" alt="Settings top" />
  <img src="assets/screenshots/settings_bottom.png" width="18%" alt="Settings bottom" />
  <img src="assets/screenshots/sleep_timer.png" width="18%" alt="Sleep timer" />
  <img src="assets/screenshots/extensions.png" width="18%" alt="Extensions" />
</p>
<p align="center">
  <img src="assets/screenshots/history.png" width="20%" alt="Listening history" />
</p>
</details>

---

## About

**nekobeat** is a personal, open-source Android music player designed for a clean listening experience: true AMOLED dark surfaces, coordinated Liquid Glass navigation bars, customizable header branding, adaptive Home discovery, synchronized lyrics, offline downloads, and a focused full-screen player.

---

## Features

See [FEATURES.md](FEATURES.md) for the complete verified reference.

- **Adaptive Home Discovery** — Mixed mosaic layouts (3-column grids, featured cards, wide cards, circular artists) with a permanent **Song mixes / Recently played** top shelf backed by local listening history and resilient fallbacks.
- **Full-Screen Player** — Apple Music-inspired layout with edge-to-edge artwork, compact track actions (More, Download, Thumbs down, Like), selectable seekbar styles (`Bar`, `Wavy`, `Slim`, `Squiggly`), and a clean utility bar (Queue, Repeat, Output/Sleep Timer, Ambient Mode, Lyrics).
- **Liquid Glass Interface** — Enabled by default with translucent glassmorphism powered by Haze and a single shared scroll-driven collapse animation linking the mini-player and bottom navigation bar.
- **Visual Personalization** — AMOLED default theme (`PureBlack`), custom fonts, 12 bundled custom launcher icons (default: *Plum Lavender*), plus configurable Home header branding (logo, custom text, app name, custom order).
- **Fast Search & Library** — Mood and genre discovery preloaded at startup, instant tab switching, playlists, albums, artists, local media, listening history, and statistics.
- **Synchronized Lyrics** — Multi-provider lyrics modules (`lrclib`, `kugou`, `betterlyrics`, `simpmusic`, `youlyplus`, `paxsenixlyrics`).
- **Offline Downloads & Playback** — Background Media3 playback, persistent media notification with custom monochrome nekobeat icon, queue management, equalizer/DSP modules, USB audio support, sleep timer, and home screen widgets.
- **Optional Integrations** — Last.fm scrobbling, Discord Rich Presence, Spotify playlist import, and self-hosted Navidrome / Jellyfin support.

---

## Technology Stack

| Layer | Technology |
|---|---|
| Language & Runtime | Kotlin, JVM 21, Coroutines & Flow |
| UI | Jetpack Compose, Material 3, Haze (glassmorphism), Coil, Lottie |
| Architecture | Hilt DI, ViewModel + StateFlow, Navigation Compose |
| Storage | Room (SQLite), DataStore Preferences, Protobuf Lite |
| Media & Audio | AndroidX Media3 (ExoPlayer, MediaSession, HLS), FFmpeg Kit Audio, ONNX Runtime, custom DSP/USB audio modules |
| Networking | Ktor Client (OkHttp), Retrofit + Gson, InnerTube |

---

## Installation

- **[Direct download: nekobeat v1.0.0 APK (193 MB, universal FOSS)](https://github.com/Vishvjeetdahiya/nekobeat/releases/download/v1.0.0/nekobeat-v1.0.0-universal-foss.apk)**
- Release notes & SHA-256 checksum: [GitHub Releases (`v1.0.0`)](https://github.com/Vishvjeetdahiya/nekobeat/releases/tag/v1.0.0)
- Or build directly from source using the instructions below.

---

## Build from Source

See [BUILDING.md](BUILDING.md) for full setup and troubleshooting details.

### Prerequisites
- JDK **21**
- Android SDK with API **37** (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`)
- Android NDK `28.2.13676358` (for native/audio modules)

### Steps
```bash
git clone https://github.com/Vishvjeetdahiya/nekobeat.git
cd nekobeat
cp local.properties.template local.properties
# Edit local.properties and set sdk.dir to your Android SDK path

./gradlew :app:assembleUniversalFossDebug
```

To install on a connected Android device with USB debugging enabled:
```bash
./gradlew :app:installUniversalFossDebug
```

### Build Variants
- `foss` (default) — No Google Play Services or Firebase; suitable for standalone/F-Droid-style builds.
- `gms` — Optional variant with Google Cast and Play Services location/Firebase hooks (requires your own configuration).
- ABI splits: `universal`, `arm64`, `armeabi`, `x86`, `x86_64`.

---

## Configuration

Optional API credentials can be supplied locally via `local.properties` or environment variables (never committed to Git):

| Variable | Purpose | Required |
|---|---|---|
| `LASTFM_API_KEY` / `LASTFM_SECRET` | Last.fm authentication & scrobbling | Optional |
| `GH_CLIENT_ID` / `GH_CLIENT_SECRET` | GitHub OAuth | Optional |

See [`local.properties.template`](local.properties.template) for examples.

---

## Privacy

- Playback history, listening statistics, downloads, playlists, and preferences are stored locally on your device.
- DataStore preferences (including account cookies/tokens) are excluded from Android cloud backups.
- Network requests occur only for services you use (streaming, lyrics providers, artwork, optional integrations).

Read the full details in [PRIVACY.md](PRIVACY.md).

---

## Project Structure

```text
nekobeat/
├── app/                   # Main Android application (Compose UI, MusicService, widgets, settings)
├── core/                  # Shared Room database, PreferenceKeys, models, utilities
├── domain/ metadata/      # Domain models and native metadata helpers
├── playback/ usbaudio/    # Playback helpers and USB audio support
├── audio-dsp/ dsp-core/   # Audio DSP processing modules
├── innertube/             # YouTube Music API client
├── lyrics/ kugou/ lrclib/ # Lyrics provider modules (+ betterlyrics, simpmusic, youlyplus, paxsenixlyrics)
├── canvas/ applecanvas/   # Visual canvas modules (+ echomusiccanvas, artistvideo)
├── shazamkit/ unison/     # Audio recognition and sync modules
├── assets/screenshots/    # Genuine device screenshots
├── website/               # Static GitHub Pages site
└── .github/workflows/     # CI and GitHub Pages deployment workflows
```

---

## Roadmap

- Publish verified, signed release builds once release signing is configured.
- Run automated Android Lint and minified R8 release checks in CI.
- Continue trimming unused upstream leftovers and tightening permissions/WebView hardening.
- Expand optional self-hosted library polish and audio settings.

---

## Contributing

Bug reports, suggestions, and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md) before opening an issue or PR.

---

## Troubleshooting

- **No connected devices during install:** Check USB debugging is enabled, cable supports data transfer, and verify with `adb devices`.
- **Offline Gradle build fails:** Run once with internet access to populate the Gradle cache before using `--offline`.
- **Home feed shows empty shelf offline:** Connect to the internet and tap **Retry**; previously played songs remain available locally.

---

## Legal Information

nekobeat is an independent, open-source third-party Android music player and is not affiliated with or endorsed by Google, YouTube, YouTube Music, Spotify, Discord, or Last.fm. Please read the complete disclaimer and terms in [LEGAL.md](LEGAL.md) and component attributions in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

## License

Licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for the full text.

---

## Origins & Acknowledgements

nekobeat began as a personal fork of [Echo Music](https://github.com/EchoMusicApp/Echo-Music) and has since developed its own identity, modifications, and direction.

<p align="center"><sub>made with 💗</sub></p>
