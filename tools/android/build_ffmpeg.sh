#!/usr/bin/env bash
# FFmpeg for the Android build: shared arm64-v8a libraries with only what
# the game decodes, from FFmpeg's own source, LGPL (no --enable-gpl).
#
#   - the PS2 movies (IPU, runtime): MPEG-1/2 video
#   - the HD movies (src/movie_hd.cpp, docs/HD-MOVIES.md): HEVC Main10 in
#     Matroska, read from files
#   - swscale (both), swresample (avcodec needs it)
#
# Output: build/ffmpeg-android/include and build/ffmpeg-android/lib/arm64-v8a
# (libavcodec.so and friends), where CMakeLists.txt and android/app/build.gradle
# look for them. Runs in Git Bash or MSYS2 on Windows, or any Linux/macOS
# shell; uses the NDK's clang, and GNU make from the PATH or else the one
# the NDK carries (prebuilt/<host>/bin, for ndk-build).
#
#   ANDROID_NDK_HOME=C:/Android/Sdk/ndk/28.2.13676358 tools/android/build_ffmpeg.sh
set -euo pipefail

FFMPEG_VERSION="${FFMPEG_VERSION:-7.1.1}"   # the Windows build's series (7.1)
API="${ANDROID_API:-29}"                   # android/app/build.gradle minSdk
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
WORK="$ROOT/build/ffmpeg-android-work"
OUT="$ROOT/build/ffmpeg-android"
JOBS="${JOBS:-$(getconf _NPROCESSORS_ONLN 2>/dev/null || echo 8)}"

NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -z "$NDK" && -n "${ANDROID_HOME:-}" ]]; then
    NDK="$ANDROID_HOME/ndk/28.2.13676358"
fi
NDK="${NDK//\\//}"
[[ -d "$NDK/toolchains/llvm/prebuilt" ]] || { echo "NDK not found (set ANDROID_NDK_HOME): $NDK" >&2; exit 1; }
HOST_DIR="$(ls -d "$NDK"/toolchains/llvm/prebuilt/*/ | head -n1)"
BIN="${HOST_DIR%/}/bin"
SYSROOT="${HOST_DIR%/}/sysroot"
EXE=""
[[ -f "$BIN/clang.exe" ]] && EXE=".exe"
MAKE="$(command -v make || true)"
if [[ -z "$MAKE" ]]; then
    MAKE="$(ls "$NDK"/prebuilt/*/bin/make$EXE 2>/dev/null | head -n1)"
fi
[[ -n "$MAKE" ]] || { echo "GNU make not found (PATH or $NDK/prebuilt/*/bin)" >&2; exit 1; }

mkdir -p "$WORK"
cd "$WORK"
SRC="ffmpeg-$FFMPEG_VERSION"
if [[ ! -f "$SRC/configure" ]]; then
    TARBALL="$SRC.tar.gz"
    curl -fL -o "$TARBALL" "https://github.com/FFmpeg/FFmpeg/archive/refs/tags/n$FFMPEG_VERSION.tar.gz"
    tar xzf "$TARBALL"
    mv "FFmpeg-n$FFMPEG_VERSION" "$SRC"
fi

cd "$SRC"
# Git Bash hands TMPDIR/TEMP over as Windows paths (C:\Users\...), whose
# backslashes configure strips: its sanity test then fails. A POSIX one:
export TMPDIR="$WORK/tmp"
mkdir -p "$TMPDIR"
TARGET="aarch64-linux-android$API"
# configure builds a few host helpers and looks for gcc by default, which a
# Windows PC usually lacks; any host C compiler does (LLVM's clang works).
HOST_CC="${HOST_CC:-$(command -v gcc || command -v cc || command -v clang || true)}"
[[ -n "$HOST_CC" ]] || { echo "No host C compiler (gcc, cc or clang); set HOST_CC" >&2; exit 1; }
# configure cannot take a path with a space ("C:/Program Files/LLVM"):
# such a compiler goes by its name, found on the PATH.
if [[ "$HOST_CC" == *" "* ]]; then
    HOST_CC="$(basename "$HOST_CC")"
fi
./configure \
    --prefix="$OUT/install" \
    --target-os=android --arch=aarch64 --cpu=armv8-a --enable-cross-compile \
    --sysroot="$SYSROOT" \
    --host-cc="$HOST_CC" \
    --cc="$BIN/clang$EXE" --cxx="$BIN/clang++$EXE" \
    --ld="$BIN/clang$EXE" \
    --ar="$BIN/llvm-ar$EXE" --nm="$BIN/llvm-nm$EXE" \
    --ranlib="$BIN/llvm-ranlib$EXE" --strip="$BIN/llvm-strip$EXE" \
    --extra-cflags="--target=$TARGET -O2 -fPIC" \
    --extra-ldflags="--target=$TARGET -Wl,-z,max-page-size=16384" \
    --enable-shared --disable-static --enable-pic \
    --enable-neon --enable-asm --enable-inline-asm \
    --disable-programs --disable-doc --disable-debug \
    --disable-avdevice --disable-avfilter --disable-network \
    --disable-everything \
    --enable-decoder=mpeg1video,mpeg2video,hevc \
    --enable-parser=mpegvideo,hevc \
    --enable-demuxer=matroska,mpegps,mpegvideo,hevc \
    --enable-protocol=file \
    --enable-swscale --enable-swresample

"$MAKE" -j"$JOBS"
"$MAKE" install

rm -rf "$OUT/include" "$OUT/lib"
mkdir -p "$OUT/lib/arm64-v8a"
cp -R "$OUT/install/include" "$OUT/include"
for lib in avcodec avformat avutil swresample swscale; do
    cp "$OUT/install/lib/lib$lib.so" "$OUT/lib/arm64-v8a/"
done
cp COPYING.LGPLv2.1 "$OUT/COPYING.LGPLv2.1"
echo "FFmpeg $FFMPEG_VERSION for Android arm64-v8a: $OUT"
