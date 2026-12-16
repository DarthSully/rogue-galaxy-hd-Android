package com.darthsully.roguegalaxy;

import android.os.Bundle;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;

import org.libsdl.app.SDLActivity;

/**
 * Rogue Galaxy on SDL's activity. SDL3 is linked statically into libmain.so
 * (the game), so only that library is loaded, and its plain main() is the
 * entry point: the game does not use SDL_main.h, and the runtime's raylib
 * (audio only here) expects main() too.
 *
 * The game folder SetupActivity chose reaches the game as RG_ANDROID_ROOT,
 * which src/platform/android_host.cpp makes the current directory.
 */
public class RogueGalaxyActivity extends SDLActivity {
    static final String EXTRA_ROOT = "game_root";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        String root = getIntent().getStringExtra(EXTRA_ROOT);
        if (root == null) {
            root = GameFolder.saved(this);
        }
        if (root != null) {
            try {
                Os.setenv("RG_ANDROID_ROOT", root, true);
            } catch (ErrnoException e) {
                Log.e("RogueGalaxy", "setenv RG_ANDROID_ROOT", e);
            }
        }
        super.onCreate(savedInstanceState);
    }

    @Override
    protected String[] getLibraries() {
        return new String[] { "main" };
    }

    @Override
    protected String getMainFunction() {
        return "main";
    }
}
