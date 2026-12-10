package com.example.chessera;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.InputStream;

/**
 * Manager for the offline bundled Three.js 3D Chessboard runtime (`assets/board3d/`).
 * Ships human-readable MIT-licensed `three.js` & `OrbitControls.js` inside the APK so
 * 3D mode works 100% offline with zero external CDN fetches for F-Droid compliance.
 */
public class Board3DDownloader {

    public static final String DIR_NAME = "board3d";
    public static final String THREE_FILE_NAME = "three.js";
    public static final String CONTROLS_FILE_NAME = "OrbitControls.js";

    private static final long THREE_ESTIMATED_BYTES = 1_100_000L;
    private static final long CONTROLS_ESTIMATED_BYTES = 26_000L;
    public static final long ESTIMATED_TOTAL_KB = (THREE_ESTIMATED_BYTES + CONTROLS_ESTIMATED_BYTES) / 1024L;

    public interface DownloadProgressListener {
        void onProgress(long downloadedKb, float progressFraction);
        void onComplete(long totalKb);
        void onError(String message);
        default void onPaused(long downloadedKb, float progressFraction) {}
    }

    public static File getBoard3DDir(Context context) {
        return new File(context.getFilesDir(), DIR_NAME);
    }

    public static File getThreeFile(Context context) {
        return new File(getBoard3DDir(context), THREE_FILE_NAME);
    }

    public static File getControlsFile(Context context) {
        return new File(getBoard3DDir(context), CONTROLS_FILE_NAME);
    }

    public static boolean isBundledInApk(Context context) {
        if (context == null) return false;
        try (InputStream three = context.getAssets().open(DIR_NAME + "/" + THREE_FILE_NAME);
             InputStream controls = context.getAssets().open(DIR_NAME + "/" + CONTROLS_FILE_NAME)) {
            return three != null && controls != null;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isInstalled(Context context) {
        if (context == null) return false;
        if (isBundledInApk(context)) return true;
        File three = getThreeFile(context);
        File controls = getControlsFile(context);
        return three.exists() && three.length() > 100_000L
                && controls.exists() && controls.length() > 4_096L;
    }

    public static String getInstalledSizeLabel(Context context) {
        if (isBundledInApk(context)) {
            return "Bundled Offline";
        }
        if (!isInstalled(context)) return "";
        long bytes = getThreeFile(context).length() + getControlsFile(context).length();
        long kb = bytes / 1024L;
        if (kb >= 1024L) {
            return String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0);
        }
        return kb + " KB";
    }

    public static void pauseDownload() {
        // Bundled offline; nothing to pause.
    }

    public static boolean deleteBoard3D(Context context) {
        if (context == null) return false;
        File dir = getBoard3DDir(context);
        boolean deletedAny = false;
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.delete()) {
                        deletedAny = true;
                    }
                }
            }
            dir.delete();
        }
        return deletedAny;
    }

    public static void downloadBoard3D(Context context, DownloadProgressListener listener) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        final Handler mainHandler = new Handler(Looper.getMainLooper());

        if (isInstalled(appCtx)) {
            if (listener != null) {
                mainHandler.post(() -> listener.onComplete(ESTIMATED_TOTAL_KB));
            }
            return;
        }
        if (listener != null) {
            mainHandler.post(() -> listener.onError("3D assets missing from bundle."));
        }
    }
}
