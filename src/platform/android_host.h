// The game's start on Android, before anything reads a path or prints.
#pragma once

namespace rg::platform
{
// Android: tells SDL that main() was reached (SDL3 needs that before
// SDL_Init when SDL_main.h is not used), makes the game folder the current
// directory, where disc/, the saves (disc/mc0) and textures/ are looked up
// as on the PC, and sends stdout and stderr to rg.log there, since a native
// app's own output goes nowhere. The game folder is the one the player chose
// (RG_ANDROID_ROOT, set by the Java side), else the app's own files folder
// (Android/data/<package>/files). Elsewhere it does nothing.
#if defined(__ANDROID__)
void prepareHost();
#else
inline void prepareHost() {}
#endif
} // namespace rg::platform
