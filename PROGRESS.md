# Performance pass progress

Work is on branch `liquid-glass`. One commit per numbered section, in order. This file records what was changed, what was skipped, and a phone checklist.

## 1. Settings storm

- Split the settings collectors in `AppVm.kt` by key groups:
  - `PrayerKeys`, `WidgetKeys`, and all other settings.
- Local hue state in `Settings.kt` is saved on release.
- `WidgetUpdater.updateAll` now checks that the widget is actually placed before calling its update.

## 2. Player

- Tick lifecycle in `AyahPlayer.kt` / `Player.kt`: stop the tick when paused/inactive/seeking; resume and refresh position after seek.
- Position reads are isolated to the progress bars.
- Reciter recitation timings are cached on disk (`QuranRepo.kt`, initialized in `NaseemApp.onCreate`).

## 3. Qibla

- Sensor registration is tied to lifecycle resume/pause; `SENSOR_DELAY_UI` used.
- Heading is stored in state and read in the compass draw/`graphicsLayer`; heading text is isolated.
- Compass dial and FACING/QIBLA tiles are solid; no nested glass.

## 4. Home/Sky

- Clock cadence split in `Common.kt`: minute clock for dates/times, whole-second clock only inside visible countdowns.
- Clocks stop while the screen is not resumed.
- `SkyCanvas` uses `drawWithCache` for static gradients/paths; stars are drawn in their own layer.
- Reduced motion / system animation off makes the sky and onboarding animation static.
- Countdown-only recomputation was moved into Home/Fasting countdown children.

## 5. Quran

Part 1 (committed):
- `MushafRepo` now keeps a small LRU (6 pages) of parsed `MPage` objects; parsing still runs off the main thread.
- Mushaf pager uses `beyondViewportPageCount = 0`; neighbouring page data is prefetched when the settled page changes.
- Highlight invalidation is isolated to the affected line/ayah:
  - Printed pages (`ReadingPage`, `MushafPageView`) now render per-line composables that derive highlight state from the player and selection state.
  - `ArabicChunk` and `TranslationChunk` build an `AnnotatedString` layout that does not depend on the highlight; highlights are drawn behind the laid-out text using range boxes from the existing `TextLayoutResult`.

Part 2 (skipped): replacing the per-word `Text` nodes in the printed pages with one text layout per line plus hit-testing. This was not done because it would require reimplementing Arabic shaping, justification, long-press target mapping, and accessibility over `AnnotatedString`/`TextLayoutResult`, and without a local Kotlin/Android toolchain it could not be compile- or behavior-verified. The current per-line isolation already stops the layout from being invalidated by highlight changes.

## 6–8

Not implemented in this pass. Sections 6 (stable list keys/contentType, quote parsing and avatar decode off the main thread, reciter list loading order, deferred initial widget refresh), 7 (adaptive `AppPane`/`GlassTier` and the Appearance setting), and 8 (device refresh-rate mode requests) were not attempted. No local JDK/Gradle/Android SDK is available, so those changes could not be compile-verified; they are listed here to keep the plan explicit.

## Phone checklist

- Settings: changing hue does not trigger the full settings update storm; widgets update only when required.
- Player: pause stops the tick; seek resumes and updates the position; progress bars read position only while visible.
- Qibla: heading updates on resume; compass dial is solid and has no nested glass.
- Home/Sky: countdown numbers tick every second only in the visible countdown; dates and times update once a minute; sky is static when system animations are off.
- Quran/Mushaf: adjacent pages pre-load without blank flash; moving the recitation highlight only invalidates the line/ayah it touches; per-word taps, long-press tips, and accessibility labels still work.
- Adaptive glass: list rows, Quran text, search results, and the compass are not glass; Lite/Flat transitions are short fades without an outgoing glass layer.
- Refresh rate: the app requests the highest display-supported rate at the current resolution and respects battery saver/display animation settings.

No FPS gains are claimed; this pass is performance-structure work only.
