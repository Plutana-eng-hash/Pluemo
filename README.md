# Pluemo

Pluemo is a dark, mobile-first Android retro-game library and homebrew discovery/download shell built with Kotlin and Jetpack Compose.

> **Current status:** Pluemo imports and organizes user-selected game files, offers an HTTPS downloader for creator-authorized ROM files, tracks downloads, and records diagnostics. It uses the installed RetroArch Android app as its external emulator runtime; it does not bundle RetroArch or its cores. No game ROMs, BIOS files, proprietary firmware, or copyrighted game assets are bundled.

## Features

- Dark Compose interface with Home, Games, Store, and More navigation; diagnostics and settings live under More.
- Console catalogue for NES, Game Boy/Color, GBA, SNES, Mega Drive/Genesis, Master System, Game Gear, PC Engine, PlayStation, Nintendo 64, Atari 2600/7800/Lynx, WonderSwan, Neo Geo Pocket, ColecoVision, MSX, and Virtual Boy.
- Searchable game library with live title/console filtering, Android document picker import, persistable URI access, duplicate checks, supported-extension checks, and a 512 MiB limit.
- Homebrew discovery links to itch.io's homebrew tag and RetroSouls.
- Direct HTTPS ROM file downloads through Android DownloadManager. The user must affirm they have download/use permission. Completed files are copied into Pluemo's private storage and added to the library when the user selects **Check downloads & add completed games**.
- Download queue tracking, failed/pending/completed reporting, and download/import diagnostics.
- Debug console with up to 500 recent events, Android logcat output, and a **Copy all logs** action.
- Android Back navigation returns to Home, then shows an exit confirmation. Settings also has an explicit Exit app action.
- Play handoff for NES, Game Boy, GBA, SNES, Mega Drive, Master System, Game Gear, and PC Engine through mapped RetroArch cores.
- GitHub Actions runs unit tests and Android lint, builds debug and release variants, and uploads APKs with SHA-256 checksums.

## Important emulator limitation

**Pluemo uses RetroArch as an external runtime.** Install RetroArch separately, open it, and install the required core through **Online Updater → Core Downloader**. Pluemo then copies the selected ROM into shared Downloads/Pluemo storage and starts RetroArch's Android activity with the ROM path and mapped core path. Actual launch depends on the selected core being installed, RetroArch storage access being granted, and the ROM being compatible. Pluemo does not silently install third-party APKs or place executable core libraries inside another app's private sandbox.

| System | File catalogue | Runtime |
|---|---|---|
| NES, GB/GBC, GBA, SNES, Mega Drive, Master System, Game Gear, PC Engine | Extension recognition + RetroArch handoff | External RetroArch core required |
| PlayStation, N64, Atari, Lynx, WonderSwan, Neo Geo Pocket, ColecoVision, MSX, Virtual Boy | Extension recognition where listed | No launch mapping yet |

The catalogue is not a claim of complete format compatibility. Generic .bin and .iso files are intentionally rejected because they are ambiguous. The importer does not inspect ROM headers, checksums, region, integrity, BIOS requirements, multi-file disc sets, or copyright status.

## Store and legal use

The Store is a downloader and discovery interface, not a host for commercial ROM dumps. It provides:
- [itch.io homebrew discovery](https://itch.io/games/tag-homebrew)
- [RetroSouls developer site](https://retrosouls.net/)
- A direct HTTPS download field for a file whose creator or rights holder has authorized the download and intended use.

Before downloading, verify the specific creator, platform, license, and distribution terms. “Homebrew”, “free”, old, or no longer sold does not by itself establish permission. Owning a cartridge/disc does not automatically authorize downloading a third-party ROM copy. Pluemo does not provide links to unauthorized commercial game collections.

The direct downloader accepts HTTPS URLs with a recognized file extension, queues the transfer with Android DownloadManager, and stores completed files in app-private storage. It does not crawl third-party sites, bypass paywalls, or scrape ROM archives.

## Diagnostics and exit behavior

The Debug tab captures app start, import, removal, download queue/completion/failure, launch test, and exit confirmation events. Use **Copy all logs** to copy a diagnostic bundle to the clipboard. Logs are local to the current app process and are not uploaded automatically.

Pressing Android Back:
1. Closes an open game details dialog.
2. Returns from a secondary tab to Home.
3. At Home, shows an Exit Pluemo? confirmation with Stay and Exit app actions.

## Architecture and legal emulator integration

- ConsoleCatalog is the single source of truth for extension-to-system mapping.
- MainActivity contains Compose destinations, download management, import workflow, and debug events.
- Android Storage Access Framework is used for user-selected local files; broad storage permissions are not requested.
- Pluemo currently uses RetroArch's documented Android activity extras (ROM and LIBRETRO). RetroArch and the matching core must be installed separately. The Android app package and core path follow Libretro's official Android instructions.

The [Libretro license overview](https://docs.libretro.com/development/licenses/) notes that the Libretro API is MIT-licensed, RetroArch is GPLv3, and individual cores have their own licenses, including some non-commercial licenses. Pluemo has not bundled a core because a usable, license-reviewed Android integration has not yet been implemented or tested.

## Build locally

Requirements: JDK 17, Android SDK platform 35, build-tools 35.0.0, and Gradle 8.9.

Run:
```bash
gradle testDebugUnitTest
gradle lintDebug
gradle assembleDebug
gradle assembleRelease
```

APK outputs:
- Installable debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`

The release variant is currently unsigned. Sign it with your own protected release key before distributing it as an installable production update. Never commit signing keys or passwords.

## GitHub Actions APKs

1. Open the [Actions tab](https://github.com/Plutana-eng-hash/Pluemo/actions).
2. Open the latest successful **Android APK** run.
3. Download the `pluemo-android-apks` artifact.
4. Extract `Pluemo-debug.apk` to install the debug build, or use `Pluemo-release-unsigned.apk` as the release build input for your signing process.
5. Verify either APK with the included `SHA256SUMS.txt` file if desired.

The workflow runs on pushes to main/master, pull requests, manual dispatch, and version tags matching `v*`. Artifacts are retained for 30 days.

## Version

1.2.0
