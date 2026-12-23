# Privacy Policy

**nekobeat** is designed to keep your listening data on your device.

## Data Stored Locally
The following data is stored locally inside app storage (Room database and DataStore Preferences):
- Listening history, play counts, and statistics.
- Saved playlists, liked songs, and cached artwork/audio.
- Downloaded tracks for offline playback.
- Appearance, playback, and customization preferences.
- Session tokens/cookies for any accounts you explicitly connect (e.g. YouTube Music, Spotify, Discord, Navidrome, Jellyfin).

## Android Cloud Backup
- Android's `backup_rules.xml` and `data_extraction_rules.xml` explicitly exclude `datastore/` (preferences and account cookies/tokens), `exoplayer`, `download`, `exoplayer_internal.db`, `navidrome_prefs.xml`, `jellyfin_prefs.xml`, and `automotive_artwork_secret.xml` from cloud backup.

## External Network Communication
The app only communicates with external services when required for features you use:
- **YouTube Music / InnerTube** — streaming audio, search, home recommendations, and optional account sync.
- **Lyrics providers** (`lrclib`, `kugou`, `betterlyrics`, `simpmusic`, `youlyplus`, `paxsenixlyrics`) — fetching synchronized lyrics for the active track.
- **Optional integrations** (only if configured/signed in): Last.fm, Discord Rich Presence, Spotify import, Navidrome, Jellyfin, audio recognition.

Startup update checks to upstream Echo Music are **disabled by default** in nekobeat.

## Analytics & Tracking
- The default **`foss` flavor** excludes Firebase Analytics and Firebase Crashlytics.
- nekobeat does not operate its own telemetry servers or sell user data.

## Managing Your Data
You can clear cached data, remove downloads, log out of connected accounts, or clear listening history from within the app's Settings or Android system App Info.
