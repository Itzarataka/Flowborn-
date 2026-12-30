# Smart Panels Design

Date: 2026-12-30
Status: Proposed

## Intent

Make manga and manhwa panels readable on phone screens without manual pinch-zooming: detect panels automatically on each page and step through them one at a time with animated zoom, similar to Mihon/Tachiyomi panel-by-panel reading.

## Goals

- Add an opt-in **Smart Panels** toggle in Reader Settings.
- Automatically detect panels on manga and tall manhwa pages, offline and on-device.
- Traverse panels in the reader's reading direction and auto-zoom each panel into view.
- Preserve manual pinch/pan when Manual Zoom is enabled.
- Fall back to normal page display/navigation when detection is not confident.
- Keep existing reader layouts unchanged when Smart Panels is off.
- Keep page loading fast and avoid new heavy dependencies.

## Non-goals

- No ML model or TFLite/LiteRT runtime.
- No server-side preprocessing, page splitting, or new storage format.
- No manual panel editing UI.
- No changes to light-novel reading.
- No changes to existing layouts/controls when Smart Panels is off.

## Approaches Considered

1. **On-device classic detector in pure Kotlin (selected)** — downsample the page, analyze grayscale gutters/contours into panel rectangles, order them by reading direction, and animate a Compose zoom transform. Offline, dependency-free, small APK impact, background detection, safe whole-page fallback. Limitation: heuristic detection can merge/split unusual art.
2. **On-device ML detector (LiteRT/TFLite YOLO)** — more accurate on complex/borderless pages, but adds model and runtime size, slower inference, and model maintenance. Rejected for this pass.
3. **Preprocessing pages into panel images** — changes source/cache/storage behavior and webtoon continuity. Rejected.

## Behavior

### Setting and persistence

- `ReaderSettings.smartPanels: Boolean = false` persisted in DataStore as `reader_smart_panels`.
- Reader Settings shows a "Smart Panels" switch with helper text explaining automatic panel detection and zoom. It is ignored for novel content.
- When enabled, the reader uses a page-at-a-time Smart Panel view regardless of the image layout:
  - Paged layouts determine horizontal vs vertical page transitions and LTR/RTL or TTB/BTT reading order.
  - Continuous Strip enters page-at-a-time Smart Panel reading while enabled; turning the toggle off restores the strip.
  - Dual-page spread pairing is suspended while Smart Panels is on.

### Panel navigation

- Each page loads normally. Panel detection runs in the background; when it completes with two or more plausible panels, the first panel in reading order is auto-focused with a short zoom animation.
- Reading direction controls navigation:
  - RTL: next zone is the left side; panels ordered rows top-to-bottom, right-to-left.
  - LTR: next zone is the right side; panels ordered rows top-to-bottom, left-to-right.
  - TTB vertical: next zone is the bottom; panels ordered top-to-bottom.
  - BTT vertical: next zone is the top; panels ordered bottom-to-top (reversed vertical).
- Tapping the trailing zone (or volume-button "next" when enabled) moves to the next panel; from the last panel it advances to the next page and auto-focuses its first panel.
- Tapping the leading zone (or volume-button "previous") moves to the previous panel; from the first panel it returns to the previous page and focuses its last panel.
- Center taps toggle the HUD as before.
- Page swipes still turn whole pages (when not manually zoomed inside a panel) and the new page auto-focuses its first panel.
- If the page has fewer than two confident panels:
  - Normal aspect pages show fitted as a whole page with normal page turns.
  - Very tall strip-like pages without detected gutters are stepped in viewport-sized vertical slices so they stay readable instead of shrinking.
- Manual pinch/pan remains available when Manual Zoom is enabled. Navigating to a panel ends manual zoom and animates to that panel. Smart-panel taps do not wait for a double-tap timeout; double-tap remains a manual-zoom-only behavior outside Smart Panels.
- HUD, chapter switching, progress saving, source switching, and novel behavior are unchanged.

### Detection

- Pure Kotlin detector (`domain/panel`, unit-testable without Android):
  - Input: grayscale image, bounded to at most ~768 px on the long edge.
  - Strategy 1: adaptive ink/paper threshold plus border-connected background flood fill to find framed/content regions bounded by gutters.
  - Strategy 2: recursive vertical/horizontal gutter splitting for borderless/framed pages where connected components are insufficient.
  - Filter implausible fragments, merge near-duplicates, clamp to page bounds; require at least two panels to activate panel stepping.
- Android adapter: Coil loads a small bitmap for detection off the main thread; normalized panel rectangles are cached in memory per page URL. Detection is prefetched for the current page and immediate neighbors.
- Reading order uses recursive XY-cut over panel rectangles (split on horizontal/vertical gutters, direction-aware), with row-major fallback.

### Zoom transform

- Panel rectangles are normalized `[0,1]` and mapped through the page's displayed fit rect in the viewport.
- Target scale/offset centers the panel with a small margin; clamp uses actual scaled content bounds (including letterboxing) rather than viewport-only bounds.
- Transform state animates with the existing reduced-motion check; interactions remain immediate.
- Pure helpers for focus/clamp/order math are unit-tested; existing `ReaderZoom` behavior remains intact.

## Constraints

- Kotlin/Jetpack Compose, Coil 2, minSdk 24, existing offline-first architecture.
- No new dependencies.
- Match existing Flowborn theme/settings patterns and AGENTS.md (minimal, verified, no dead/fake features).
- Tests run with Java 21 and local aapt2 override used by the project environment.

## Verification

- Unit tests for panel detection fixtures (grids, tall-beside-stacked, borderless/full-bleed fallback, tall strips), reading order (RTL/LTR/vertical), and panel zoom transform/clamping.
- Update ReaderSettings persistence/default tests.
- Run `:app:testDebugUnitTest`, `:app:assembleDebug`, and `:app:assembleRelease`; verify release APK signature and provide artifact path.
