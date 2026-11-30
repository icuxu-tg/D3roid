package org.d3roid.launcher;

import android.util.Log;

import java.util.List;

/**
 * Single JNI entry point between the Java launcher / touch overlay and the
 * native engine (libdhewm3.so).
 */
public final class NativeBridge {
    private static final String TAG = "D3roidNative";

    private static final boolean sLoaded;

    static {
        boolean loaded = false;
        try {
            System.loadLibrary("SDL2");
            System.loadLibrary("dhewm3");
            loaded = true;
        } catch (Throwable t) {
            Log.e(TAG, "Unable to load native D3roid libraries", t);
        }
        sLoaded = loaded;
    }

    private NativeBridge() {
    }

    public static boolean isLoaded() {
        return sLoaded;
    }

    public static void configure(String basePath, String savePath, String game,
                                 String nativeLibDir, List<String> argv) {
        if (!sLoaded) {
            return;
        }
        try {
            nativeConfigure(basePath, savePath, game, nativeLibDir,
                    argv.toArray(new String[0]));
        } catch (Throwable t) {
            Log.e(TAG, "nativeConfigure failed", t);
        }
    }

    /**
     * True while the engine wants an absolute cursor (menus, PDA, terminals),
     * false during normal gameplay where the right side drives relative look.
     */
    public static boolean isUiMode() {
        if (!sLoaded) {
            return false;
        }
        try {
            return nativeIsUiMode();
        } catch (Throwable t) {
            return false;
        }
    }

    private static native void nativeConfigure(String basePath, String savePath,
                                               String game, String nativeLibDir,
                                               String[] argv);

    private static native boolean nativeIsUiMode();
}
