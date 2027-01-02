# Changelog

Only verified **nekobeat** changes are listed below.

## [v1.2.0] - 2027-01-02 (build 176)

### Added
- **Manual in-app updates:** Check for stable releases from **Settings → About → App Updates** powered by a Cloudflare Worker (`cloudflare-worker/`) and GitHub Releases API, with direct APK downloads from GitHub, SHA-256 checksum, package identity, version code, and signing-certificate verification before handing off to Android's native installer.
- **Centralized & local rate limiting:** Enforces 4 checks per rolling hour and 20 checks per UTC calendar day per installation via Cloudflare Workers KV + local DataStore persistence, plus generous per-IP abuse protection.

### Changed
- Integrated **App Updates** cleanly into the existing **Settings → About** grouped list with minimal status messages (`App is up to date` or inline **Update** action when a newer release is available).
- No automatic update checks run on startup, foreground resume, or background schedules.

## [v1.1.0] - 2026-12-28 (build 175)

### Added
- **Live search while typing:** Real-time debounced search (`300ms` online, `150ms` local) with `distinctUntilChanged`, `flatMapLatest` request cancellation, monotonic request versioning to prevent stale responses overwriting newer results, cached query + item suggestions, and fallback to full YouTube summary results.
- **Refined search shimmer skeletons:** Single synchronized diagonal shimmer wave matching the real result row layout with soft AMOLED gradient stops and a smooth GPU-alpha fade transition into live results.
- **Playback diagnostics:** Added `[fgs]`, `[focus]`, `[player]`, and `[recovery]` entries to `MixDiagLog` for pinpointing background stops.

### Fixed
- **Background playback stopping unexpectedly:**
  - Fixed `MusicService` calling `onUpdateNotification(mediaSession, false)` on song updates, which demoted the service out of `mediaPlayback` foreground mode and let Android mark the process `cached` and freeze it mid-playback.
  - Overrode `onUpdateNotification()` to keep `MusicService` in foreground mode whenever `playWhenReady` is true and playback is buffering or ready.
  - Fixed audio focus handling: preserve playback intent across buffering/transitions on transient loss, keep focus state during ducking, avoid auto-resuming after permanent focus loss or explicit user pause, and handle `AUDIOFOCUS_REQUEST_DELAYED`.
  - Defaulted `StopMusicOnTaskClearKey` to `false` and removed premature `stopService()` from `MainActivity.onDestroy()`.
  - Added bounded exponential backoff and cache-preserving first retry in `handleGenericIOError()`, and guarded `STATE_ENDED` / `REPEAT_MODE_ALL` and retry handlers against stale `playWhenReady` or invalid indices.

## [v1.0.0] - 2026-12-23 (build 174)

### Added
- **Settings → About** section and dedicated About screen displaying the app icon, `nekobeat` branding, dynamic version/build info, description, clickable GitHub repository link, developer name, and `made with 💗` footer.
- **12 custom launcher icons** (default: *Plum Lavender*) with adaptive foreground scaling and circular previews.
- **Customizable Home header branding** (`App logo`, custom text defaulting to `^_^`, and `nekobeat`) with ordering and visibility controls.
- **Static GitHub Pages site** (`website/`) and documentation set (`BUILDING.md`, `FEATURES.md`, `PRIVACY.md`, `LEGAL.md`, `CONTRIBUTING.md`, `SECURITY.md`, `THIRD_PARTY_NOTICES.md`).

### Changed
- Rebranded user-facing app identity to lowercase **`nekobeat`**.
- Set **AMOLED** as default theme and removed Nothing theme mode cards.
- Enabled **Liquid Glass** by default (removed Beta label) and synchronized mini-player + bottom navigation collapse animation on scroll.
- Made **Apple Music Inspired** full player and hidden volume slider the defaults; changed default seekbar style to **Bar**.
- Redesigned Home discovery around mixed Mosaic layouts and a persistent **Song mixes / Recently played** top shelf.
- Renamed and fixed **Custom text** input field using synchronous local state with debounced DataStore persistence.
- Updated persistent media notification small icon to monochrome `ic_nekobeat_notification.png`.
- Moved Last.fm API credentials out of `app/build.gradle.kts` into `local.properties` / environment variables.
- Disabled upstream Echo Music startup auto-update check and changelog fetch by default.

### Fixed
- **Song mixes** failing to load or hanging on infinite shimmer (added relaxed matching, recommendation fallback, chip-overwrite guard, `try/finally` loading flags, and Retry action).
- Fixed `observeForever` leak in `UpdateScreen`, unclosed streams in `UpdateDownloadWorker`, and WebView leak/origin validation in `DiscordTokenWebView`.
- Excluded `datastore/` from Android cloud backups.
- Removed dead Listen Together deep links and R8 keep rules.
- Fixed unsafe `!!` on search navigation query argument.
- Eliminated layout jank when switching between Home, Search, and Library tabs and preloaded Search mood/genres on launch.
