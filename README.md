# Flowborn

Flowborn is an Android app for discovering and reading manga, manhwa, manhua, and light novels from AniList, MyAnimeList, and Kitsu in one place.

## About the App

Flowborn combines provider catalogs, a fast chapter reader, a light-novel reader, library tracking, and offline-resilient caching. The app is built with Kotlin and Jetpack Compose, with a dark-first visual system and a lavender accent theme.

## Download

Download the latest build from the [Releases page](https://github.com/Itzarataka/Flowborn-/releases).

Release assets use the name `Flowborn-release.apk`. These are optimized release builds, not debug builds. If the newest release is marked as a pre-release, open that tag from the Releases page to download it.

> The GitHub `latest` download shortcut only resolves to the newest non-prerelease. While Flowborn is in beta, use the Releases page and choose the newest `v*-beta*` tag.

## What's New

### v1.1.0-beta-5

- Removed the Spotlight Picks rail from Home.
- Section headers and poster card titles now ellipsize cleanly inside their bounds.
- Faster cold start: the app no longer downloads inactive provider catalogs, defers tracker sync, and keeps cached feeds for 30 minutes.
- Card cover art requests smaller images and drops the full-screen blurred backdrop for smoother scrolling.

See [CHANGELOG.md](CHANGELOG.md) for the full history. GitHub release notes use the newest section of that file.

## Features

- Browse and search manga, manhwa, manhua, and light novels across multiple providers.
- Switch metadata providers without losing your place.
- Read chapters with configurable reading modes, page fit, and pinch-to-zoom.
- Read light novels in the built-in prose reader with reader settings.
- Save titles, track reading status, and resume from chapter history.
- Connect tracker accounts and sync library progress.
- Cache catalog data for fast startup and offline-resilient browsing.
- Watch trailers and discover related recommendations.
- Use dark or light appearance with selectable accent themes.

## Build from Source

Requirements:

- JDK 17
- Android SDK with platform 36 and build-tools 36.0.0
- A device or emulator running Android 7.0 (API 24) or newer

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.

Before tagging a release, update `versionCode` and `versionName` in `app/build.gradle.kts`.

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

## OAuth Configuration

Provider client IDs are public app identifiers, not secrets. Set them before building if you want provider sign-in to work in your own APK:

```bash
export MAL_CLIENT_ID=your-mal-client-id
export ANILIST_CLIENT_ID=your-anilist-client-id
export DISCORD_CLIENT_ID=your-discord-client-id
```

Register this redirect URI with each provider:

```text
flowborn://oauth/callback
```

Flowborn opens each provider's official authorization page in a Custom Tab. AniList uses its official implicit grant, MyAnimeList uses Authorization Code with PKCE (plain, public client), and Discord uses Authorization Code with PKCE (S256, `identify` scope). No client secret is embedded in the APK and users are never asked for tokens.

Kitsu does not currently expose a third-party authorization-code or PKCE flow. Its only user token grant requires collecting credentials directly, so Flowborn does not offer a Kitsu connect flow rather than using an insecure workaround.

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
