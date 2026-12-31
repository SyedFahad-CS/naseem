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

## 6. Lists, startup IO, lazy reciters, deferred widget refresh (`ba367fe`)

- Added `contentType` alongside stable `key` across all `LazyColumn`/`LazyVerticalGrid` `items`/`itemsIndexed` calls (`QuranTranslations`, `LyricsView`, `Player`, `Duas`, `Hadith`, `Quotes`, `QuranExtras`, `QuranSearchScreen`, `Quran`, `QuranMemory`, `QuranReading`, `QuranHome`).
- Quote parsing moved off the main thread (`Content.quotesJson` / synchronized `Content.parseQuotes`, loaded in `AppVm.init` on `Dispatchers.IO`, exposed as `vm.quotes`). `HomeScreen` and `QuotesScreen` read `rememberQuotes(vm)` and `quoteOf(...)` (with `QuotesScreen` header keyed `"header"` and `ArtWidgets.kt` continuing to read `Content.quoteOfDay(context)` inside Glance's suspend `provideGlance`).
- `Profile.kt`: avatar decode moved off the main thread via `produceState` + downsampled `decodeAvatar`, photo picker save moved to `Dispatchers.IO`. Fixed smart-cast on delegated `bmp` property (`val b = bmp`).
- Reciter list loading deferred to `AppVm.ensureReciters()` on first use in `Quran`, `QuranHome`, `QuranMemory`, `QuranMushaf`, `QuranReading`, `ReadingSheet`, `Settings`, and `FullPlayer` (`MainActivity`).
- Initial widget refresh now awaits `firstFrame` (signaled by `NotifyFirstFrame` `OnPreDrawListener` in `MainActivity.Root`) and runs `WidgetUpdater.updateAll` on `Dispatchers.IO`.
- Also fixed during finishing pass: `Content.quotes(ctx)` passed `JSONObject` instead of `String` to `parseQuotes`, `AppVm.init` launched quote parsing on default `Main.immediate` instead of `Dispatchers.IO`, `Home.kt` dropped `val p = LocalPalette.current` and had redundant same-package imports.

## 7. Adaptive glass (`3b9a9ca`)

- Added `GlassTier` (`Full` / `Lite` / `Flat`), `LocalGlassTier`, `glassTier(appearance, glassControls)`, `ProvideGlassTier`, and `AppPane` in `app/src/main/java/app/naseem/ui/GlassTier.kt`.
  - `AppPane` forwards optional `recipe: GlassRecipe?` to `LiquidPane` in `Full` tier (preserving `MiniPlayer`'s `GlassRecipe.RegularMedium`) and delegates to `FlatCard(..., padding = PaddingValues(0.dp), shape = shape)` in `Lite`/`Flat` tiers so shapes match and padding is never doubled.
- Extended `FlatCard` in `Common.kt` with an optional `shape: Shape = CardShape` parameter.
- Added `Keys.GLASS_APPEARANCE` (`intPreferencesKey("glass_appearance")`) and `UserSettings.glassAppearance: Int = 0` (`0` System/Auto following `glassUi`, `1` Full, `2` Reduced).
- Added a **Glass appearance** chip row (`System` / `Full` / `Reduced`) in `Settings.kt` under Appearance.
- Wired `ProvideGlassTier(tier)` inside the single `LiquidGlassHost` in `MainActivity.kt` (keeping `LiquidScaffold`/`LiquidDock` and `vendor/liquiddroid` untouched).
- Replaced all direct `LiquidPane(` calls outside `GlassTier.kt`:
  - List rows, Quran text cards, and search results use `FlatCard` directly (`QuranSearchScreen` hit rows, `QuranHome` surah/juz/page chunk rows, `QuranMemory` surah rows and review card, `QuranExtras` tafsir card / `BookmarkRow` / saved page rows, `Hadith` reading card).
  - Remaining static panes and floating chrome use `AppPane`.
- `AnimatedContent` screen transitions use a short Compose-only fade (`160 ms` in / `90 ms` out) on `Lite`/`Flat` tiers instead of the slide transition.

## 8. Refresh rate mode and animation gating (`21c00c0`)

- Added `animatorDurationScale(ctx)` helper in `Common.kt` and updated `rememberAnimationsEnabled()` to re-read it on resume so toggling system animations takes effect without restarting the app.
- Added `MainActivity.updatePreferredRefreshRate()` (called in `onCreate` and `onResume`) using `display.supportedModes` filtered to the current physical resolution and setting `window.attributes.preferredDisplayModeId` (only when changed). Leaves the system default (`0`) when `PowerManager.isPowerSaveMode` is active or `ANIMATOR_DURATION_SCALE <= 0f`.
- Gated `MainActivity` `AnimatedContent`/`AnimatedVisibility` transitions and `Qibla.kt` alignment glow animation on `rememberAnimationsEnabled()` (without double-scaling Compose's built-in `MotionDurationScale`).
- Verified existing `Sky.kt` and `Profile.kt` animations already use time-based `tween` specs and are gated by `rememberAnimationsEnabled()`.

## Build / verification status

- No local JDK, `kotlinc`, Gradle, or Android SDK is installed in this environment (`JAVA_HOME` and `ANDROID_HOME` unset; nothing in `/usr/lib/jvm`, `/opt/android*`, or `~/Android/Sdk`), so `./gradlew` could not be run here.
- Verified with static checks across all 65 Kotlin files in `app/src/main/java`: 0 bracket/string/comment balance errors, 0 duplicate imports, 0 remaining direct `LiquidPane` calls outside `GlassTier.kt`, and `key` + `contentType` present on all `items`/`itemsIndexed` call sites.

## Phone checklist

- Settings: changing hue does not trigger the full settings update storm; widgets update only when required; switching Glass appearance between System, Full, and Reduced updates cards live.
- Player: pause stops the tick; seek resumes and updates the position; progress bars read position only while visible; MiniPlayer keeps its look on Full and renders solid on Reduced/Flat.
- Qibla: heading updates on resume; compass dial is solid and has no nested glass; alignment glow snaps when animations are off.
- Home/Sky: countdown numbers tick every second only in the visible countdown; dates and times update once a minute; sky is static when system animations are off; Quote of the day appears once parsed without blocking first frame.
- Quran/Mushaf: adjacent pages pre-load without blank flash; moving the recitation highlight only invalidates the line/ayah it touches; per-word taps, long-press tips, and accessibility labels still work; reciters load when opening Quran/Settings/Player.
- Adaptive glass: list rows, Quran text, search results, and the compass are always solid (`FlatCard`); Lite/Flat transitions are short fades without sliding; `GlassTier.Full` preserves `LiquidPane` styling.
- Refresh rate: on a 90/120 Hz display with battery saver off and animations on, the app requests the highest supported rate at the current resolution; with battery saver on or animations off, it leaves the system default alone.
- Widgets & startup: initial widget refresh runs after the first frame is drawn; quote widget still renders daily quote.
- Profile: avatar decodes off the main thread without jank and picking a new photo saves cleanly in the background.

No FPS gains are claimed; this pass is performance-structure work only.
