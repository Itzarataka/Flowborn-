# Changelog

All notable changes to Flowborn are recorded here.

## v1.3.0-beta-1 - 2026-12-30

### Changed

- Rebuilt Flowborn with a new library, sources, downloads, history, reader, and settings experience while keeping the Flowborn name, icons, splash screen, and existing app ID.
- Added support for external source extensions and extension stores.
- Added built-in tracking for AniList, MyAnimeList, and Kitsu, along with additional optional trackers and account management.
- Added expanded backup and restore options covering library entries, categories, reading history, settings, and extension stores.
- Added configurable reader layouts, page transitions, reading directions, themes, and navigation options.
- Updated Flowborn icons, splash screen, About screen, help links, and documentation to Flowborn-only branding.
- Disabled automatic app-update checks and removed third-party support, donation, social, and development links from the user interface.

### Removed

- Removed the previous custom provider dashboard, legacy custom reader and source screens, and Discord Rich Presence integration.

## v1.2.0-beta-6 - 2026-12-30

### Changed

- Removed the trash icon from library cards while keeping removal available by long-pressing a card or using the bookmark action on Details.
- Tracker sync is now manual-only: opening the app, switching tabs, or returning from the background never starts an automatic AniList, MAL, or Kitsu library sync. The Library refresh button shows progress, blocks duplicate requests, and displays the last successful sync time.
- Consolidated reader controls into a responsive floating bottom overlay and removed the redundant in-overlay back button while preserving system back navigation.
- Added a smooth scroll-to-top button to Reader Settings that appears only after scrolling down.

## v1.2.0-beta-5 - 2026-12-30

### Added

- Discord Rich Presence toggle in Settings (enabled by default), persisted with app settings and included in offline backups.

### Fixed

- Discord Rich Presence now publishes directly through Discord's local RPC without waiting for an authenticated Social SDK connection, so reading activity appears in Discord on Android while the Discord app is installed and signed in.

## v1.2.0-beta-4 - 2026-12-30

### Added

- Discord Rich Presence while browsing Flowborn or reading a manga or light novel.

## v1.2.0-beta-3 - 2026-12-30

### Fixed

- Built-in AniList, MyAnimeList, and Discord OAuth client IDs are now always embedded in release APKs, including CI builds, so users never need to enter them manually.

### Included

- Discord account linking from Settings.
- Optional tap-edge page turning that follows reader layout and reading direction.

## v1.2.0-beta-2 - 2026-12-30

### Added

- Optional tap-edge page turning that follows the reader layout and reading direction.
- Discord account linking from Settings using the configured Discord OAuth application ID.

## v1.2.0-beta-1 - 2026-12-30

### Added

- Restored real AniList, MyAnimeList, and Kitsu providers with independent encrypted sessions, per-provider caches, health monitoring, and automatic failover.
- Premium provider switcher panel with logo/name, animated selection highlight, account connection status, login/logout controls, and loading states.
- Full-workspace provider transition: outgoing interface scales down and fades out, incoming interface scales up and fades in with a subtle horizontal slide; respects reduced-motion settings and never recreates the navigation host.
- Real authentication flows: AniList implicit OAuth, MAL OAuth 2.0 + PKCE, and Kitsu direct OAuth sign-in with refresh tokens.
- Two-way tracker sync for library progress, reading status, and scores across connected accounts.
- Offline backup and restore via Android Storage Access Framework for library, reading history, and settings, with safe merge behavior and no account tokens in backups.
- Backup round-trip unit tests.

### Changed

- Provider-aware Home, Discover, Library, Details, Settings, and Reader flows restored on top of the reader/performance fixes.
- Database upgraded to v5 with a non-destructive migration for MAL and Kitsu external IDs.
- Provider switcher and Settings now support in-app public OAuth Client ID entry when build-time IDs are absent.

### Removed

- Firebase/Google cloud auth and Firestore cloud sync remain removed.

## v1.1.0-beta-7 - 2026-12-08

### Added / Upgraded

- Completely rebuilt and repaired the manga reader engine: fully wired all `ReaderSettings` (layouts, directions, dual-page open book spreads, true-colors config, image quality downsampling, spaced pages, wrap images, and skip-JPEG filtering).
- Added robust image loading states with aspect-ratio reservation, interactive tap-to-retry error handling, and intelligent background preloading of adjacent pages.
- Added volume button page navigation support with over-scroll chapter transitions.

## v1.1.0-beta-6 - 2026-12-08

### Changed

- Account connections now open the provider's official authorization page in a Custom Tab and return through the `flowborn://oauth/callback` deep link.
- Users never enter tokens, client IDs, or developer-app settings in the app.
- Added Discord linking with OAuth2 Authorization Code + PKCE (S256, `identify` scope).
- MyAnimeList uses public-client Authorization Code + PKCE (plain); AniList uses its official implicit grant.
- Removed the Kitsu connect flow because Kitsu does not offer a third-party authorization-code or PKCE grant; the app now explains the limitation instead of using an insecure workaround.

## v1.1.0-beta-5 - 2026-12-07

### Changed

- Removed the Spotlight Picks rail from Home.
- Home, Discover, and Library card titles and section headers now ellipsize inside their bounds.
- Cold start no longer downloads inactive provider catalogs, so the active feed and cover art load first.
- Cached feeds stay fresh for 30 minutes, making repeat launches near-instant.
- Card cover art now requests card-sized images to cut image download time.
- Dropped the full-screen blurred backdrop for smoother scrolling.

## v1.1.0-beta-4 - 2026-12-07

### Added

- Authentic AniList, MyAnimeList, and Kitsu provider marks using the official Simple Icons paths.
- Adaptive, monochrome, and legacy launcher icon variants based on the in-app Flowborn mark.
- GitHub release automation now publishes a minified `Flowborn-release.apk`.

### Changed

- Card titles can occupy two lines before ellipsizing, and card metadata is constrained to the card width.
- Home hero status text and actions now shrink safely instead of pushing outside the card.
- Details provider and status rows now ellipsize instead of overflowing.
- Release downloads now point to release APKs rather than debug APKs.

### Fixed

- Fixed manga, manhwa, and light-novel card text escaping card boundaries.
- Fixed uneven poster card heights caused by one-line titles.
- Fixed provider/status text overflowing in the Details header.
- Fixed action buttons overflowing in the Home hero card.

### Removed

- Removed the split category-banner section from Home.
- Removed the unused `CategoryBannerCard` component and its banner strings.
- Removed the old custom provider glyph drawings.

### Verification

- `./gradlew :app:compileDebugKotlin`
- `./gradlew testDebugUnitTest`
- `./gradlew :app:assembleDebug`
- `./gradlew :app:assembleRelease`
- `./gradlew :app:lintDebug`

## v1.1.0-beta-3 - 2026-12-06

### Added

- Reader settings screen with layout, direction, dual-page, color, crop, spacing, screen, volume-button, zoom, data-saver, quality, and JPEG options.
- Pinch-to-zoom support in the chapter reader.
- Kitsu PKCE OAuth sign-in.
- Unit tests for reader settings and reader zoom behavior.

### Changed

- Updated the app version to `1.1.0-beta-3` (`versionCode` 3).
- Refined provider switching and catalog source selection.
