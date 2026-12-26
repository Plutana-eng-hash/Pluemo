#!/usr/bin/env bash
set -euo pipefail

ROOT="$GITHUB_WORKSPACE"
WORK="$RUNNER_TEMP/libretro-super"
CORE_LIST="nestopia gambatte mgba snes9x genesis_plus_gx mednafen_pce_fast"

git clone --depth 1 https://github.com/libretro/libretro-super.git "$WORK"
cd "$WORK"
sed -i 's/^export TARGET_ABIS=.*/export TARGET_ABIS="arm64-v8a"/' libretro-config.sh
export ANDROID_NDK_HOME="${ANDROID_SDK_ROOT}/ndk/27.2.12479018"
export NDK_HOME="$ANDROID_NDK_HOME"
export PATH="$ANDROID_NDK_HOME:$PATH"
test -x "$ANDROID_NDK_HOME/ndk-build"

./libretro-fetch.sh $CORE_LIST
./libretro-build-android-mk.sh $CORE_LIST

DEST="$ROOT/app/src/main/assets/cores/arm64-v8a"
mkdir -p "$DEST"
for core in $CORE_LIST; do
  file="$WORK/dist/android/arm64-v8a/${core}_libretro_android.so"
  test -s "$file"
  cp "$file" "$DEST/"
done

MANIFEST="$ROOT/EMULATOR_SOURCE_MANIFEST.txt"
{
  echo "Pluemo embedded emulator source manifest"
  echo "Build date: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "libretro-super: $(git -C "$WORK" rev-parse HEAD)"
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
cp "$WORK/libretro-config.sh" "$ROOT/build/emulator-source/"
cp "$WORK/libretro-build-android-mk.sh" "$ROOT/build/emulator-source/"
cp "$WORK/libretro-fetch.sh" "$ROOT/build/emulator-source/"
