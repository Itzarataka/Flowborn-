# Contributing to Flowborn

Thanks for your interest in improving Flowborn.

## Reporting issues

Report bugs and feature requests through the [GitHub issue tracker](https://github.com/Itzarataka/Flowborn-/issues). Include the app version, Android version, device details, and steps to reproduce when reporting a bug.

## Pull requests

Pull requests are welcome. Keep changes focused, follow the existing Kotlin and Compose style, and describe what changed and how it was tested.

Before opening a pull request:

```bash
./gradlew testDebugUnitTest
./gradlew :app:assembleDebug
```

## Branding and links

Flowborn is its own application. Do not add third-party app branding, social links, donation links, or project-update links to the user interface, resources, or documentation. Preserve license notices for third-party components.

## Translation

Base English strings are managed in `i18n/src/commonMain/moko-resources/base/`. Locale translations live in sibling folders under `i18n/src/commonMain/moko-resources/`. Keep brand names consistent as `Flowborn` and do not add third-party links or support references.
