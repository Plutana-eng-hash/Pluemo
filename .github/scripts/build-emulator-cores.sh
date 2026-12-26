#!/usr/bin/env bash
set -euo pipefail

ROOT="${GITHUB_WORKSPACE:-$(pwd)}"
TEMP_ROOT="${RUNNER_TEMP:-/tmp}"
WORK="$TEMP_ROOT/libretro-super"
LIBRETRODROID="$TEMP_ROOT/LibretroDroid"
CORE_LIST="nestopia gambatte mgba mednafen_supafaust mednafen_pce_fast gearsystem genesis_plus_gx"
GENERIC_CORE_LIST="nestopia gambatte mednafen_supafaust mednafen_pce_fast genesis_plus_gx"

# GitHub-hosted Linux runners expose four vCPUs. Use them instead of the old
# hard-coded two-worker build, while keeping each native build incremental.
JOBS="$(nproc)"
export JOBS
export NOCLEAN=1

if [ ! -d "$WORK/.git" ]; then
  git clone --depth 1 https://github.com/libretro/libretro-super.git "$WORK"
fi
cd "$WORK"
sed -i 's/^export TARGET_ABIS=.*/export TARGET_ABIS="arm64-v8a"/' libretro-config.sh
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
test -n "$SDK_ROOT"
export ANDROID_NDK_HOME="$SDK_ROOT/ndk/27.2.12479018"
export NDK_HOME="$ANDROID_NDK_HOME"
export PATH="$ANDROID_NDK_HOME:$PATH"
test -x "$ANDROID_NDK_HOME/ndk-build"

CORE_OUTPUT="$WORK/dist/android/arm64-v8a"
mkdir -p "$CORE_OUTPUT"

# Do not refetch cached git trees. This also allows a failed build to resume
# from the source cache on its next run.
NEEDS_CORE_FETCH=0
for core in $CORE_LIST; do
  if [ ! -d "$WORK/libretro-$core/.git" ]; then NEEDS_CORE_FETCH=1; fi
done
if [ "$NEEDS_CORE_FETCH" -eq 1 ]; then
  ./libretro-fetch.sh $CORE_LIST
else
  echo "All emulator source repositories restored from Actions cache; skipping git pulls."
fi

# Keep the upstream helper's arm64 build only. Its default second pass tries
# armv7-neon, which this APK deliberately does not package.
sed -i '/^[[:space:]]*build_libretro_generic_makefile_armv7neon /s/^/#/' libretro-build-android-mk.sh

# Add Android 15+ 16 KB page-size compatibility to NDK projects.
while IFS= read -r app_mk; do
  grep -q "APP_SUPPORT_FLEXIBLE_PAGE_SIZES" "$app_mk" || echo "APP_SUPPORT_FLEXIBLE_PAGE_SIZES := true" >> "$app_mk"
  grep -q "max-page-size=16384" "$app_mk" || echo "APP_LDFLAGS += -Wl,-z,max-page-size=16384" >> "$app_mk"
done < <(find "$WORK" \( -path "*/jni/Application.mk" -o -path "*/platforms/libretro/jni/Application.mk" \) -type f)

# Build only missing generic cores. NOCLEAN keeps restored object files so an
# interrupted native build can continue instead of restarting from zero.
MISSING_GENERIC=""
for core in $GENERIC_CORE_LIST; do
  if [ ! -s "$CORE_OUTPUT/${core}_libretro_android.so" ]; then
    MISSING_GENERIC="$MISSING_GENERIC $core"
  else
    echo "Cache hit: $core"
  fi
done
if [ -n "$MISSING_GENERIC" ]; then
  echo "Building missing generic cores:$MISSING_GENERIC"
  for core in $MISSING_GENERIC; do\n    ./libretro-build-android-mk.sh "$core"\n  done
fi

# mGBA uses CMake; configure/build it only when its final shared library is absent.
if [ ! -s "$CORE_OUTPUT/mgba_libretro_android.so" ]; then
  echo "Building mGBA"
  MGBA_BUILD="$WORK/build-mgba-android"
  cmake -S "$WORK/libretro-mgba" -B "$MGBA_BUILD" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static \
    -DCMAKE_BUILD_TYPE=Release -DBUILD_LIBRETRO=ON -DBUILD_QT=OFF -DBUILD_SDL=OFF \
    -DBUILD_TEST=OFF -DBUILD_SUITE=OFF -DBUILD_PERF=OFF -DBUILD_CINEMA=OFF -DSKIP_LIBRARY=ON \
    -DENABLE_SCRIPTING=OFF -DDISABLE_DEPS=ON \
    -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384"
  cmake --build "$MGBA_BUILD" --target mgba_libretro --parallel "$JOBS"
  MGBA_CORE="$(find "$MGBA_BUILD" -type f -name '*mgba_libretro*.so' -print -quit)"
  test -s "$MGBA_CORE"
  cp "$MGBA_CORE" "$CORE_OUTPUT/mgba_libretro_android.so"
else
  echo "Cache hit: mgba"
fi

# Gearsystem uses a nested Android.mk project.
if [ ! -s "$CORE_OUTPUT/gearsystem_libretro_android.so" ]; then
  echo "Building Gearsystem"
  (cd "$WORK/libretro-gearsystem/platforms/libretro/jni" && ndk-build APP_ABI=arm64-v8a -j"$JOBS")
  cp "$WORK/libretro-gearsystem/platforms/libretro/libs/arm64-v8a/libretro.so" "$CORE_OUTPUT/gearsystem_libretro_android.so"
else
  echo "Cache hit: gearsystem"
fi

# BlastEm is the longest native compile; use all runner cores and keep its
# generated objects in the Actions cache for incremental retry builds.
if [ ! -s "$CORE_OUTPUT/blastem_libretro_android.so" ]; then
  echo "Building BlastEm with $JOBS workers"
  BLASTEM_NDK_LLVM="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64"
  make -C "$WORK/libretro-blastem" -f Makefile.libretro platform=android-arm64 NDK_LLVM="$BLASTEM_NDK_LLVM" ANDROID_API=26 LDFLAGS="-Wl,-z,max-page-size=16384" -j"$JOBS" core
  cp "$WORK/libretro-blastem/blastem_libretro_android.so" "$CORE_OUTPUT/blastem_libretro_android.so"
else
  echo "Cache hit: blastem"
fi

DEST="$ROOT/app/src/main/assets/cores/arm64-v8a"
mkdir -p "$DEST"
for core in $CORE_LIST; do
  file="$CORE_OUTPUT/${core}_libretro_android.so"
  if [ ! -s "$file" ]; then
    echo "::error::Missing expected emulator core output: $file"
    find "$CORE_OUTPUT" -maxdepth 1 -type f -printf '%f (%s bytes)\\n' || true
    exit 1
  fi
  cp "$file" "$DEST/"
  echo "Packaged $core ($(stat -c%s "$file") bytes)"
done

if [ ! -d "$LIBRETRODROID/.git" ]; then
  git clone --depth 1 --branch 0.13.2 https://github.com/Swordfish90/LibretroDroid.git "$LIBRETRODROID"
fi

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
    echo "::warning::No root license file found for $core; inspect the source snapshot."
  fi
done
cp "$ROOT/third_party/EMULATOR_SOURCE_LICENSES.md" "$LICENSE_DIR/THIRD_PARTY_NOTICES.md"
