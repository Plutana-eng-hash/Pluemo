# Pluemo

Pluemo is a dark, mobile-first Android retro-game library and homebrew discovery/download app built with Kotlin and Jetpack Compose.

## Built-in emulator

**Supported games run inside Pluemo. No separate emulator APK, external core installer, or manual core download is required.**

Pluemo uses the LibretroDroid Android frontend and packages its own native Libretro core libraries. The Android GitHub Actions workflow fetches and compiles each core from its upstream source repository for arm64-v8a, then packages the resulting shared libraries inside the APK. On first play, Pluemo copies the selected core into its private app storage and starts an in-app player Activity.

| System | Built-in core | Common supported file types |
|---|---|---|
| Nintendo Entertainment System | Nestopia | .nes, .unf |
| Game Boy / Game Boy Color | Gambatte | .gb, .gbc |
| Game Boy Advance | mGBA | .gba |
| Super Nintendo | Mednafen Supafaust | .sfc, .smc, .fig |
| Mega Drive / Genesis | Genesis Plus GX | .md, .gen, .smd |
| Master System | Gearsystem | .sms, .sg |
| Game Gear | Gearsystem | .gg |
| PC Engine / TurboGrafx-16 | Mednafen/Beetle PCE Fast | .pce |

Other systems remain visible in the catalogue for file organization, but are explicitly marked as not yet playable. PlayStation, Nintendo 64, Atari, WonderSwan, Neo Geo Pocket, ColecoVision, MSX and Virtual Boy are not falsely advertised as supported until their cores and requirements are integrated and tested.

### Player features

- In-app OpenGL rendering and audio through LibretroDroid.
- On-screen directional pad and A/B buttons.
- Physical Android gamepad D-pad, face buttons, start/select and analog-left-stick input.
- Low-latency audio preference and device refresh-rate configuration.
- Automatic per-game save-RAM and save-state restore/save on backgrounding.
- Full-screen landscape player with screen kept awake.
- Core extraction into Pluemo's private files directory; no broad storage permission.
- Diagnostics for missing core assets, invalid ELF libraries, missing games, initialization errors and session failures.

The initial bundled core set targets **arm64-v8a**, including modern Samsung phones. Other CPU architectures are not packaged in this build yet.

## App features

- Dark Compose interface with Home, Games, Store and More navigation.
- Console catalogue with explicit built-in versus not-yet-supported status.
- Searchable game library with title/console filtering.
- Android document picker import with persistable URI access, duplicate checks, supported-extension checks and a 512 MiB limit.
- Homebrew discovery links to itch.io's homebrew tag and RetroSouls.
- Direct HTTPS ROM file downloads through Android DownloadManager. The user must affirm they have download/use permission.
- Completed downloads are copied into Pluemo's private storage and added to the library when the user selects **Check downloads & add completed games**.
- Debug console with up to 500 recent events, Android logcat output and **Copy all logs**.
- Android Back navigation returns to Home, then shows an exit confirmation.

## Source and licensing

Pluemo is licensed under GPL-3.0 because it integrates LibretroDroid. The Libretro API is MIT-licensed. The selected core set avoids cores marked non-commercial by Libretro. Each emulator core retains its own upstream license; see [third_party/EMULATOR_SOURCE_LICENSES.md](third_party/EMULATOR_SOURCE_LICENSES.md) and the license files in the generated source artifact.

The core build workflow records the exact upstream source revisions in **EMULATOR_SOURCE_MANIFEST.txt** and uploads a **pluemo-emulator-sources** artifact containing the matching source snapshot. The compiled emulator libraries are included in the APK. Source links and license notices are provided for every bundled core.

No game ROMs, BIOS files, proprietary firmware, or copyrighted game assets are bundled. Some systems or games may require a BIOS or firmware file; Pluemo does not distribute those files. Use only game files and firmware you are legally entitled to use.

Upstream projects:
- [LibretroDroid](https://github.com/Swordfish90/LibretroDroid)
- [Nestopia](https://github.com/libretro/nestopia)
- [Gambatte](https://github.com/libretro/gambatte-libretro)
- [mGBA](https://github.com/libretro/mgba)
- [Mednafen Supafaust](https://github.com/libretro/supafaust)
- [BlastEm](https://github.com/libretro/blastem)\n- [Gearsystem](https://github.com/drhelius/Gearsystem)
- [Mednafen/Beetle PCE Fast](https://github.com/libretro/beetle-pce-fast-libretro)
- [Libretro license overview](https://docs.libretro.com/development/licenses/)

## Store and legal use

The Store is a downloader and discovery interface, not a host for commercial ROM dumps. It provides:
- [itch.io homebrew discovery](https://itch.io/games/tag-homebrew)
- [RetroSouls developer site](https://retrosouls.net/)
- A direct HTTPS download field for a file whose creator or rights holder has authorized the download and intended use.

Before downloading, verify the specific creator, platform, license and distribution terms. “Homebrew”, “free”, old, or no longer sold does not by itself establish permission. Pluemo does not crawl third-party sites, bypass paywalls or scrape ROM archives.

## Diagnostics and exit behavior

The Debug tab captures app start, import, removal, download queue/completion/failure, core extraction, player launch/session errors and exit confirmation. Use **Copy all logs** to copy a diagnostic bundle to the clipboard. Logs are local to the current app process and are not uploaded automatically.

## Build locally

Requirements: JDK 17, Android SDK platform 35, build-tools 35.0.0, Android NDK 27.2.12479018 and Gradle 8.9.

The emulator core build step requires Linux, Git, Bash and the Android NDK:

```bash
bash .github/scripts/build-emulator-cores.sh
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
4. Install `Pluemo-debug.apk`, or sign `Pluemo-release-unsigned.apk` with your own key.
5. The artifact also includes SHA-256 checksums, the emulator source manifest, license notices and the matching emulator source snapshot archive.

The workflow runs on pushes to main/master, pull requests, manual dispatch and version tags matching `v*`. Artifacts are retained for 30 days.

## Version

1.3.0
