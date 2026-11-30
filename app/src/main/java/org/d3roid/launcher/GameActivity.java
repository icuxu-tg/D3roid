package org.d3roid.launcher;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * SDLActivity that boots libdhewm3.so and hosts the touch overlay on top of
 * SDL's SurfaceView. The renderer is never touched from Java.
 */
public class GameActivity extends SDLActivity {
    private static String[] sArgs = new String[0];

    private TouchOverlayView overlay;

    @Override
    protected String[] getLibraries() {
        // SDL2 first (its Java glue lives there), then the engine. The engine's
        // DT_NEEDED entries (libSDL2.so, libopenal.so) resolve from
        // nativeLibraryDir, which SDLActivity adds to the linker namespace.
        return new String[]{"SDL2", "dhewm3"};
    }

    @Override
    protected String getMainFunction() {
        return "SDL_main";
    }

    @Override
    protected String[] getArguments() {
        return sArgs;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Intent intent = getIntent();

        String basePath = intent.getStringExtra(LauncherActivity.EXTRA_BASE_PATH);
        if (basePath == null || basePath.isEmpty()) {
            basePath = "/sdcard/D3roid";
        }

        String game = intent.getStringExtra(LauncherActivity.EXTRA_GAME);
        if (game == null || game.isEmpty()) {
            game = "base";
        }

        String extraArgs = intent.getStringExtra(LauncherActivity.EXTRA_ARGS);

        File saveDir = getExternalFilesDir(null);
        if (saveDir == null) {
            saveDir = getFilesDir();
        }
        String savePath = saveDir.getAbsolutePath();

        sArgs = buildArgs(basePath, savePath, game, extraArgs);

        super.onCreate(savedInstanceState);

        List<String> argv = new ArrayList<>();
        for (String arg : sArgs) {
            argv.add(arg);
        }
        NativeBridge.configure(basePath, savePath, game,
                getApplicationInfo().nativeLibraryDir, argv);

        overlay = new TouchOverlayView(this);
        overlay.setFocusable(false);
        addContentView(overlay, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUi();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUi();
        }
    }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private static String[] buildArgs(String basePath, String savePath,
                                      String game, String extraArgs) {
        List<String> args = new ArrayList<>();

        args.add("+set");
        args.add("fs_basepath");
        args.add(basePath);

        args.add("+set");
        args.add("fs_savepath");
        args.add(savePath);

        args.add("+set");
        args.add("fs_game");
        args.add(game);

        args.add("+set");
        args.add("r_fullscreen");
        args.add("1");

        args.add("+set");
        args.add("in_joystick");
        args.add("0");

        if (extraArgs != null) {
            for (String token : extraArgs.trim().split("\\s+")) {
                if (!token.isEmpty()) {
                    args.add(token);
                }
            }
        }

        return args.toArray(new String[0]);
    }
}
