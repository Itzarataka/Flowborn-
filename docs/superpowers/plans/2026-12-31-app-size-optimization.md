# Flowborn App Size Optimization Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cut the Flowborn APK download size by splitting release APKs by ABI and compressing native libraries, then publish a verified `v1.3.0-beta-6` release.

**Architecture:** AGP emits `arm64-v8a`, `armeabi-v7a`, and universal APKs with compressed native libraries. The GitHub Actions workflow publishes the arm64 APK as the main `Flowborn-release.apk` download, with 32-bit and universal fallbacks.

**Tech Stack:** Android Gradle Plugin 9.5.3 (Kotlin DSL), GitHub Actions, `aapt2`, `apksigner`, `gh` CLI.

**Spec:** `docs/superpowers/specs/2026-12-31-app-size-optimization-design.md`

## Global Constraints

- Keep both `arm64-v8a` and `armeabi-v7a` ABIs and all existing features.
- Main release asset: `Flowborn-release.apk` (arm64-v8a).
- Additional assets: `Flowborn-release-armeabi-v7a.apk`, `Flowborn-release-universal.apk`.
- Version: `versionCode = 19`, `versionName = "1.3.0-beta-6"`.
- Local host is arm64 and cannot execute the x86_64 NDK; release build and runtime artifact verification happen in GitHub Actions.

## Review Focus

- Gradle split output names must match the workflow copy paths; a mismatch fails the release build.
- `Flowborn-release.apk` must contain only `lib/arm64-v8a/` native libraries, including Discord and reader libs.
- `Flowborn-release-armeabi-v7a.apk` must contain only `lib/armeabi-v7a/` libraries; universal must contain both.
- All attachments must be signed and report versionCode 19 / versionName 1.3.0-beta-6.
- Compressed native libraries must still be present and loadable in each split (manifest/packaging not excluding required libs).

---

### Task 1: Configure ABI splits, compressed native libs, and version bump

**Files:**
- Modify: `app/build.gradle.kts`

**Interfaces:**
- Produces release outputs:
  - `app/build/outputs/apk/release/app-arm64-v8a-release.apk`
  - `app/build/outputs/apk/release/app-armeabi-v7a-release.apk`
  - `app/build/outputs/apk/release/app-universal-release.apk`

- [ ] **Step 1: Update `app/build.gradle.kts`**
  - Set `versionCode = 19` and `versionName = "1.3.0-beta-6"`.
  - Add inside `android { ... }`:
    ```kotlin
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }
    ```
  - Add `useLegacyPackaging = true` inside `packaging { jniLibs { ... } }` while preserving the existing `keepDebugSymbols` list.

- [ ] **Step 2: Verify Gradle configuration locally**

Run:
```bash
cd /home/Flowborn && ANDROID_HOME=/opt/android-sdk ANDROID_SDK_ROOT=/opt/android-sdk ./gradlew :app:assembleRelease --dry-run --console=plain
```
Expected: Gradle configuration succeeds and dry-run completes without DSL errors.

- [ ] **Step 3: Commit**
```bash
cd /home/Flowborn && git add app/build.gradle.kts && git commit -m "Split release APKs by ABI and compress native libraries"
```

### Task 2: Update release workflow, README, and changelog

**Files:**
- Modify: `.github/workflows/android-release.yml`
- Modify: `README.md`
- Modify: `CHANGELOG.md`

**Interfaces:**
- Consumes the three APK output names from Task 1.

- [ ] **Step 1: Update `.github/workflows/android-release.yml`**
  - In `Prepare release APK and notes`, copy:
    ```bash
    cp app/build/outputs/apk/release/app-arm64-v8a-release.apk dist/Flowborn-release.apk
    cp app/build/outputs/apk/release/app-armeabi-v7a-release.apk dist/Flowborn-release-armeabi-v7a.apk
    cp app/build/outputs/apk/release/app-universal-release.apk dist/Flowborn-release-universal.apk
    ```
  - Upload artifact path: `dist/Flowborn-release*.apk`.
  - Publish release files:
    ```yaml
    files: |
      dist/Flowborn-release.apk
      dist/Flowborn-release-armeabi-v7a.apk
      dist/Flowborn-release-universal.apk
    ```

- [ ] **Step 2: Update `README.md`**
  - Download section: explain `Flowborn-release.apk` is arm64-v8a (recommended for most phones), `Flowborn-release-armeabi-v7a.apk` is for 32-bit devices, and `Flowborn-release-universal.apk` is the fallback containing both.
  - Build section: note release outputs are the three split APK names.

- [ ] **Step 3: Update `CHANGELOG.md`**
  - Add top section:
    ```markdown
    ## v1.3.0-beta-6 - 2026-12-31

    Reduced release download size by splitting APKs by CPU architecture and compressing native libraries. The main `Flowborn-release.apk` now targets arm64-v8a devices, with separate armeabi-v7a and universal fallback APKs available for older or unusual devices.
    ```

- [ ] **Step 4: Validate files locally**

Run:
```bash
cd /home/Flowborn && git diff --check && grep -n "app-arm64-v8a-release\|app-armeabi-v7a-release\|app-universal-release" .github/workflows/android-release.yml app/build.gradle.kts README.md
```
Expected: no whitespace errors; workflow paths match Gradle split output names.

- [ ] **Step 5: Commit**
```bash
cd /home/Flowborn && git add .github/workflows/android-release.yml README.md CHANGELOG.md && git commit -m "Publish split APKs for smaller downloads"
```

### Task 3: Release and verify `v1.3.0-beta-6`

**Files:**
- Modify: none (release artifacts downloaded into untracked `dist/`)

**Interfaces:**
- Consumes committed changes from Tasks 1–2 and the GitHub release workflow.

- [ ] **Step 1: Push commit and tag**
```bash
cd /home/Flowborn && git push origin main && git tag -a v1.3.0-beta-6 -m "Flowborn v1.3.0-beta-6" && git push origin v1.3.0-beta-6
```

- [ ] **Step 2: Watch the release workflow**
```bash
cd /home/Flowborn && gh run list --workflow=android-release.yml --limit 1 --json databaseId,status,conclusion,headBranch
```
Use the reported run ID with `gh run watch <id> --exit-status --interval 15` until it succeeds.

- [ ] **Step 3: Download and verify all three assets**
```bash
cd /home/Flowborn && rm -f dist/Flowborn-release*.apk && gh release download v1.3.0-beta-6 -p 'Flowborn-release*.apk' -D dist --clobber && ls -lh dist/Flowborn-release*.apk && sha256sum dist/Flowborn-release*.apk
```
Verify each APK with `aapt2 dump badging`, `apksigner verify --verbose --print-certs`, and `unzip -l`:
- All report `versionCode='19'`, `versionName='1.3.0-beta-6'`, package `com.aistudio.flowborn.k9xmq`.
- `Flowborn-release.apk`: has `lib/arm64-v8a/` and no `lib/armeabi-v7a/`.
- `Flowborn-release-armeabi-v7a.apk`: has `lib/armeabi-v7a/` and no `lib/arm64-v8a/`.
- `Flowborn-release-universal.apk`: has both ABIs.
- All three contain `libflowborn_discord.so`, `libdiscord_partner_sdk.so`, `libimagedecoder.so`, and `libkad.so`/`libflare.so` under their supported ABIs.
- Confirm `gh release view v1.3.0-beta-6` shows a prerelease with all three assets.

- [ ] **Step 4: Confirm target size reduction**
  - Report actual sizes vs the previous 83,409,771-byte single APK and confirm the main arm64 APK is substantially smaller.
