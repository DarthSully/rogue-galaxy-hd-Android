// SSE intrinsics for the game's own code, on any host.
//
// x86-64 takes the compiler's own headers. ARM64 (Android, Linux, macOS)
// takes sse2neon, which the build fetches and puts on the include path with
// USE_SSE2NEON defined (CMakeLists.txt); its MXCSR is then the FPCR shim in
// platform/arm_host_fp.h, which the build force-includes on ARM64.
#pragma once

#if defined(_MSC_VER)
#include <intrin.h>
#elif defined(USE_SSE2NEON)
#include "sse2neon.h"
#else
#include <immintrin.h>
#include <smmintrin.h>
#endif
