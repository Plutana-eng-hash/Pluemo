#!/usr/bin/env bash
set -euo pipefail

ROOT="${GITHUB_WORKSPACE:-$(pwd)}"
TEMP_ROOT="${RUNNER_TEMP:-/tmp}"
WORK="$TEMP_ROOT/libretro-super"
LIBRETRODROID="$TEMP_ROOT/LibretroDroid"
CORE_LIST="nestopia gambatte mgba mednafen_supafaust mednafen_pce_fast gearsystem blastem"
BUILD_LIST="nestopia gambatte mgba mednafen_supafaust mednafen_pce_fast gearsystem"

git clone --depth 1 https://github.com/libretro/libretro-super.git "$WORK"
cd "$WORK"
sed -i 's/^export TARGET_ABIS=.*/export TARGET_ABIS="arm64-v8a"/' libretro-config.sh
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
test -n "$SDK_ROOT"
export ANDROID_NDK_HOME="$SDK_ROOT/ndk/27.2.12479018"
export NDK_HOME="$ANDROID_NDK_HOME"
export PATH="$ANDROID_NDK_HOME:$PATH"
test -x "$ANDROID_NDK_HOME/ndk-build"

./libretro-fetch.sh $CORE_LIST
# Gearsystem lives under platforms/libretro/jni rather than the default jni directory.
sed -i '/if \[ $core = "lowresnx" \]/i\\\tif [ $core = "gearsystem" ]; then path="platforms/libretro/jni"; fi' libretro-build-android-mk.sh
./libretro-build-android-mk.sh $BUILD_LIST

# BlastEm has a dedicated Android NDK make target rather than an ndk-build project.
BLASTEM_NDK_LLVM="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64"
make -C "$WORK/libretro-blastem" -f Makefile.libretro platform=android-arm64 NDK_LLVM="$BLASTEM_NDK_LLVM" ANDROID_API=26 -j2 core
cp "$WORK/libretro-blastem/blastem_libretro_android.so" "$WORK/dist/android/arm64-v8a/blastem_libretro_android.so"

DEST="$ROOT/app/src/main/assets/cores/arm64-v8a"
mkdir -p "$DEST"
for core in $CORE_LIST; do
  file="$WORK/dist/android/arm64-v8a/${core}_libretro_android.so"
  test -s "$file"
  cp "$file" "$DEST/"
done

git clone --depth 1 --branch 0.13.2 https://github.com/Swordfish90/LibretroDroid.git "$LIBRETRODROID"

MANIFEST="$ROOT/EMULATOR_SOURCE_MANIFEST.txt"
{
  echo "Pluemo embedded emulator source manifest"
  echo "Build date: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "libretro-super: $(git -C "$WORK" rev-parse HEAD)"
  echo "LibretroDroid 0.13.2: $(git -C "$LIBRETRODROID" rev-parse HEAD)"
  for core in $CORE_LIST; do
    dir="$WORK/libretro-$core"
    if [ -d "$dir/.git" ]; then
      echo "$core: $(git -C "$dir" rev-parse HEAD)"
    else
      echo "$core: source directory present; git metadata unavailable"
    fi
  done
} > "$MANIFEST"

mkdir -p "$ROOT/build/emulator-source"
cp -a "$WORK"/libretro-* "$ROOT/build/emulator-source/" 2>/dev/null || true
cp -a "$LIBRETRODROID" "$ROOT/build/emulator-source/LibretroDroid"
cp "$WORK/libretro-config.sh" "$ROOT/build/emulator-source/"
cp "$WORK/libretro-build-android-mk.sh" "$ROOT/build/emulator-source/"
cp "$WORK/libretro-fetch.sh" "$ROOT/build/emulator-source/"
