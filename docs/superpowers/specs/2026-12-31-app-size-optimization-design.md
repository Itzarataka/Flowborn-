# Flowborn App Size Optimization — Design

## Intent

Reduce the Flowborn release APK download size without removing features or breaking compatibility. The current universal APK is ~79 MB, with ~63 MB coming from uncompressed native libraries duplicated across `arm64-v8a` and `armeabi-v7a`.

## Goals

- Cut the primary arm64 download below ~35 MB.
- Keep all existing features and both supported ABIs.
- Publish a universal fallback for unusual devices.
- Keep release verification through the existing GitHub Actions workflow.

## Non-goals

- Removing or replacing features or native dependencies (Discord, WebGPU, image decoder, Conscrypt, KAD, Flare).
- Dropping 32-bit support.
- Changing R8/obfuscation rules or resource shrinking behavior.
- Adding Play Store App Bundle distribution.

## Anti-goals

- Shipping an APK missing required native libraries.
- Breaking installation or updates on arm64 or armeabi-v7a devices.
- Hiding version or signing regressions.

## Approaches considered

1. **ABI splits + compressed native libraries (chosen).** AGP emits arm64-v8a, armeabi-v7a, and universal APKs; native libraries are stored compressed. Expected sizes: arm64 ~32 MB, armeabi-v7a ~30 MB, universal ~46 MB. Download is minimized while installed size on arm64 stays below the current 79 MB APK (roughly ~70 MB with extracted libraries).
2. **ABI splits without compression.** Simpler and fastest install/startup, but arm64 remains ~53 MB.
3. **Compress only the universal APK.** One ~46 MB file, but installed storage balloons to roughly ~110 MB on modern phones. Rejected.

## Design

- `app/build.gradle.kts`:
  - Enable ABI splits for `arm64-v8a` and `armeabi-v7a`, with a universal APK enabled.
  - Enable compressed native library packaging via `packaging.jniLibs.useLegacyPackaging = true`.
  - Bump `versionCode` to 19 and `versionName` to `1.3.0-beta-6`.
- `.github/workflows/android-release.yml`:
  - Publish:
    - `Flowborn-release.apk` — arm64-v8a (main download)
    - `Flowborn-release-armeabi-v7a.apk` — 32-bit devices
    - `Flowborn-release-universal.apk` — fallback with both ABIs
  - Upload all three as workflow artifacts and attach all three to the GitHub release.
- `README.md` and `CHANGELOG.md`: document the split APKs and `v1.3.0-beta-6`.

## Verification

- Tag `v1.3.0-beta-6` and wait for the GitHub Actions release workflow to succeed.
- Download all three assets and verify:
  - package name, `versionCode 19`, `versionName 1.3.0-beta-6`
  - valid APK signatures
  - each split contains only its expected ABI and required native libraries
  - universal contains both ABIs
  - reported sizes and SHA-256 checksums
- Confirm the workflow completed and the GitHub release exists as a prerelease.
