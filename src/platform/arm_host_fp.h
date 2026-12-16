// MXCSR on ARM64: _mm_getcsr and _mm_setcsr over FPCR and FPSR.
//
// The runtime and the game set the host float state the way the PS2 needs
// it, in MXCSR terms: rounding toward zero (0x6000) with flush-to-zero and
// denormals-are-zero (0x8040) for EE and VU math (patches 0003 and 0004),
// and the VIF1 thread hands the VU1 rounding to the GS thread
// (vif1_thread.cpp). sse2neon's own _mm_getcsr and _mm_setcsr carry the
// rounding mode only, so a guest that asked for FTZ/DAZ got IEEE denormals
// on ARM64, and the values read back never matched what was set.
//
// This header maps the whole word instead. AArch64's Advanced SIMD obeys
// FPCR for rounding and flushing (unlike 32-bit NEON), so the vector math
// sse2neon emits honours it too.
//   MXCSR RC (bits 13-14): 00 nearest, 01 down, 10 up, 11 toward zero
//   FPCR RMode (bits 22-23): 00 nearest, 01 up, 10 down, 11 toward zero
//   MXCSR FTZ (bit 15) or DAZ (bit 6)  <->  FPCR FZ (bit 24), which does both
//   MXCSR sticky flags (bits 0-5)  <->  FPSR cumulative flags
//
// Force-included on ARM64 (CMakeLists.txt), so every _mm_getcsr and
// _mm_setcsr after it, in the framework's patched files too, lands here.
#pragma once

#if defined(__aarch64__) && !defined(_MSC_VER)

#include "sse2neon.h"

#include <cstdint>

namespace rg_arm_fp
{
inline uint64_t readFpcr()
{
    uint64_t value;
    __asm__ __volatile__("mrs %0, fpcr" : "=r"(value));
    return value;
}

inline void writeFpcr(uint64_t value)
{
    __asm__ __volatile__("msr fpcr, %0" : : "r"(value));
}

inline uint64_t readFpsr()
{
    uint64_t value;
    __asm__ __volatile__("mrs %0, fpsr" : "=r"(value));
    return value;
}

inline void writeFpsr(uint64_t value)
{
    __asm__ __volatile__("msr fpsr, %0" : : "r"(value));
}

constexpr uint64_t kFpcrRMode = 3ull << 22;
constexpr uint64_t kFpcrFz = 1ull << 24;

// FPSR cumulative bits and their MXCSR counterparts.
struct FlagPair
{
    uint64_t fpsr;
    unsigned int mxcsr;
};
constexpr FlagPair kFlags[] = {
    {1ull << 0, 0x01u}, // IOC -> IE (invalid)
    {1ull << 7, 0x02u}, // IDC -> DE (denormal input)
    {1ull << 1, 0x04u}, // DZC -> ZE (divide by zero)
    {1ull << 2, 0x08u}, // OFC -> OE (overflow)
    {1ull << 3, 0x10u}, // UFC -> UE (underflow)
    {1ull << 4, 0x20u}, // IXC -> PE (inexact)
};

inline unsigned int getcsr()
{
    const uint64_t fpcr = readFpcr();
    // All exceptions masked, as on x86 by default; ARM64 traps are off.
    unsigned int csr = 0x1F80u;
    switch ((fpcr & kFpcrRMode) >> 22)
    {
    case 1: csr |= 0x4000u; break; // toward +inf: RC up
    case 2: csr |= 0x2000u; break; // toward -inf: RC down
    case 3: csr |= 0x6000u; break; // toward zero
    default: break;                // nearest
    }
    if (fpcr & kFpcrFz)
    {
        csr |= 0x8040u; // FTZ and DAZ
    }
    const uint64_t fpsr = readFpsr();
    for (const FlagPair &flag : kFlags)
    {
        if (fpsr & flag.fpsr)
        {
            csr |= flag.mxcsr;
        }
    }
    return csr;
}

inline void setcsr(unsigned int csr)
{
    // Writing FPCR or FPSR stalls the pipeline, and most calls (around each
    // VU program, each GS packet) ask for the mode already set: only a
    // change is written.
    const uint64_t oldFpcr = readFpcr();
    uint64_t fpcr = oldFpcr & ~(kFpcrRMode | kFpcrFz);
    switch (csr & 0x6000u)
    {
    case 0x2000u: fpcr |= 2ull << 22; break; // down
    case 0x4000u: fpcr |= 1ull << 22; break; // up
    case 0x6000u: fpcr |= 3ull << 22; break; // toward zero
    default: break;
    }
    if (csr & 0x8040u)
    {
        fpcr |= kFpcrFz;
    }
    if (fpcr != oldFpcr)
    {
        writeFpcr(fpcr);
    }

    const uint64_t oldFpsr = readFpsr();
    uint64_t fpsr = oldFpsr;
    for (const FlagPair &flag : kFlags)
    {
        fpsr = (csr & flag.mxcsr) ? (fpsr | flag.fpsr) : (fpsr & ~flag.fpsr);
    }
    if (fpsr != oldFpsr)
    {
        writeFpsr(fpsr);
    }
}
} // namespace rg_arm_fp

#define _mm_getcsr() rg_arm_fp::getcsr()
#define _mm_setcsr(csr) rg_arm_fp::setcsr(csr)

#endif
