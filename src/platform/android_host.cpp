#include "platform/android_host.h"

#if defined(__ANDROID__)

#include <algorithm>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <filesystem>
#include <fstream>
#include <mutex>
#include <string>
#include <string_view>
#include <thread>
#include <vector>

#include <sched.h>
#include <sys/resource.h>
#include <unistd.h>

#include <SDL3/SDL_main.h>
#include <SDL3/SDL_system.h>
#include <android/log.h>

namespace
{
// The CPUs of the fastest clusters: every core whose top frequency is above
// the slowest cluster's (a phone's efficiency cores). The runtime's busy
// threads go there: left to the scheduler they start on whatever core is
// free, a small one too, and a thread that waits on another every few
// microseconds (EE, VIF1, GS) never looks busy enough to be moved up.
const std::vector<int> &fastCpus()
{
    static std::vector<int> cpus = [] {
        std::vector<std::pair<int, long>> all;
        const long count = sysconf(_SC_NPROCESSORS_CONF);
        for (int cpu = 0; cpu < count; ++cpu)
        {
            std::ifstream file("/sys/devices/system/cpu/cpu" + std::to_string(cpu) + "/cpufreq/cpuinfo_max_freq");
            long khz = 0;
            if (file >> khz && khz > 0)
            {
                all.emplace_back(cpu, khz);
            }
        }
        std::vector<int> fast;
        if (all.empty())
        {
            return fast;
        }
        long slowest = all.front().second;
        for (const auto &[cpu, khz] : all)
        {
            slowest = std::min(slowest, khz);
        }
        for (const auto &[cpu, khz] : all)
        {
            if (khz > slowest)
            {
                fast.push_back(cpu);
            }
        }
        return fast; // empty when all cores are alike: then no pinning
    }();
    return cpus;
}

// Places the calling thread on the fast cores and raises its priority
// (nice -10, as games' render threads have; Android lets an app go there).
void boostCurrentThread(const char *name)
{
    const std::vector<int> &cpus = fastCpus();
    bool pinned = false;
    if (!cpus.empty())
    {
        cpu_set_t set;
        CPU_ZERO(&set);
        for (int cpu : cpus)
        {
            CPU_SET(cpu, &set);
        }
        pinned = sched_setaffinity(0, sizeof(set), &set) == 0;
    }
    const bool raised = setpriority(PRIO_PROCESS, static_cast<id_t>(gettid()), -10) == 0;
    std::fprintf(stderr, "[rg] thread %s: %s, %s\n", name,
                 pinned ? ("on " + std::to_string(cpus.size()) + " fast cores").c_str() : "on any core",
                 raised ? "priority raised" : "priority unchanged");
}

// stdout and stderr are files on shared storage (FUSE), where every write is
// a round trip through the system's file server: unbuffered, each line the
// runtime prints cost the printing thread one. Buffered instead, and
// flushed every second, so the log stays current.
void startLogFlusher()
{
    std::setvbuf(stdout, nullptr, _IOFBF, 1 << 16);
    std::setvbuf(stderr, nullptr, _IOFBF, 1 << 16);
    std::thread([] {
        for (;;)
        {
            std::this_thread::sleep_for(std::chrono::seconds(1));
            std::fflush(stdout);
            std::fflush(stderr);
        }
    }).detach();
}
} // namespace

extern "C" void ps2xHostThreadNamed(const char *name)
{
    static const char *const kHot[] = {"GameThread", "VIF1", "GIF", "GSWorker"};
    for (const char *hot : kHot)
    {
        if (std::string_view(name) == hot)
        {
            boostCurrentThread(name);
            return;
        }
    }
}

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
    // Both streams append, each write at the end: a stream that kept its own
    // offset would write over the other's lines.
    if (std::FILE *truncate = std::fopen(log.c_str(), "w"))
    {
        std::fclose(truncate);
    }
    if (std::freopen(log.c_str(), "a", stdout))
    {
        std::freopen(log.c_str(), "a", stderr);
        startLogFlusher();
    }
    // The main thread presents the frames and pumps SDL's events.
    boostCurrentThread("main");
    __android_log_print(ANDROID_LOG_INFO, "RogueGalaxy", "files: %s, log: %s", external, log.c_str());
}
} // namespace rg::platform

#endif
