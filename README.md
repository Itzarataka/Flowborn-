# Flowborn

Flowborn is a free and open-source Android app for discovering, organizing, and reading manga, manhwa, manhua, and light novels. It combines a modern library and reader experience with source extensions, built-in tracking, offline backups, and a customizable interface.

## Download

Download the latest build from the [Releases page](https://github.com/Itzarataka/Flowborn-/releases).

Release assets use the name `Flowborn-release.apk`. These are optimized release builds, not debug builds. If the newest release is marked as a pre-release, open that tag from the Releases page to download it.

> The GitHub `latest` download shortcut only resolves to the newest non-prerelease. While Flowborn is in beta, use the Releases page and choose the newest `v*-beta*` tag.

## Features

- Organize and browse your library with categories, custom covers, filtering, and search.
- Add external source extensions and extension stores.
- Built-in tracking for AniList, MyAnimeList, and Kitsu, plus additional optional trackers.
- Read chapters with configurable layouts, reading directions, page transitions, and reader controls.
- Download chapters for offline reading, with download queue management.
- Keep your library, reading history, and settings safe with backup and restore.
- Use light, dark, AMOLED, and multiple accent themes.
- Locale support for many languages.

## Build from Source

Requirements:

- JDK 25
- Android SDK with platform 37.2 and build-tools 37.0.0
- Android NDK 30.0.16248370 and CMake 4.1.2
- A device or emulator running Android 8.0 (API 26) or newer
- Git submodules initialized recursively

```bash
git submodule update --init --recursive
export ANDROID_SDK_ROOT=/path/to/android-sdk
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.

Before tagging a release, update `versionCode` and `versionName` in `app/build.gradle.kts` and add the matching section to `CHANGELOG.md`.

## Release Signing

Release builds use the `release` signing config in `app/build.gradle.kts`. The key alias is `upload`.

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

## License

Flowborn is distributed under the Apache License 2.0. See [LICENSE](LICENSE) for details. Third-party components and licenses are listed in the app's open source licenses screen and in `app/config/libraries`.
