# Android (work in progress)

Rogue Galaxy built for a 64-bit ARM Android phone (arm64-v8a, Android 10 or
newer, Vulkan 1.1), from your own disc, on your own PC. The APK holds the
game's code, recompiled from your disc: it is for your own device and is
never to be shared (see [SHARING.md](SHARING.md)).

First milestone: plays with a controller (Bluetooth or USB). No touch
controls yet. Cutscenes play through FFmpeg built for Android (below), the
game's own movies and, if you copy them over, the HD movies.

## What the port changes

- `src/platform/arm_host_fp.h`: on ARM64, `_mm_getcsr`/`_mm_setcsr` map the
  whole MXCSR (rounding, flush-to-zero, flags) onto FPCR/FPSR, so the PS2
  rounding the runtime and the game set (patches 0003/0004/0019,
  `vif1_thread.cpp`) holds there too. Force-included on ARM64 by
  `CMakeLists.txt`, which also gives every target sse2neon and
  `USE_SSE2NEON`.
- `src/platform/host_simd.h`: SSE intrinsics on any host (sse2neon on ARM64).
- `src/platform/android_host.cpp`: the app's files folder is the current
  directory, and stdout/stderr go to `rg.log` there.
- `src/CMakeLists.txt`: on Android the game is `libmain.so`, run by SDL3's
  Java activity (`android/`); the shaders are compiled with the NDK's glslc.
- FFmpeg: `tools/android/build_ffmpeg.sh` builds FFmpeg 7.1 (as on
  Windows, LGPL) as shared arm64 libraries with only what the movies need:
  MPEG-1/2 (the game's movies), HEVC in Matroska (the HD movies), swscale.
  Patch 0020 lets the runtime link them on Android, and the APK packages
  them. `-DRG_ANDROID_FFMPEG=OFF` builds without (no movies; `movie_hd.cpp`
  stubs the HD ones off).

## Build

Once, on the PC (Windows), as for the PC game (BUILDING.md):

```
python setup.py install --iso "C:\path\to\Rogue Galaxy (USA).iso"
```

This verifies and extracts the disc into `disc\` and generates the C++
under `build\generated\`, which the Android build compiles too.

FFmpeg for Android, once (Git Bash or MSYS2; GNU make from the PATH or the
NDK's own; it downloads
FFmpeg's source from GitHub):

```
ANDROID_NDK_HOME=C:/Android/Sdk/ndk/28.2.13676358 tools/android/build_ffmpeg.sh
```

It leaves `build\ffmpeg-android\include` and `build\ffmpeg-android\lib\arm64-v8a`.

The Android tools: JDK 17, and the Android SDK with
`platform-tools`, `platforms;android-35`, `build-tools;35.0.0`,
`ndk;28.2.13676358` and `cmake;3.31.6` (`ANDROID_HOME` set). Then:

```
cd android
gradlew.bat assembleRelease
```

The APK is `android\app\build\outputs\apk\release\app-release.apk` (signed
with the debug key). The native build goes to `build\android-cxx`.

To use another CMake 3.24 or newer: `-PrgCmakeVersion=<version>`, with
`cmake.dir` in `android\local.properties` when it is not in the SDK.

## Install and run

1. Install the APK on the phone.
2. Copy the game files to a folder of your choice on the phone, for example
   `Internal storage/RogueGalaxy`, with the PC (USB, File transfer) or any
   other way: the `disc` folder (about 6.2 GB) and, for the HD movies and
   textures, `textures` (HD-MOVIES.md; the movies are about 7 GB).
3. Open the app. It asks for "All files access" (the game reads its files
   and writes its saves with plain file paths), then for the game folder:
   pick the folder that holds `disc`, or `disc` itself.

The game then starts straight away; long-press the app icon for "Change
game folder". Saves are kept in the game folder (`disc/mc0`), so they stay
when the app is uninstalled, and so are the settings and the log, `rg.log`.

The HD movies are 1080p HEVC Main10, decoded on the CPU: a recent phone
should keep up; a movie the phone cannot decode in time plays as the game
has it, and the HD movies option (F1 menu, Guide button or Back+Start)
turns them off.

With adb instead of a file manager:

```
adb install -r android\app\build\outputs\apk\release\app-release.apk
adb push disc /sdcard/RogueGalaxy/
adb push textures /sdcard/RogueGalaxy/
```
