package com.darthsully.roguegalaxy;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;

import java.io.File;

/**
 * Where the game's files are: a folder the player chose, laid out as on the
 * PC (the repository's folder): disc/SCUS_974.90 and the rest of the
 * extracted disc, the saves in disc/mc0, and optionally textures/ (the HD
 * movies and texture packs). The game runs with it as its current directory.
 */
final class GameFolder {
    private static final String PREFS = "rogue_galaxy";
    private static final String KEY_ROOT = "game_root";
    static final String ELF = "SCUS_974.90";

    private GameFolder() {}

    static String saved(Context context) {
        return prefs(context).getString(KEY_ROOT, null);
    }

    static void save(Context context, String root) {
        prefs(context).edit().putString(KEY_ROOT, root).apply();
    }

    static void forget(Context context) {
        prefs(context).edit().remove(KEY_ROOT).apply();
    }

    /** The game folder for a picked one: itself if it holds disc/, its parent if it is disc/. */
    static String rootFor(String picked) {
        if (picked == null) {
            return null;
        }
        File folder = new File(picked);
        if (new File(new File(folder, "disc"), ELF).isFile()) {
            return folder.getAbsolutePath();
        }
        if (new File(folder, ELF).isFile() && folder.getParentFile() != null) {
            return folder.getParentFile().getAbsolutePath();
        }
        return null;
    }

    static boolean isValid(String root) {
        return root != null && new File(new File(new File(root), "disc"), ELF).isFile();
    }

    /**
     * A folder picked with ACTION_OPEN_DOCUMENT_TREE as a file path: "primary:x"
     * is internal storage, "XXXX-XXXX:x" an SD card or USB drive. Null for
     * other providers (cloud folders), which have no path the game can open.
     */
    static String pathFromTree(Uri tree) {
        if (tree == null || !"com.android.externalstorage.documents".equals(tree.getAuthority())) {
            return null;
        }
        String id = DocumentsContract.getTreeDocumentId(tree);
        int colon = id.indexOf(':');
        if (colon < 0) {
            return null;
        }
        String volume = id.substring(0, colon);
        String relative = id.substring(colon + 1);
        String base = "primary".equalsIgnoreCase(volume)
                ? Environment.getExternalStorageDirectory().getAbsolutePath()
                : "/storage/" + volume;
        return relative.isEmpty() ? base : base + "/" + relative;
    }

    /** Files anywhere on shared storage: "All files access" from Android 11, storage permission before. */
    static boolean hasFileAccess(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
