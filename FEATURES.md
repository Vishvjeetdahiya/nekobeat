# Features

This document lists features verified directly from the current **nekobeat** codebase.

## Playback & Audio
- Background playback via AndroidX Media3 (`MusicService`) with persistent media notification and custom monochrome `nekobeat` icon (`ic_nekobeat_notification`).
- Queue management with drag-and-drop reordering, Repeat, Shuffle, and Sleep Timer.
- Auto-skip to next song on playback error (enabled by default).
- Equalizer / DSP processing modules (`audio-dsp`, `dsp-core`) and USB audio module (`usbaudio`).
- Offline downloads with local storage management (`ExoDownloadService`).
- Home screen widgets (multiple sizes/layouts including adaptive queue, turntable, modern, square, showcase, slim, vinyl, vintage, playlist, and recognizer).

## Home & Discovery
- Mixed mosaic Home feed (`HomeMosaicComponents.kt`) with 3-column grids, featured cards, wide cards, and circular artist cards.
- Guaranteed top section switching between **Song mixes** and **Recently played** based on listening history, with horizontal paging and resilient fallbacks to loaded recommendation songs (plus a Retry button when offline).
- Mood and genre filtering chips.
- Preloaded Search tab (`MoodAndGenresViewModel.preload()`) with zero-jank top-level tab transitions.

## Player Interface
- Full-screen Apple Music-inspired player design (permanent default) with volume slider hidden by default.
- Track action row: **More (`⋮`)**, **Download**, **Thumbs down**, **Like**.
- Bottom utility bar: **Queue**, **Repeat**, centered **Output / Sleep Timer** pill, **Ambient Mode**, **Lyrics**.
- Four selectable seekbar styles: **Bar** (default), **Wavy**, **Slim**, **Squiggly**.
- Compact Song Options sheet focused on Radio, Add, Share, and essential track actions.

## Personalization & Appearance
- **AMOLED** default theme (`DarkMode.ON`, pure black surfaces and mini-player).
- **Liquid Glass** (glassmorphism) enabled by default with a coordinated scroll-driven collapse animation linking the mini-player and bottom navigation bar.
- **12 bundled custom launcher icons** (default: *Plum Lavender*) plus custom image import.
- **Home screen branding customization** in `Settings → Appearance → Home & library`: toggle visibility and reorder App logo, custom text (default `^_^`), and `nekobeat` while enforcing at least one visible element.
- Custom font selection and haptics settings.

## Lyrics & Library
- Multi-provider synchronized lyrics (`lrclib`, `kugou`, `betterlyrics`, `simpmusic`, `youlyplus`, `paxsenixlyrics`).
- Library management for songs, albums, artists, playlists, local media, listening history, and statistics.
- Local backup & restore (`BackupAndRestore.kt`).

## Optional Integrations
- YouTube Music account login and playlist sync via InnerTube.
- Spotify playlist import.
- Last.fm scrobbling (requires developer-supplied `LASTFM_API_KEY` / `LASTFM_SECRET` at build time).
- Discord Rich Presence.
- Self-hosted Navidrome and Jellyfin server support.
- Audio recognition (`shazamkit` + Quick Settings tile).

## Settings → About
- Dedicated About section and screen displaying the actual launcher icon, `nekobeat` name, dynamic version/build number, concise description, clickable GitHub repository link, developer display name, and footer (`made with 💗`).

## Intentionally Removed / Disabled
- First-launch welcome/developer popup.
- Podcast navigation tab and home shelf (note: some unused helper files remain in the tree as technical debt).
- Listen Together UI and deep links.
- NekoBeat Wrapped annual recap.
- Upstream Echo Music startup auto-update check (disabled by default to prevent overwriting nekobeat).
