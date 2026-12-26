#!/usr/bin/env bash
set -euo pipefail

ROOT="${GITHUB_WORKSPACE:-$(pwd)}"
TEMP_ROOT="${RUNNER_TEMP:-/tmp}"
WORK="$TEMP_ROOT/libretro-super"
LIBRETRODROID="$TEMP_ROOT/LibretroDroid"
CORE_LIST="nestopia gambatte mgba mednafen_supafaust mednafen_pce_fast gearsystem blastem"
BUILD_LIST="nestopia gambatte mednafen_supafaust mednafen_pce_fast"

if [ ! -d "$WORK/.git" ]; then git clone --depth 1 https://github.com/libretro/libretro-super.git "$WORK"; fi
cd "$WORK"
sed -i 's/^export TARGET_ABIS=.*/export TARGET_ABIS="arm64-v8a"/' libretro-config.sh
sed -i '/build_libretro_generic_makefile_armv7neon/s/^/#/' libretro-build-android-mk.sh
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
test -n "$SDK_ROOT"
export ANDROID_NDK_HOME="$SDK_ROOT/ndk/27.2.12479018"
export NDK_HOME="$ANDROID_NDK_HOME"
export PATH="$ANDROID_NDK_HOME:$PATH"
export JOBS=2
test -x "$ANDROID_NDK_HOME/ndk-build"

# Reuse cached core source trees and compiled .so files when present.
NEEDS_CORE_FETCH=0
for core in $CORE_LIST; do
  if [ ! -d "$WORK/libretro-$core/.git" ]; then NEEDS_CORE_FETCH=1; fi
done
if [ "$NEEDS_CORE_FETCH" -eq 1 ]; then
  ./libretro-fetch.sh $CORE_LIST
else
  echo "All emulator source repositories restored from Actions cache; skipping git pulls."
fi

CORE_OUTPUT="$WORK/dist/android/arm64-v8a"
mkdir -p "$CORE_OUTPUT"
NEEDS_CORE_BUILD=0
for core in $CORE_LIST; do
  if [ ! -s "$CORE_OUTPUT/${core}_libretro_android.so" ]; then NEEDS_CORE_BUILD=1; fi
done

if [ "$NEEDS_CORE_BUILD" -eq 1 ]; then
# Mark all NDK-built core libraries as compatible with Android 15+ 16 KB pages.
while IFS= read -r app_mk; do
  grep -q "APP_SUPPORT_FLEXIBLE_PAGE_SIZES" "$app_mk" || echo "APP_SUPPORT_FLEXIBLE_PAGE_SIZES := true" >> "$app_mk"
  grep -q "max-page-size=16384" "$app_mk" || echo "APP_LDFLAGS += -Wl,-z,max-page-size=16384" >> "$app_mk"
done < <(find "$WORK" -path "*/jni/Application.mk" -o -path "*/platforms/libretro/jni/Application.mk")

./libretro-build-android-mk.sh $BUILD_LIST

# mGBA uses CMake for its Libretro core rather than an Android.mk project.
MGBA_BUILD="$WORK/build-mgba-android"
cmake -S "$WORK/libretro-mgba" -B "$MGBA_BUILD" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
  -DCMAKE_BUILD_TYPE=Release -DBUILD_LIBRETRO=ON -DBUILD_QT=OFF -DBUILD_SDL=OFF \
  -DBUILD_TEST=OFF -DBUILD_SUITE=OFF -DBUILD_PERF=OFF -DBUILD_CINEMA=OFF -DSKIP_LIBRARY=ON \
  -DENABLE_SCRIPTING=OFF -DDISABLE_DEPS=ON \
  -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384"
cmake --build "$MGBA_BUILD" --target mgba_libretro --parallel 2
MGBA_CORE="$(find "$MGBA_BUILD" -type f -name '*mgba_libretro*.so' -print -quit)"
test -s "$MGBA_CORE"
cp "$MGBA_CORE" "$WORK/dist/android/arm64-v8a/mgba_libretro_android.so"

# Gearsystem uses a nested Android.mk project.
(cd "$WORK/libretro-gearsystem/platforms/libretro/jni" && ndk-build APP_ABI=arm64-v8a -j2)
cp "$WORK/libretro-gearsystem/platforms/libretro/libs/arm64-v8a/libretro.so" "$WORK/dist/android/arm64-v8a/gearsystem_libretro_android.so"

# BlastEm has a dedicated Android NDK make target rather than an ndk-build project.
BLASTEM_NDK_LLVM="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64"
make -C "$WORK/libretro-blastem" -f Makefile.libretro platform=android-arm64 NDK_LLVM="$BLASTEM_NDK_LLVM" ANDROID_API=26 LDFLAGS="-Wl,-z,max-page-size=16384" -j2 core
cp "$WORK/libretro-blastem/blastem_libretro_android.so" "$WORK/dist/android/arm64-v8a/blastem_libretro_android.so"
else
  echo "All bundled emulator cores restored from Actions cache; skipping native compilation."
fi

DEST="$ROOT/app/src/main/assets/cores/arm64-v8a"
mkdir -p "$DEST"
for core in $CORE_LIST; do
  file="$WORK/dist/android/arm64-v8a/${core}_libretro_android.so"
  test -s "$file"
  cp "$file" "$DEST/"
done

if [ ! -d "$LIBRETRODROID/.git" ]; then git clone --depth 1 --branch 0.13.2 https://github.com/Swordfish90/LibretroDroid.git "$LIBRETRODROID"; fi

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

# Ship the frontend and each core's original license notices inside the APK.
LICENSE_DIR="$ROOT/app/src/main/assets/licenses"
mkdir -p "$LICENSE_DIR"
cp "$LIBRETRODROID/LICENSE" "$LICENSE_DIR/LibretroDroid-GPL-3.0.txt"
for core in $CORE_LIST; do
  source_dir="$WORK/libretro-$core"
  found=0
  for license_name in LICENSE COPYING LICENSE.txt COPYING.txt; do
    if [ -s "$source_dir/$license_name" ]; then
      cp "$source_dir/$license_name" "$LICENSE_DIR/$core-$license_name"
      found=1
      break
    fi
  done
  if [ "$found" -eq 0 ]; then
    echo "No root license file found for $core; inspect the source snapshot." >&2
  fi
done
cp "$ROOT/third_party/EMULATOR_SOURCE_LICENSES.md" "$LICENSE_DIR/THIRD_PARTY_NOTICES.md"
