package com.darthsully.roguegalaxy;

import org.libsdl.app.SDLActivity;

/**
 * Rogue Galaxy on SDL's activity. SDL3 is linked statically into libmain.so
 * (the game), so only that library is loaded, and its plain main() is the
 * entry point: the game does not use SDL_main.h, and the runtime's raylib
 * (audio only here) expects main() too.
 */
public class RogueGalaxyActivity extends SDLActivity {
    @Override
    protected String[] getLibraries() {
        return new String[] { "main" };
    }

    @Override
    protected String getMainFunction() {
        return "main";
    }
}
