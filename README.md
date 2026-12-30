# Flowborn

Flowborn is an Android app for discovering and reading manga, manhwa, manhua, and light novels with AniList, MyAnimeList (MAL), and Kitsu metadata, real tracker accounts, and in-app chapter sources.

## About the App

Flowborn combines independently cached AniList, MAL, and Kitsu catalogs, a fast chapter reader, a light-novel reader, local library progress, two-way tracker sync, and offline-resilient caching. Library/history/settings backup uses Android's file picker so backups stay offline and under your control. The app is built with Kotlin and Jetpack Compose, with a dark-first visual system and a lavender accent theme.

## Download

Download the latest build from the [Releases page](https://github.com/Itzarataka/Flowborn-/releases).

Release assets use the name `Flowborn-release.apk`. These are optimized release builds, not debug builds. If the newest release is marked as a pre-release, open that tag from the Releases page to download it.

> The GitHub `latest` download shortcut only resolves to the newest non-prerelease. While Flowborn is in beta, use the Releases page and choose the newest `v*-beta*` tag.

## What's New

### v1.2.0-beta-6

- Library cards no longer show a trash icon; long-press a card or use the Details bookmark to remove a title.
- Tracker sync is manual-only. Tap the refresh icon in Library to sync connected AniList, MAL, and Kitsu accounts with progress and last-successful-sync time.
- Reader controls now sit in a responsive floating bottom overlay without a redundant back button; Reader Settings has a scroll-to-top button.

### v1.2.0-beta-5

- Fixed Discord Rich Presence publishing through Discord's local RPC so reading activity appears in Discord without linking an account.
- Added a Discord Rich Presence on/off toggle in Settings, enabled by default and preserved in backups.

### v1.2.0-beta-4

- Discord Rich Presence shows the current title and chapter while reading.

### v1.2.0-beta-3

- Built-in AniList, MyAnimeList, and Discord OAuth client IDs are always included in release builds, so no manual setup is required.
- Discord account linking from Settings and optional tap-edge page turning that follows reader layout and reading direction.
- Restored live AniList, MyAnimeList, and Kitsu providers with independent sessions, caches, health checks, and automatic failover.
- Premium provider switcher with account connection status, login/logout controls, and a full-workspace scale/fade/slide transition.
- Offline backup export/import through Android's Storage Access Framework, covering library, history, and settings without account tokens.
- Two-way tracker sync across connected accounts while keeping newer local progress safe.

See [CHANGELOG.md](CHANGELOG.md) for the full history. GitHub release notes use the newest section of that file.

## Features

- Browse and search manga, manhwa, manhua, and light novels from AniList, MyAnimeList, and Kitsu.
- Switch providers from a modern animated panel with health status and account controls.
- Connect AniList, MAL, or Kitsu accounts with independent encrypted sessions.
- Manually sync library progress and reading status both ways with connected trackers on demand.
- Show Discord Rich Presence while browsing Flowborn or reading a title and chapter, with a Settings toggle to turn it on or off.
- Read chapters with configurable reading modes, page fit, pinch-to-zoom, and optional tap-edge page navigation.
- Connect a Discord account from Settings using Discord OAuth.
- Read light novels in the built-in prose reader with reader settings.
- Save titles, track reading status, and resume from chapter history.
- Export and import offline JSON backups for library, history, and settings.
- Cache catalog data per provider for fast startup and offline-resilient browsing.
- Watch trailers and discover related recommendations.
- Use dark or light appearance with selectable accent themes.

## Build from Source

Requirements:

- JDK 17
- Android SDK with platform 36 and build-tools 36.0.0
- Android NDK 27.3.13750724 and CMake 3.31.5
- A device or emulator running Android 7.0 (API 24) or newer

The official Discord Social SDK AAR is resolved from the public `v1.2.0-beta-3` release asset during Gradle dependency resolution.

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.

Before tagging a release, update `versionCode` and `versionName` in `app/build.gradle.kts`.

## OAuth Configuration

AniList, MyAnimeList, and Discord sign-in use public OAuth client IDs registered with the redirect URI `flowborn://oauth/callback`. Flowborn release builds include these built-in defaults automatically:

- AniList client ID: `59370`
- MyAnimeList client ID: `d918f223b1f902dbbd9067d983bfac79`
- Discord application ID: `1579747890220498996`

They can still be overridden at build time with `ANILIST_CLIENT_ID`, `MAL_CLIENT_ID`, or `DISCORD_CLIENT_ID` if needed.
Rich Presence connects to the installed Discord Android app through the Discord Social SDK; Discord OAuth account linking is not required for presence.

Kitsu uses Kitsu's documented direct OAuth password grant, so no client setup is required. Tokens are encrypted with Android Keystore; backups never include account tokens.

## Release Signing

Release builds use the `release` signing config in `app/build.gradle.kts`. The alias is `upload`.

For a stable signing key, set:

```bash
export KEYSTORE_PATH=/path/to/release-upload-key.jks
export STORE_PASSWORD=your-store-password
export KEY_PASSWORD=your-key-password
./gradlew :app:assembleRelease
```

The GitHub Actions release workflow can use these repository secrets:

- `RELEASE_KEYSTORE_BASE64` — base64-encoded JKS file
- `STORE_PASSWORD` — keystore password
- `KEY_PASSWORD` — key password

If `RELEASE_KEYSTORE_BASE64` is not configured, CI creates a temporary signing key so the release build can still complete. APKs signed with that temporary key cannot update a build signed with a different key, so configure the secrets before publishing regular updates.

## Verification

```bash
./gradlew testDebugUnitTest
./gradlew :app:lintDebug
```

On aarch64 hosts where the bundled AAPT2 binary does not run, point Gradle at the SDK's native binary:

```bash
./gradlew :app:assembleRelease \
  -Pandroid.aapt2FromMavenOverride="$ANDROID_SDK_ROOT/build-tools/36.0.0/aapt2"
```
