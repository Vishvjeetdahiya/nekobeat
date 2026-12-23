# Changelog

Only verified **nekobeat** changes are listed below.

## Unreleased (Current Public Release Preparation — v1.4.12 / build 173)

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
