# Flowborn Anime Support Implementation Plan

> Scope: native in-app anime browsing, watchlist, episode selection, and playback using Aniyomi-compatible anime extensions. No Animetail branding or visible references. No downloads, tracking, casting, torrents, or FFmpeg-only features in this release.

## Architecture

- **Source API** (`:source-api`): add `eu.kanade.tachiyomi.animesource` package (Aniyomi extensions-lib compatible) and `org.nanohttpd:nanohttpd`.
- **Extension engine** (`:app`): `AnimeExtensionLoader` / `AnimeExtensionManager` load `tachiyomi.animeextension` APKs (shared or private), validate lib versions 14/16/17, and trust signatures against repository signing keys or a user-trusted list.
- **Anime repository** (`:app`): JSON-backed persistent store (file in `filesDir/anime/anime_store.json`) for watchlist entries, episode progress, and watch history. Atomic writes through a mutex + temp-file rename. Testable without Android.
- **Extension repositories**: persisted in `SourcePreferences` string set; default repo
  `https://raw.githubusercontent.com/aniyomiorg/aniyomi-extensions/repo/index.min.json`. Parses legacy `index.min.json` + `repo.json` for available anime extensions, supports add/remove/refresh from the UI. Installs APK privately into `filesDir/animeextensions/<pkg>.apk`.
- **UI** (`:app`):
  - New `Anime` top-level tab in `HomeScreen` with inner tabs: Watchlist, Browse, Extensions.
  - Browse: source picker + search/browse grid.
  - Details: metadata, favorite/watchlist toggle, episode list.
  - Player: Media3 ExoPlayer with hoster/quality selection, subtitle/audio track selection, resume, progress persistence, next episode. Landscape/immersive while active.
- **Navigation**: `AnimeDetailsRoute`, `AnimePlayerRoute` in `AppRoutes.kt` + `AppNavGraph.kt`.
- **DI**: repositories/managers instantiated as Metro `@Inject @SingleIn(AppScope::class)` and exposed via `AppGraph`.

## Steps

1. Add nanohttpd version/catalog entry; copy `animesource` API into `source-api`; compile `:source-api:compileDebugKotlin`.
2. Add anime extension model/loader/manager/preferences + repository index service; unit-test index parsing and JSON anime store.
3. Add `AnimeRepository` (watchlist/episodes/progress/history), `AnimeExtensionManager` (load, trust, install, update, repo management).
4. Add Anime tab, inner tabs, Browse, Details, Player screens and navigation; add i18n strings and icons.
5. Verify with local Gradle compile/unit tests where possible; push branch and verify `:app:assembleRelease` via GitHub Actions; build and publish new beta release.

## Tests

- `:source-api:compileDebugKotlin`
- Unit tests for anime JSON store (watchlist/progress/history round-trip) and anime index parser.
- `:app:compileDebugKotlin` / `:app:testDebugUnitTest` locally where possible.
- GitHub Actions `Android Release Build` on tag: verify APKs, ABIs, signatures, version.
