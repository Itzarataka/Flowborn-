# Flowborn

**Discover. Organize. Read.**

Flowborn is an Android reading companion for manga, manhwa, manhua, and light novels. It brings provider discovery, library tracking, configurable reading modes, and a polished dark-first interface into one focused experience.

## Overview

Flowborn connects catalog and tracker services so readers can discover titles, save progress, and continue reading across different formats.

The app supports AniList, MyAnimeList, and Kitsu, with configurable data providers, offline-resilient catalog caching, chapter history, and direct account synchronization.

## Core Features

- Unified discovery across manga, manhwa, manhua, and light novels
- Provider and metadata switching without losing the reading context
- Configurable chapter reader with multiple layouts, page fit, and pinch-to-zoom
- Dedicated light-novel reader with appearance and reading preferences
- Library organization, reading status, and chapter history
- AniList, MyAnimeList, and Kitsu account connections
- Two-way tracker synchronization
- Cached browsing for faster startup and reduced network usage
- Trailers and related-title discovery
- Dark, light, AMOLED, and selectable accent themes

## Screenshots

Screenshots and promotional previews are available in the [Releases](https://github.com/Itzarataka/Flowborn-/releases) section.

## Download

Download the latest APK from the [Releases page](https://github.com/Itzarataka/Flowborn-/releases).

Release assets use the name `Flowborn-release.apk`. These are signed, optimized release builds. For beta releases, select the newest `v*-beta*` tag directly from the Releases page.

## Development

### Requirements

- JDK 17
- Android SDK Platform 36 and Build Tools 36.0.0
- Android 7.0 (API 24) or newer for an emulator or device

### Build

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

The release APK is created at `app/build/outputs/apk/release/app-release.apk`.

Before publishing a release, update `versionCode` and `versionName` in `app/build.gradle.kts`.

## Release Signing

Release builds use the `release` signing config in `app/build.gradle.kts`. The alias is `upload`.

For a stable signing key, set:

```bash
export KEYSTORE_PATH=/path/to/release-upload-key.jks
export STORE_PASSWORD=your-store-password
export KEY_PASSWORD=your-key-password
./gradlew :app:assembleRelease
```

The GitHub Actions release workflow supports these repository secrets:

- `RELEASE_KEYSTORE_BASE64` — base64-encoded JKS file
- `STORE_PASSWORD` — keystore password
- `KEY_PASSWORD` — key password

If `RELEASE_KEYSTORE_BASE64` is not configured, CI creates a temporary signing key. APKs signed with a temporary key cannot update installations signed with a different key.

## Account Configuration

Provider client IDs are public app identifiers, not secrets. Configure them before building for provider sign-in:

```bash
export MAL_CLIENT_ID=your-mal-client-id
export ANILIST_CLIENT_ID=your-anilist-client-id
export DISCORD_CLIENT_ID=your-discord-client-id
```

Register this redirect URI with each provider:

```text
flowborn://oauth/callback
```

Flowborn opens each provider's official authorization page in a Custom Tab. No client secret is embedded in the APK, and account credentials are not entered into the app.

Kitsu does not expose a supported public authorization flow for third-party clients, so Flowborn does not offer an insecure credential-based connection.

## Verification

```bash
./gradlew testDebugUnitTest
./gradlew :app:lintDebug
```

For aarch64 hosts where the bundled AAPT2 binary is incompatible, point Gradle to the SDK-native binary:

```bash
./gradlew :app:assembleRelease \
  -Pandroid.aapt2FromMavenOverride="$ANDROID_SDK_ROOT/build-tools/36.0.0/aapt2"
```

## Project Information

- **Platform:** Android
- **Language:** Kotlin
- **UI Framework:** Jetpack Compose
