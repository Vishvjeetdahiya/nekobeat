# Building nekobeat from Source

## Prerequisites

- **JDK:** 21
- **Android SDK:** `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`
- **Android NDK:** `28.2.13676358`
- **Gradle:** Wrapper included (`./gradlew`)

## Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/Vishvjeetdahiya/nekobeat.git
   cd nekobeat
   ```

2. Create `local.properties` from the template:
   ```bash
   cp local.properties.template local.properties
   ```
   Set `sdk.dir` to your Android SDK location (e.g. `sdk.dir=/home/<user>/Android/Sdk`).

3. Optional credentials (leave blank if unused):
   - `LASTFM_API_KEY` / `LASTFM_SECRET` — enables Last.fm scrobbling
   - `GH_CLIENT_ID` / `GH_CLIENT_SECRET` — enables GitHub OAuth

## Common Build Commands

```bash
# Compile Kotlin only (fast verification)
./gradlew :app:compileUniversalFossDebugKotlin

# Build universal FOSS debug APK
./gradlew :app:assembleUniversalFossDebug

# Install directly onto a connected device via ADB (preserves app data)
./gradlew :app:installUniversalFossDebug

# Build minified universal FOSS release APK
./gradlew :app:assembleUniversalFossRelease

# Run Android Lint
./gradlew :app:lintUniversalFossDebug
```

## Build Flavors

| Dimension | Options | Notes |
|---|---|---|
| `variant` | `foss` (default), `gms` | `foss` excludes Google Play Services and Firebase. `gms` enables optional Cast/Firebase hooks. |
| `abi` | `universal`, `arm64`, `armeabi`, `x86`, `x86_64` | Use `universal` for testing or an ABI split for smaller APKs. |

## Troubleshooting

- **`SDK location not found`:** Ensure `local.properties` exists with a valid `sdk.dir` or export `ANDROID_HOME`.
- **`No connected devices!`:** Verify USB debugging is enabled, switch USB mode to File Transfer/MTP, and confirm with `adb devices`.
- **Ambiguous task `compileDebugKotlin`:** Specify a flavor such as `:app:compileUniversalFossDebugKotlin`.
- **Offline cache errors:** Run a single online Gradle sync/build first to cache dependencies (notably release and lint artifacts).
