# Bundled emulator cores

The Android build workflow compiles these cores from upstream source for arm64-v8a:

- Nestopia (NES): https://github.com/libretro/nestopia
- Gambatte (Game Boy / Color): https://github.com/libretro/gambatte-libretro
- mGBA (Game Boy Advance): https://github.com/libretro/mgba
- Mednafen Supafaust (SNES): https://github.com/libretro/supafaust
- BlastEm (Mega Drive / Genesis, Master System, Game Gear): https://github.com/libretro/blastem
- Gearsystem (Master System / Game Gear): https://github.com/drhelius/Gearsystem
- Mednafen/Beetle PCE Fast (PC Engine): https://github.com/libretro/beetle-pce-fast-libretro

Genesis Plus GX and Snes9x are intentionally not bundled: their Libretro versions are listed as non-commercial by the Libretro project. Pluemo instead uses redistributable alternatives for those systems.

The LibretroDroid frontend is GPL-3.0: https://github.com/Swordfish90/LibretroDroid
Each core retains its own upstream license. The build workflow records exact source commit IDs and packages matching source snapshots in the source artifact. No ROMs, BIOS files, commercial game files, or proprietary firmware are included.
