# Pluemo

Pluemo is a mobile-first Android retro-game library and emulator discovery shell built with Kotlin and Jetpack Compose.

> **Important status:** this initial release imports and organizes user-selected game files and identifies common console file extensions. It does **not** contain emulator cores or execute games yet. Play actions explain that limitation. No game ROMs, BIOS files, proprietary firmware, or copyrighted game assets are included.

## Current capabilities

- Dark, responsive Compose interface with Home, Library, and Settings destinations.
- Console catalogue for NES, Game Boy/Color, Game Boy Advance, SNES, Mega Drive/Genesis, Master System, Game Gear, PC Engine, PlayStation, and Nintendo 64.
- User-initiated document import through Android Storage Access Framework; no broad storage permission is requested.
- File-extension identification, unknown-format rejection, persistable URI access, and a 512 MiB import-size guard.
- Local library metadata persistence, empty states, and unavailable-core messaging.
- Touch-control visibility and opacity preferences saved for a future player; not currently connected to game input.
- GitHub Actions unit tests, debug APK assembly, output verification, and artifact upload.

## Emulator support: verified vs planned

| System | Current app status | Notes |
|---|---|---|
| NES, GB/GBC, GBA, SNES, Mega Drive, Master System, Game Gear, PC Engine | Library identification only | File types can be catalogued; no emulator runtime is integrated. |
| PlayStation, Nintendo 64 | Planned | Catalogue entries only; no core or runtime included. |

No emulator integration is currently verified or playable in Pluemo. Console identification does not prove every file variant, dump, peripheral, BIOS, or game is compatible.

## Architecture

- ConsoleCatalog is the single source of truth for console metadata and extension mapping.
- MainActivity contains Compose destinations and presentation.
- Android Storage Access Framework grants access only to user-selected files. URI permissions are persisted for later access.
- Future emulator adapters should declare supported systems, required firmware, license, ABI/NDK requirements, input mapping, and save-state support. Keep native core binaries separate from UI code.

## Legal game files

Pluemo does not distribute ROMs or BIOS files. Import only files you are legally entitled to use, such as:
- Homebrew or freeware games whose creator explicitly authorizes the relevant download and use.
- Public-domain works, where public-domain status has been checked for the applicable jurisdiction.
- Games distributed by their rights holder under a license permitting downloading and use.
- Your own original games or files you are otherwise authorized to possess and use.

A useful discovery starting point is [itch.io's Homebrew tag](https://itch.io/games/tag-homebrew) and its [free homebrew listings](https://itch.io/games/free/tag-homebrew). These are discovery pages, **not a blanket guarantee** that every listed download is a console ROM or rights-cleared for every use. Check the individual creator's page, license, platform, and distribution terms before downloading. Do not assume owning a physical cartridge or disc authorizes downloading a ROM from an unrelated site. Avoid sites offering commercial game dumps without clear rights-holder authorization.

The importer currently recognizes extensions, not internal ROM headers or cryptographic hashes. Generic and ambiguous extensions such as .bin and .iso are intentionally not auto-assigned to a console. A matching extension does not verify authenticity, region, integrity, or legal status. Disc-based games may require multiple companion files and/or firmware; this version does not assemble disc sets or load BIOS files.

## Controls and accessibility

Settings expose on-screen-control visibility and opacity preferences for a future player surface. There is no active gameplay surface, so no touch input is sent to an emulator. The Compose UI uses high-contrast dark surfaces and standard Material touch components. Device landscape orientation is allowed. The navigation fade transition is disabled when Android's system animator duration scale is set to zero.

## Build locally

Requirements:
- JDK 17
- Android SDK with platform 35 and compatible build-tools
- Gradle 8.9

From the repository root:

```bash
gradle testDebugUnitTest
gradle assembleDebug
```

The debug APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

This repository does not currently include the Gradle Wrapper; CI installs Gradle 8.9 explicitly. Generate a wrapper locally with `gradle wrapper --gradle-version 8.9` if desired.

## Download the APK from GitHub Actions

1. Open the [Actions tab](https://github.com/Plutana-eng-hash/Pluemo/actions).
2. Select the latest successful **Android APK** workflow run.
3. Scroll to **Artifacts** at the bottom of the run summary.
4. Download **pluemo-debug-apk** and unzip it to get app-debug.apk.

The workflow runs on pushes to main/master, pull requests targeting those branches, and manual dispatch. It builds an unsigned debug APK; no signing secrets are needed. A release signing workflow can be added later using repository Actions secrets, never committed key material.

## Emulator research and licensing notes

- [Libretro core development overview](https://docs.libretro.com/development/cores/developing-cores/): the libretro API is a C interface for frontend/core separation; a core is a shared library and the frontend owns audio, video, and input callbacks.
- [Libretro licensing overview](https://docs.libretro.com/development/licenses/): the Libretro API is MIT-licensed, while RetroArch is GPLv3; individual cores have their own licenses, and some are non-commercial. Audit each core independently before bundling.
- [RetroArch source repository](https://github.com/libretro/RetroArch): reference frontend, GPLv3. It is not copied or bundled in this app.
- [Android Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files): Android's document picker lets users select files without broad storage permissions.
- [Android Compose setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler): official Compose dependency and compiler setup guidance.
- [itch.io Homebrew catalogue](https://itch.io/games/tag-homebrew): user-submitted homebrew discovery; each game's rights and license still require individual review.

The current app intentionally does not bundle a libretro frontend or core. Although the API is permissively licensed, a usable frontend requires native loading, rendering, audio, lifecycle, input, save-state, ABI packaging, and per-core license/compliance work. That integration has not been implemented or tested on Android devices.

## Version

1.0.0 (initial foundation)
