<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="Flowborn logo" title="Flowborn" width="96" />

# Flowborn

### A modern, local-first reader and library manager for Android

Discover, organize, and read manga, manhwa, manhua, and light novels with a clean interface, powerful reader controls, and built-in tracking.

[![Latest release](https://img.shields.io/github/v/release/Itzarataka/Flowborn-?include_prereleases&label=release&labelColor=27303D&color=0877d2)](https://github.com/Itzarataka/Flowborn-/releases)
[![Downloads](https://img.shields.io/github/downloads/Itzarataka/Flowborn-/total?label=downloads&labelColor=27303D&color=0877d2&logo=github&logoColor=white)](https://github.com/Itzarataka/Flowborn-/releases)
[![License](https://img.shields.io/github/license/Itzarataka/Flowborn-?label=license&labelColor=27303D&color=0877d2)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white&labelColor=27303D)](https://developer.android.com/about/versions/oreo)

**Requires Android 8.0 (API 26) or newer.**

</div>

> **Flowborn is an independent, open-source client. It ships with no content and hosts no manga, anime, manhua, manhwa, or light-novel sources.** Source extensions and content are provided by third parties or configured by the user.

## Download

Download the newest build from the [Releases page](https://github.com/Itzarataka/Flowborn-/releases).

Release APKs are optimized release builds, not debug builds:

- `Flowborn-release.apk` — recommended for most modern phones (arm64-v8a).
- `Flowborn-release-armeabi-v7a.apk` — for 32-bit devices.
- `Flowborn-release-universal.apk` — fallback containing both CPU architectures.

Flowborn is currently in beta: open the newest `v*-beta*` tag on the Releases page to download it. The GitHub `latest` shortcut only resolves to the newest non-prerelease build, so it may not show the newest beta.

> **Back up your library before installing a major update.** Beta builds may change behavior, data formats, or signing keys.

## Features

- **AniList-powered Discover** — Trending spotlight, seasonal picks, popular and top-rated titles, genre filters, search, and detailed title pages with stats, synopsis, relations, recommendations, and quick source lookup.
- **Library management** — Organize titles with categories, custom covers, filtering, search, and manual tracker sync.
- **Configurable reader** — Multiple reading layouts, directions, page transitions, reader controls, and a movable bottom control overlay.
- **Discord Rich Presence** — Connect your Discord account in Settings to show the Flowborn logo and what you are reading, including the title and chapter, on your Discord profile.
- **Extensions and sources** — Add external source extensions and extension stores; supports local content and third-party sources.
- **Built-in tracking** — AniList, MyAnimeList, Kitsu, and additional optional trackers.
- **Offline reading** — Download chapters with queue management and offline access.
- **Backup and restore** — Safely back up your library, reading history, settings, and related data.
- **Themes and localization** — Light, dark, AMOLED, and multiple accent themes, with support for many languages.
- **Modern Android UI** — Inset-aware layouts, edge-to-edge screens, responsive navigation, and smooth loading states.

## Build from Source

### Requirements

- JDK 25
- Android SDK with platform `37.2` and build-tools `37.0.0`
- Android NDK `30.0.16248370` and CMake `4.1.2`
- A device or emulator running Android 8.0 (API 26) or newer
- Git submodules initialized recursively

### Build

```bash
git submodule update --init --recursive
export ANDROID_SDK_ROOT=/path/to/android-sdk
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Release APKs are written to `app/build/outputs/apk/release/` as `app-arm64-v8a-release.apk`, `app-armeabi-v7a-release.apk`, and `app-universal-release.apk`.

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

## Contributing

[Code of Conduct](./CODE_OF_CONDUCT.md) · [Contributing Guide](./CONTRIBUTING.md)

Pull requests are welcome. For major changes, please open an issue first to discuss what you would like to change. Before reporting a bug, check the [existing issues](https://github.com/Itzarataka/Flowborn-/issues) and the [changelog](./CHANGELOG.md).

## Credits

Flowborn is built on the work of the open-source Android reader community. Portions of its codebase and architecture derive from the Mihon/Tachiyomi projects and related open-source work. KAD and Flare are included as submodules, and other third-party libraries, icons, and translations remain the property of their respective authors.

Third-party components and licenses are listed in the app's open-source licenses screen and in `app/config/libraries`.

## Terms of Use

By downloading, installing, or using Flowborn, you agree to:

- Use the application in compliance with all applicable laws and regulations.
- Use Flowborn only with content you are legally entitled to access.
- Not use Flowborn to infringe copyright, trademarks, privacy, or other rights.
- Take full responsibility for any source, extension, or content you install, configure, or access.
- Understand that the developer does not control and is not responsible for third-party sources, extensions, content, or user actions.

## Copyright and Legal Notice

**Flowborn original work:** Copyright © 2026 Itzarataka. All rights not expressly granted under the Apache License 2.0 are reserved.

Flowborn's original source code, interface designs, documentation, branding, and original artwork are the work of Itzarataka and are protected by applicable copyright and intellectual-property laws. No rights are waived or transferred except as expressly granted by the Apache License 2.0. You may not use the Flowborn name, logo, or branding in a way that implies endorsement, sponsorship, or affiliation without prior written permission.

**Upstream and third-party work:** Copyright and other rights in Mihon/Tachiyomi-derived code and all third-party components, libraries, icons, translations, and other materials remain with their respective owners. Nothing in this notice claims ownership of, or restricts the rights granted in, third-party materials.

Flowborn is distributed under the Apache License 2.0. See [LICENSE](LICENSE) for the complete license terms. Third-party components and licenses are listed in the app's open-source licenses screen and in `app/config/libraries`.

### Independence and No Content Hosting

Flowborn is an independent project and is not affiliated with, endorsed by, sponsored by, authorized by, or acting on behalf of any Japanese publisher, anime studio, licensor, manga, manhua, manhwa, or light-novel rights holder, or streaming service, including Crunchyroll. It is also not affiliated with AniList, MyAnimeList, or Kitsu. All titles, characters, artwork, trademarks, service marks, and other intellectual property referenced by third-party sources or extensions belong to their respective owners. References to any title, brand, or service are for identification only and do not imply endorsement, partnership, or authorization.

Flowborn does not host, bundle, upload, stream, catalog, or distribute copyrighted manga, anime, manhua, manhwa, or light-novel content, and it does not provide, encourage, or promote DRM circumvention. Flowborn is a general-purpose library and reader client with substantial lawful uses, including organizing user-owned or lawfully accessed material. Source extensions and content are supplied by third parties or configured by users. The author does not operate a content service and does not control what third-party sources or users access. Flowborn is not designed, marketed, or intended to encourage copyright infringement.

### User Responsibility and Indemnity

You are solely responsible for how you use Flowborn and for any content, source, or extension you access, configure, or share through your installation. To the maximum extent permitted by applicable law, you agree to defend, indemnify, and hold harmless the author from and against any claims, actions, proceedings, liabilities, damages, losses, costs, and reasonable attorneys' fees arising out of or relating to your use or misuse of Flowborn, any content or source you access, or your violation of any copyright, trademark, privacy, or other right or agreement. This section does not apply to the author's own willful misconduct or to the extent that indemnity is prohibited by law.

### Rights-Holder Notice and Takedown Contact

If you are a rights holder and believe that material in this repository or otherwise controlled by the author infringes your rights, contact the project owner privately through the contact method on the GitHub profile instead of posting personal or sensitive information in a public issue. Please include your name and contact details, identification of the protected work, the exact repository URL or file at issue, and a statement explaining the concern. The author will review good-faith notices and remove or disable access to material under the author's control when appropriate. Content, sources, or extensions hosted or controlled by third parties are outside the author's control and should be addressed to the relevant provider or host.

### Disclaimer and Limitation of Liability

To the maximum extent permitted by applicable law, Flowborn and its author provide the app, source code, builds, and documentation **"AS IS"** and **"AS AVAILABLE"**, without warranties of any kind, whether express, implied, or statutory, including warranties of merchantability, fitness for a particular purpose, title, non-infringement, accuracy, availability, or uninterrupted or error-free operation.

To the maximum extent permitted by law, the author shall not be liable for any direct, indirect, incidental, special, consequential, exemplary, or punitive damages; loss of data, profits, or goodwill; or claims, suits, or proceedings arising from your use, modification, distribution, or inability to use Flowborn, even if advised of the possibility of such damages. Nothing in this notice limits rights or remedies that cannot legally be limited or excluded.
