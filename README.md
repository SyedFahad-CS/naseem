# Naseem

**A free, open-source Islamic app for Android.** Prayer times, Qibla, Quran, adhkar, duas, tasbeeh, Hijri calendar, Suhoor & Iftar, Zakat, daily quotes, and home-screen widgets.

No ads. No accounts. No tracking. Not for sale.

![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)
![Platform: Android](https://img.shields.io/badge/platform-Android-3ddc84.svg)
![UI: Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285f4.svg)
![Core: Rust](https://img.shields.io/badge/core-Rust-orange.svg)

> **Status:** active development, pre-release (`5.0.0`). The Rust core has a parity test suite, and CI builds a debug APK. Release builds are currently debug-signed; add your own signing key before distributing a release.

## Features

### Prayer & Qibla
- Prayer times calculated **offline** by the Rust core (`core-rs/`) using the PrayTimes formulation.
- **13 calculation methods**, plus an automatic method chosen from your coordinates; everything is overridable.
- Hanafi or standard Asr, high-latitude rules (none, middle of night, one seventh, angle-based, plus polar fallback), elevation-adjusted horizon, and per-prayer minute adjustments.
- Qibla compass and distance to the Kaaba.
- Live sky on Home that follows the local prayer schedule.
- Optional prayer reminders and Hijri occasion reminders.

### Quran
- Surah list, search, Juz index, bookmarks, and Hifz memory with review sessions.
- Verse-by-verse reading with up to three translations, tafsir, word-by-word view, and adjustable text size.
- Mushaf page reading: Uthmani Madani pages (604, with per-page QCF fonts), Indo-Pak 604-page, 15-line, and 16-line editions, zoom, tajweed colours, and ayah-per-line layout.
- Recitation with multiple reciters, ayah skip, sleep timer, word tap/highlight and per-word audio clips.
- Download the Quran text and Mushaf pages for offline use.

### Worship & knowledge
- **Adhkar** with counters and haptics.
- **Tasbeeh** with presets, targets, and home-screen widget support.
- **Dua library** with categories, search, favourites, and Suhoor/Iftar duas.
- **Hadith library** from HadeethEnc (Arabic, English and Urdu, online).
- **Hijri calendar** with Islamic occasions and optional reminders.
- **Suhoor & Iftar** times and live countdowns.
- **Zakat calculator** (a simple 2.5% estimate, not a full fiqh engine).
- **Daily quotes** with source and grade.

### Widgets
Glance home-screen widgets for next prayer, Suhoor & Iftar, daily quote, Salah countdown, Tasbeeh, Hijri date, and custom user-composed widgets.

### Feel
- Monochrome graphite/paper design with an optional accent, AMOLED black, light/dark/system themes, and a custom hue.
- Floating LiquidDroid glass dock with a moving lens and scroll-collapse behaviour.
- LiquidDroid glass controls (buttons, chips, switches, sliders, top-bar actions, dialogs and bottom sheets) with the app's own palette.
- Per-word and lifecycle-safe player state shared across screens.

## Architecture

| Layer | Technology | Notes |
|---|---|---|
| Logic core | Rust (`core-rs/`, std only) | Prayer times, Qibla, automatic method. Exposes a C ABI and JNI; only ints and doubles cross the boundary. |
| UI | Kotlin + Jetpack Compose | Material 3, custom palette and glass components. |
| Widgets | Jetpack Glance + RemoteViews | Seven widget types, including a configurable custom widget. |
| Storage | DataStore, SharedPreferences, on-device files | Settings and bookmarks; Quran, Mushaf and audio caches. |
| Bundled content | JSON + fonts in `app/src/main/assets/` | Adhkar, duas, quotes, occasion calendar, Indo-Pak fonts. |

### Prayer engine

The Rust crate `naseem-core` implements prayer times and Qibla calculation with no external crates. It is compiled for Android with `cargo-ndk` and loaded through `app.naseem.core.Native`. The golden test suite checks ~770 parity vectors against the original JavaScript engine, plus behaviour tests in `core-rs/tests/`.

```bash
cd core-rs
cargo test --release
```

## Repository layout

```
.
├── app/                    Android app (Kotlin, Compose, Glance)
│   └── src/main/
│       ├── java/app/naseem/
│       │   ├── core/       Rust bridge and prayer models
│       │   ├── data/       repositories, settings, content, caching
│       │   ├── location/   device location and city search
│       │   ├── notify/     prayer and occasion reminders
│       │   ├── player/     Quran audio and ambient playback
│       │   ├── ui/         theme, shell, reusable components
│       │   ├── ui/screens/ feature screens
│       │   └── widget/     home-screen widgets
│       ├── assets/         bundled JSON content and fonts
│       └── res/            launcher, widget and notification resources
├── core-rs/                Rust prayer/Qibla core + tests
├── experiments/            isolated prototypes (not part of the main app build)
├── .github/workflows/      CI: Rust tests + Android debug APK
├── PARITY.md               web-app → Android porting notes
└── LICENSE                 GPL-3.0
```

## Build

### Requirements

- **JDK 21**
- **Android SDK** with platform **37.1** (`compileSdk = 37.1`, `targetSdk = 35`, `minSdk = 31`) and the Android NDK
- **Gradle 9.6.0** via the committed wrapper (`./gradlew`)
- **Rust** (stable) with the Android targets and `cargo-ndk`
- The LiquidDroid Compose bundle is vendored under `vendor/liquiddroid/` and ships native libraries for **arm64-v8a** only; the app is filtered to that ABI.

### Build the Rust core and debug APK

```bash
# 1. Build the native core for Android (arm64-v8a)
cd core-rs
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
cargo ndk -t arm64-v8a \
  -o ../app/src/main/jniLibs build --release

# 2. Build the app
cd ..
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. The `app/src/main/jniLibs/` output is git-ignored.

The real build path is GitHub Actions: push to `main` or `liquid-glass`, or run [`.github/workflows/android.yml`](.github/workflows/android.yml) manually. It runs the Rust tests, builds the arm64 core, and uploads the debug APK artifact.

## Data and online services

Prayer times and Qibla work completely offline. Everything below is optional and only used for the relevant feature:

| Service | Used for |
|---|---|
| [Open-Meteo](https://open-meteo.com/) | City search (coordinates, elevation, time zone) |
| [alquran.cloud](https://alquran.cloud/) | Quran surah and page text |
| [Quran.com](https://quran.com/) | Translations, tafsir, search, recitations, word timings, Mushaf pages and QCF fonts |
| [HadeethEnc](https://hadeethenc.com/) | Hadith library |
| [Naseem public feed](https://github.com/midhT/Naseem-public) | Optional dua library updates |

Quran text, recitations and Mushaf pages are cached on the device. The first load of certain Quran features needs an internet connection.

## Known limitations

- **Content review:** Adhkar, duas, quotes and occasion descriptions include sources and grades where available, but have **not had scholarly review**. Prayer times are a calculation, not a ruling; check against your local authority.
- **Occasion calendar:** Occasions come from the bundled ShiaCal calendar for **1448–1450 AH (June 2026 – May 2029)**. Outside that range they repeat by Hijri date and are approximate.
- **Audio:** There is no background adhan audio yet; reminders are notifications. The Quran player is an in-process `MediaPlayer` with no foreground service or lock-screen controls, so Android may stop playback when the app is in the background.
- **Widgets:** Widgets refresh on schedule, after prayer alarms, and when settings change — not every minute.
- **Glass effect:** Cards and list rows intentionally stay solid Material surfaces so scrolling stays fast. Controls, the navigation dock, bottom sheets and the player use LiquidDroid glass. LiquidDroid 0.4.0 requires Android 12+, compile SDK 37.1 and arm64-v8a; its native bundle only provides live sampling on supported arm64 devices.
- **Signing:** Release builds are debug-signed until you add your own key. **Never commit keystores or `local.properties`.**

## Licence

Naseem is licensed under the **GNU General Public License v3.0** — see [`LICENSE`](LICENSE).

Glass controls, the navigation dock, bottom sheets and player controls use the vendored [LiquidDroid](https://github.com/NiladriHazra/LiquidDroid) Compose bundle (Apache-2.0); keep `vendor/liquiddroid/` and its notices intact.

Bundled fonts and content retain their original terms:

- **AlQuran IndoPak** — QuranWBW / Ayman Siddiqui
- **Mehr Nastaliq Web** — CSaLT, ITU Punjab (CC BY 4.0)
- **sura_names** — bundled font (origin/licence to be documented)
- **ShiaCal** — occasion calendar data
- **Quran.com / alquran.cloud / HadeethEnc / Open-Meteo** — online data providers

## Credits

Built with love by **Mir Midhat ul Ahad**.

- [LiquidDroid](https://github.com/NiladriHazra/LiquidDroid) (Niladri Hazra, Apache-2.0) — glass controls, navigation dock, bottom sheets, player controls and app host
- [Quran.com](https://quran.com) and [alquran.cloud](https://alquran.cloud) — Quran text, translations, tafsir, search, recitations and timings
- [HadeethEnc](https://hadeethenc.com) — hadith
- ShiaCal — Hijri occasion calendar data
- The original Naseem web app, which this app grew out of

See [`PARITY.md`](PARITY.md) for how the Android app maps back to the web app.
