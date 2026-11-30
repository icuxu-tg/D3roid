package org.d3roid.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import java.util.Arrays;

/**
 * Launch settings screen: resource path, game module and extra command line.
 */
public class LauncherActivity extends Activity {
    public static final String PREFS = "d3roid";
    public static final String PREF_BASE_PATH = "base_path";
    public static final String PREF_GAME = "game";
    public static final String PREF_ARGS = "args";

    public static final String EXTRA_BASE_PATH = "org.d3roid.launcher.BASE_PATH";
    public static final String EXTRA_GAME = "org.d3roid.launcher.GAME";
    public static final String EXTRA_ARGS = "org.d3roid.launcher.ARGS";

    private static final int REQ_STORAGE = 1001;

    private static final String DEFAULT_BASE_PATH = "/sdcard/D3roid";

    private EditText editBasePath;
    private Spinner spinnerGame;
    private EditText editArgs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_launcher);

        editBasePath = findViewById(R.id.edit_base_path);
        spinnerGame = findViewById(R.id.spinner_game);
        editArgs = findViewById(R.id.edit_args);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.game_modes, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGame.setAdapter(adapter);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        editBasePath.setText(prefs.getString(PREF_BASE_PATH, DEFAULT_BASE_PATH));
        editArgs.setText(prefs.getString(PREF_ARGS, ""));

        String game = prefs.getString(PREF_GAME, "base");
        int gameIndex = Arrays.asList(getResources().getStringArray(R.array.game_modes))
                .indexOf(game);
        spinnerGame.setSelection(Math.max(gameIndex, 0));

        findViewById(R.id.button_launch).setOnClickListener(v -> launchGame());
        findViewById(R.id.button_storage).setOnClickListener(v -> requestStorageAccess());
    }

    private void launchGame() {
        String basePath = editBasePath.getText().toString().trim();
        if (TextUtils.isEmpty(basePath)) {
            basePath = DEFAULT_BASE_PATH;
            editBasePath.setText(basePath);
        }

        String game = spinnerGame.getSelectedItem().toString();
        String args = editArgs.getText().toString();

        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putString(PREF_BASE_PATH, basePath)
                .putString(PREF_GAME, game)
                .putString(PREF_ARGS, args)
                .apply();

        if (!hasStorageAccess()) {
            Toast.makeText(this, R.string.storage_needed, Toast.LENGTH_LONG).show();
            requestStorageAccess();
            return;
        }

        Intent intent = new Intent(this, GameActivity.class);
        intent.putExtra(EXTRA_BASE_PATH, basePath);
        intent.putExtra(EXTRA_GAME, game);
        intent.putExtra(EXTRA_ARGS, args);
        startActivity(intent);
    }

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
        }
    }
}
