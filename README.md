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

## Copyright and Legal Notice

**Copyright © 2026 Itzarataka. All rights not expressly granted under the Apache License 2.0 are reserved.**

Flowborn's original source code, interface designs, documentation, branding, and original artwork are the work of Itzarataka and are protected by applicable copyright and intellectual-property laws. No rights are waived or transferred except as expressly granted by the Apache License 2.0. You may not use the Flowborn name, logo, or branding in a way that implies endorsement, sponsorship, or affiliation without prior written permission.

Flowborn is distributed under the Apache License 2.0. See [LICENSE](LICENSE) for the complete license terms. Third-party components, libraries, icons, translations, and other materials remain the property of their respective owners and are governed by their own licenses, listed in the app's open source licenses screen and in `app/config/libraries`. Nothing in this notice claims ownership of, or restricts the rights granted in, third-party materials.

Flowborn is an independent project and is not affiliated with, endorsed by, sponsored by, authorized by, or acting on behalf of any Japanese publisher, anime studio, licensor, manga, manhua, manhwa, or light-novel rights holder, or streaming service, including Crunchyroll. It is also not affiliated with AniList, MyAnimeList, or Kitsu. All titles, characters, artwork, trademarks, service marks, and other intellectual property referenced by third-party sources or extensions belong to their respective owners. References to any title, brand, or service are for identification only and do not imply endorsement, partnership, or authorization.

Flowborn does not host, bundle, upload, stream, catalog, or distribute copyrighted manga, anime, manhua, manhwa, or light-novel content, and it does not provide, encourage, or promote DRM circumvention. Flowborn is a general-purpose library and reader client with substantial lawful uses, including organizing user-owned or lawfully accessed material. Source extensions and content are supplied by third parties or configured by users. The author does not operate a content service and does not control what third-party sources or users access. Flowborn is not designed, marketed, or intended to encourage copyright infringement. Users must use Flowborn only with content they are legally entitled to access and must not use it to infringe copyright or violate any law or third-party terms.

### User Responsibility and Indemnity

You are solely responsible for how you use Flowborn and for any content, source, or extension you access, configure, or share through your installation. To the maximum extent permitted by applicable law, you agree to defend, indemnify, and hold harmless the author from and against any claims, actions, proceedings, liabilities, damages, losses, costs, and reasonable attorneys' fees arising out of or relating to your use or misuse of Flowborn, any content or source you access, or your violation of any copyright, trademark, privacy, or other right or agreement. This section does not apply to the author's own willful misconduct or to the extent that indemnity is prohibited by law.

### Rights-Holder Notice and Takedown Contact

If you are a rights holder and believe that material in this repository or otherwise controlled by the author infringes your rights, contact the project owner privately through the contact method on the GitHub profile instead of posting personal or sensitive information in a public issue. Please include your name and contact details, identification of the protected work, the exact repository URL or file at issue, and a statement explaining the concern. The author will review good-faith notices and remove or disable access to material under the author's control when appropriate. Content, sources, or extensions hosted or controlled by third parties are outside the author's control and should be addressed to the relevant provider or host.

### Disclaimer and Limitation of Liability

To the maximum extent permitted by applicable law, Flowborn and its author provide the app, source code, builds, and documentation **"AS IS"** and **"AS AVAILABLE"**, without warranties of any kind, whether express, implied, or statutory, including warranties of merchantability, fitness for a particular purpose, title, non-infringement, accuracy, availability, or uninterrupted or error-free operation.

To the maximum extent permitted by law, the author shall not be liable for any direct, indirect, incidental, special, consequential, exemplary, or punitive damages; loss of data, profits, or goodwill; or claims, suits, or proceedings arising from your use, modification, distribution, or inability to use Flowborn, even if advised of the possibility of such damages. Nothing in this notice limits rights or remedies that cannot legally be limited or excluded.
