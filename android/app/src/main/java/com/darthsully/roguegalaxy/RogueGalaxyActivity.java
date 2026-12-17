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
            loadEnvironmentFile(new java.io.File(root, "rg-env.txt"));
        }
        super.onCreate(savedInstanceState);
    }

    // The PC's debug switches are environment variables (docs/DEVELOPMENT.md:
    // DQ8_GFX_STATS_EVERY, RG_PROFILE and the rest), which a phone app cannot
    // be started with. rg-env.txt in the game folder, one NAME=value a line
    // (# starts a comment), sets them for the game.
    private static void loadEnvironmentFile(java.io.File file) {
        if (!file.isFile()) { return; }
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                int equals = line.indexOf('=');
                if (line.isEmpty() || line.startsWith("#") || equals <= 0) { continue; }
                String name = line.substring(0, equals).trim();
                String value = line.substring(equals + 1).trim();
                try {
                    Os.setenv(name, value, true);
                    Log.i("RogueGalaxy", "rg-env.txt: " + name + "=" + value);
                } catch (ErrnoException e) {
                    Log.e("RogueGalaxy", "setenv " + name, e);
                }
            }
        } catch (java.io.IOException e) {
            Log.e("RogueGalaxy", "rg-env.txt", e);
        }
    }

    // rg.log is written by the game with plain file calls, which Android's
    // media index does not see: a PC over USB (MTP) and file apps that list
    // from the index showed no log, or an old one. Announce it whenever the
    // game leaves the screen (the native side flushes it every second).
    @Override
    protected void onPause() {
        super.onPause();
        String root = GameFolder.saved(this);
        if (root != null) {
            java.io.File log = new java.io.File(root, "rg.log");
            if (log.isFile()) {
                android.media.MediaScannerConnection.scanFile(
                    getApplicationContext(), new String[] { log.getAbsolutePath() }, null, null);
            }
        }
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
