# Library, Manual Sync, and Reader UI Fixes

## Goal
- Remove the visible trash action from library cards while retaining removal via long-press and the Details bookmark toggle.
- Make tracker sync manual-only from launch/navigation, expose a refresh icon button with progress, last successful sync time, and duplicate-request protection.
- Add a scroll-to-top FAB to the reader settings/quality list that appears only after scrolling down and animates to the top.
- Consolidate reader controls into a responsive floating bottom overlay and remove the redundant in-overlay back button while preserving system back navigation.

## Tasks
1. Add `FlowbornIcons.ArrowUp`; add scrolling FAB state to `ReaderSettingsScreen`.
2. Replace reader top/bottom HUD with one bottom-anchored floating overlay and remove the in-overlay back icon.
3. Remove auto full-sync effects and post-sign-in full syncs; keep manual sync paths.
4. Add `TrackerSyncManager` try-lock duplicate guard and only advance/persist last sync time on successful syncs.
5. Update `LibraryViewModel`/`LibraryScreen`: manual refresh icon button, progress, last successful sync time, long-press remove dialog, and no trash icon on cards.
6. Update Settings copy for manual sync behavior; update changelog/readme.
7. Run Kotlin compile and unit tests locally; build release through GitHub Actions and publish beta.
