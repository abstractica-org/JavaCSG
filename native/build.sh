#!/usr/bin/env bash
# Builds Manifold's C API as one self-contained shared library and copies it to
# src/main/resources/natives/<platform>/, where NativeLoader finds it in the jar.
#
#   native/build.sh [platform]      platform: linux-x86_64, linux-aarch64,
#                                   macos-x86_64, macos-aarch64, windows-x86_64
#                                   (default: the machine's own)
#
# Needs git, CMake >= 3.24 and a C++17 compiler (MSVC on Windows, run from Git
# Bash). Linux builds meant for the jar must run on an old glibc; CI and
# native/build-linux-docker.sh use the manylinux_2_28 image for that.
# Extra CMake arguments can be passed in CMAKE_ARGS, e.g.
#   CMAKE_ARGS="-DCMAKE_OSX_ARCHITECTURES=x86_64" native/build.sh macos-x86_64
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
root="$(dirname "$here")"
MANIFOLD_TAG="$(sed -n 's/^MANIFOLD_TAG=//p' "$here/manifold.version")"
MANIFOLD_COMMIT="$(sed -n 's/^MANIFOLD_COMMIT=//p' "$here/manifold.version")"

detect_platform() {
  local os arch
  case "$(uname -s)" in
    Linux*) os=linux ;;
    Darwin*) os=macos ;;
    MINGW*|MSYS*|CYGWIN*) os=windows ;;
    *) echo "unknown OS $(uname -s)" >&2; exit 1 ;;
  esac
  case "$(uname -m)" in
    x86_64|amd64) arch=x86_64 ;;
    aarch64|arm64) arch=aarch64 ;;
    *) echo "unknown architecture $(uname -m)" >&2; exit 1 ;;
  esac
  echo "$os-$arch"
}

platform="${1:-$(detect_platform)}"
case "$platform" in
  linux-*) lib=libmanifoldc.so ;;
  macos-*) lib=libmanifoldc.dylib ;;
  windows-*) lib=manifoldc.dll ;;
  *) echo "unknown platform $platform" >&2; exit 1 ;;
esac

work="${NATIVE_BUILD_DIR:-$here/build}"
src="$work/manifold-src"
mkdir -p "$work"

# Manifold at the pinned commit (the tag is checked against it).
if [ ! -d "$src/.git" ] || [ "$(git -C "$src" rev-parse HEAD)" != "$MANIFOLD_COMMIT" ]; then
  rm -rf "$src"
  git init -q "$src"
  git -C "$src" fetch -q --depth 1 https://github.com/elalish/manifold.git "refs/tags/$MANIFOLD_TAG"
  git -C "$src" checkout -q FETCH_HEAD
fi
actual="$(git -C "$src" rev-parse HEAD)"
if [ "$actual" != "$MANIFOLD_COMMIT" ]; then
  echo "Manifold $MANIFOLD_TAG is commit $actual, expected $MANIFOLD_COMMIT" >&2
  exit 1
fi

build="$work/$platform"
# shellcheck disable=SC2086
cmake -S "$here" -B "$build" -DCMAKE_BUILD_TYPE=Release \
  -DMANIFOLD_SOURCE_DIR="$src" ${CMAKE_ARGS:-}
cmake --build "$build" --config Release --parallel

built="$(find "$build" -name "$lib" -type f -not -path '*/CMakeFiles/*' | head -n 1)"
if [ -z "$built" ]; then
  echo "build produced no $lib" >&2
  exit 1
fi
out="$root/src/main/resources/natives/$platform"
mkdir -p "$out"
cp "$built" "$out/$lib"
case "$platform" in
  linux-*) strip --strip-unneeded "$out/$lib" ;;
  macos-*) strip -x "$out/$lib" ;;
esac
echo "$out/$lib ($(wc -c < "$out/$lib") bytes, Manifold $MANIFOLD_TAG)"
