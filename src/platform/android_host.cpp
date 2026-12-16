#include "platform/android_host.h"

#if defined(__ANDROID__)

#include <cstdio>
#include <cstdlib>
#include <filesystem>
#include <string>

#include <SDL3/SDL_main.h>
#include <SDL3/SDL_system.h>
#include <android/log.h>

namespace rg::platform
{
void prepareHost()
{
    SDL_SetMainReady();

    // The game folder the player chose (android/: SetupActivity), else the
    // app's own files folder.
    const char *external = std::getenv("RG_ANDROID_ROOT");
    if (!external || !*external)
    {
        external = SDL_GetAndroidExternalStoragePath();
    }
    if (!external || !*external)
    {
        __android_log_print(ANDROID_LOG_ERROR, "RogueGalaxy",
                            "no external files folder (%s); staying in the current directory", SDL_GetError());
        return;
    }
    std::error_code error;
    std::filesystem::create_directories(external, error);
    std::filesystem::current_path(external, error);
    if (error)
    {
        __android_log_print(ANDROID_LOG_ERROR, "RogueGalaxy", "cannot enter %s: %s", external,
                            error.message().c_str());
        return;
    }

    const std::string log = std::string(external) + "/rg.log";
    if (std::freopen(log.c_str(), "w", stdout))
    {
        std::freopen(log.c_str(), "a", stderr);
        std::setvbuf(stderr, nullptr, _IONBF, 0);
    }
    __android_log_print(ANDROID_LOG_INFO, "RogueGalaxy", "files: %s, log: %s", external, log.c_str());
}
} // namespace rg::platform

#endif
