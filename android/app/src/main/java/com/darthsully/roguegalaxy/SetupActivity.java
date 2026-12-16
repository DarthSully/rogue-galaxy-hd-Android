package com.darthsully.roguegalaxy;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * First screen: asks for file access and for the folder holding the game's
 * files, then starts the game. Once both are in place it goes straight to
 * the game; it shows again when the folder no longer holds the disc.
 */
public class SetupActivity extends Activity {
    private static final int REQUEST_FOLDER = 1;
    private static final int REQUEST_STORAGE = 2;

    private TextView status;
    private Button accessButton;
    private Button folderButton;
    private Button playButton;
    private boolean forceSetup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        forceSetup = getIntent().getBooleanExtra("change_folder", false);
        setContentView(buildLayout());
    }

    @Override
    protected void onResume() {
        super.onResume();
        String root = GameFolder.saved(this);
        if (!forceSetup && GameFolder.hasFileAccess(this) && GameFolder.isValid(root)) {
            startGame(root);
            return;
        }
        refresh();
    }

    private void refresh() {
        boolean access = GameFolder.hasFileAccess(this);
        String root = GameFolder.saved(this);
        boolean valid = access && GameFolder.isValid(root);

        StringBuilder text = new StringBuilder();
        text.append(access ? "✓ File access granted\n" : "○ File access needed\n");
        if (root == null) {
            text.append("○ No game folder chosen yet");
        } else if (!access) {
            text.append("○ Game folder: ").append(root).append(" (needs file access)");
        } else if (valid) {
            text.append("✓ Game folder: ").append(root);
        } else {
            text.append("✗ ").append(root).append(" no longer holds disc/").append(GameFolder.ELF);
        }
        status.setText(text);
        accessButton.setVisibility(access ? View.GONE : View.VISIBLE);
        folderButton.setEnabled(access);
        playButton.setEnabled(valid);
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            try {
                startActivity(intent);
            } catch (RuntimeException e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            requestPermissions(new String[] {
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE }, REQUEST_STORAGE);
        }
    }

    private void chooseFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(intent, REQUEST_FOLDER);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        refresh();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FOLDER || resultCode != RESULT_OK || data == null) {
            return;
        }
        String picked = GameFolder.pathFromTree(data.getData());
        if (picked == null) {
            status.setText("That folder is not on this phone's storage or an SD card. "
                    + "Copy the game files to the phone and pick that folder.");
            return;
        }
        String root = GameFolder.rootFor(picked);
        if (root == null) {
            status.setText("No " + GameFolder.ELF + " in " + picked + " or in its disc folder.\n\n"
                    + "Pick the folder you copied from the PC that holds \"disc\", "
                    + "or the \"disc\" folder itself.");
            return;
        }
        GameFolder.save(this, root);
        forceSetup = false;
        refresh();
    }

    private void startGame(String root) {
        Intent intent = new Intent(this, RogueGalaxyActivity.class);
        intent.putExtra(RogueGalaxyActivity.EXTRA_ROOT, root);
        startActivity(intent);
        finish();
    }

    private View buildLayout() {
        int pad = dp(24);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, pad, pad, pad);
        column.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("Rogue Galaxy");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.WHITE);
        column.addView(title);

        TextView help = new TextView(this);
        help.setText("Copy the game files from your PC to this phone: the \"disc\" folder of your "
                + "Rogue Galaxy HD build (about 6.2 GB), and \"textures\" too for the HD movies. "
                + "Put them in a folder of your choice, for example Internal storage/RogueGalaxy, "
                + "then choose that folder here. Saves are kept in it (disc/mc0).");
        help.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        help.setTextColor(Color.LTGRAY);
        help.setPadding(0, dp(16), 0, dp(16));
        column.addView(help);

        status = new TextView(this);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        status.setTextColor(Color.WHITE);
        status.setPadding(0, 0, 0, dp(16));
        column.addView(status);

        accessButton = button("Grant file access", v -> requestAccess());
        folderButton = button("Choose game folder", v -> chooseFolder());
        playButton = button("Play", v -> startGame(GameFolder.saved(this)));
        column.addView(accessButton);
        column.addView(folderButton);
        column.addView(playButton);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(16, 18, 28));
        scroll.addView(column);
        return scroll;
    }

    private Button button(String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        button.setLayoutParams(params);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
