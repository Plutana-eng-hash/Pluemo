# Bundled emulator cores

The Android build workflow compiles these Libretro cores from upstream source for arm64-v8a and packages them into the Pluemo APK:

- Nestopia: https://github.com/libretro/nestopia
- Gambatte: https://github.com/libretro/gambatte-libretro
- mGBA: https://github.com/libretro/mgba
- Snes9x: https://github.com/libretro/snes9x
- Genesis Plus GX: https://github.com/libretro/Genesis-Plus-GX
- Mednafen/Beetle PCE Fast: https://github.com/libretro/beetle-pce-fast-libretro

The LibretroDroid frontend is GPL-3.0: https://github.com/Swordfish90/LibretroDroid
Each core retains its own upstream license. The build workflow records exact source commit IDs and packages the corresponding source snapshot as a separate GitHub Actions artifact. No ROMs, BIOS files, commercial game files, or proprietary firmware are included.
