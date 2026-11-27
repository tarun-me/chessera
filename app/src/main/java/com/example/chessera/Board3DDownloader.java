package com.example.chessera;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * On-demand downloader & storage manager for the optional 3D Chessboard runtime pack
 * (`three.min.js` + `OrbitControls.js`, ~613 KB total). Keeps the base APK lightweight
 * while allowing users to download (with pause/resume) or delete 3D support anytime.
 */
public class Board3DDownloader {

    public static final String DIR_NAME = "board3d";
    public static final String THREE_FILE_NAME = "three.min.js";
    public static final String CONTROLS_FILE_NAME = "OrbitControls.js";

    private static final String THREE_URL =
            "https://cdn.jsdelivr.net/npm/three@0.145.0/build/three.min.js";
    private static final String CONTROLS_URL =
            "https://cdn.jsdelivr.net/npm/three@0.145.0/examples/js/controls/OrbitControls.js";

    private static final long THREE_ESTIMATED_BYTES = 602_000L;
    private static final long CONTROLS_ESTIMATED_BYTES = 26_000L;
    public static final long ESTIMATED_TOTAL_KB = (THREE_ESTIMATED_BYTES + CONTROLS_ESTIMATED_BYTES) / 1024L;

    public interface DownloadProgressListener {
        void onProgress(long downloadedKb, float progressFraction);
        void onComplete(long totalKb);
        void onError(String message);
        default void onPaused(long downloadedKb, float progressFraction) {}
    }

    private static final ExecutorService DOWNLOAD_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean PAUSE_FLAG = new AtomicBoolean(false);
    private static final AtomicReference<HttpURLConnection> ACTIVE_CONNECTION = new AtomicReference<>(null);

    public static File getBoard3DDir(Context context) {
        return new File(context.getFilesDir(), DIR_NAME);
    }

    public static File getThreeFile(Context context) {
        return new File(getBoard3DDir(context), THREE_FILE_NAME);
    }

    public static File getControlsFile(Context context) {
        return new File(getBoard3DDir(context), CONTROLS_FILE_NAME);
    }

    public static boolean isInstalled(Context context) {
        if (context == null) return false;
        File three = getThreeFile(context);
        File controls = getControlsFile(context);
        return three.exists() && three.length() > 100_000L
                && controls.exists() && controls.length() > 4_096L;
    }

    public static String getInstalledSizeLabel(Context context) {
        if (!isInstalled(context)) return "";
        long bytes = getThreeFile(context).length() + getControlsFile(context).length();
        long kb = bytes / 1024L;
        if (kb >= 1024L) {
            return String.format(Locale.US, "%.1f MB", kb / 1024.0);
        }
        return kb + " KB";
    }

    public static void pauseDownload() {
        PAUSE_FLAG.set(true);
        HttpURLConnection conn = ACTIVE_CONNECTION.get();
        if (conn != null) {
            new Thread(() -> {
                try {
                    conn.disconnect();
                } catch (Exception ignored) {
                }
            }).start();
        }
    }

    public static boolean deleteBoard3D(Context context) {
        if (context == null) return false;
        pauseDownload();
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
            long kb = (getThreeFile(appCtx).length() + getControlsFile(appCtx).length()) / 1024L;
            if (listener != null) {
                mainHandler.post(() -> listener.onComplete(kb));
            }
            return;
        }

        PAUSE_FLAG.set(false);

        DOWNLOAD_EXECUTOR.execute(() -> {
            File dir = getBoard3DDir(appCtx);
            if (!dir.exists()) {
                dir.mkdirs();
            }

            String[] urls = new String[]{THREE_URL, CONTROLS_URL};
            String[] names = new String[]{THREE_FILE_NAME, CONTROLS_FILE_NAME};
            long[] minValidSizes = new long[]{100_000L, 4_096L};
            long[] estimatedSizes = new long[]{THREE_ESTIMATED_BYTES, CONTROLS_ESTIMATED_BYTES};

            long totalExpectedBytes = THREE_ESTIMATED_BYTES + CONTROLS_ESTIMATED_BYTES;
            long completedPriorBytes = 0L;

            try {
                for (int i = 0; i < urls.length; i++) {
                    File targetFile = new File(dir, names[i]);
                    File partFile = new File(dir, names[i] + ".part");

                    if (targetFile.exists() && targetFile.length() > minValidSizes[i]) {
                        completedPriorBytes += targetFile.length();
                        continue;
                    }

                    long existingBytes = (partFile.exists() && partFile.length() > 0) ? partFile.length() : 0L;
                    HttpURLConnection connection = null;

                    try {
                        URL url = new URL(urls[i]);
                        connection = (HttpURLConnection) url.openConnection();
                        ACTIVE_CONNECTION.set(connection);
                        connection.setInstanceFollowRedirects(true);
                        connection.setConnectTimeout(12000);
                        connection.setReadTimeout(20000);
                        if (existingBytes > 0) {
                            connection.setRequestProperty("Range", "bytes=" + existingBytes + "-");
                        }
                        connection.connect();

                        if (PAUSE_FLAG.get()) {
                            long totalNow = completedPriorBytes + existingBytes;
                            postPaused(mainHandler, listener, totalNow, totalExpectedBytes);
                            return;
                        }

                        int code = connection.getResponseCode();
                        boolean isResumePartial = (code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0);

                        if (code == 416 && existingBytes > minValidSizes[i]) {
                            if (targetFile.exists()) targetFile.delete();
                            if (partFile.renameTo(targetFile)) {
                                completedPriorBytes += targetFile.length();
                                continue;
                            }
                        }

                        if (code < 200 || code >= 300) {
                            throw new Exception("HTTP " + code);
                        }

                        long contentLength = connection.getContentLengthLong();
                        long fileTotal = isResumePartial ? existingBytes : 0L;
                        if (contentLength > 0) {
                            long actualFileSize = isResumePartial ? (existingBytes + contentLength) : contentLength;
                            long remainingEst = 0L;
                            for (int j = i + 1; j < estimatedSizes.length; j++) {
                                remainingEst += estimatedSizes[j];
                            }
                            totalExpectedBytes = Math.max(1L, completedPriorBytes + actualFileSize + remainingEst);
                        }

                        // Immediately notify connected / streaming progress
                        postProgress(mainHandler, listener, completedPriorBytes + fileTotal, totalExpectedBytes);

                        try (InputStream input = connection.getInputStream();
                             FileOutputStream output = new FileOutputStream(partFile, isResumePartial)) {
                            byte[] buffer = new byte[8192];
                            int read;
                            long lastReportedKb = -1L;

                            while ((read = input.read(buffer)) != -1) {
                                if (PAUSE_FLAG.get()) {
                                    output.flush();
                                    postPaused(mainHandler, listener, completedPriorBytes + fileTotal, totalExpectedBytes);
                                    return;
                                }
                                fileTotal += read;
                                output.write(buffer, 0, read);

                                long combinedBytes = completedPriorBytes + fileTotal;
                                long combinedKb = combinedBytes / 1024L;
                                if (combinedKb != lastReportedKb && (combinedKb % 8 == 0 || lastReportedKb == -1L)) {
                                    lastReportedKb = combinedKb;
                                    postProgress(mainHandler, listener, combinedBytes, totalExpectedBytes);
                                }
                            }
                            output.flush();
                        }

                        if (partFile.length() <= minValidSizes[i]) {
                            partFile.delete();
                            throw new Exception("Incomplete file (" + names[i] + ")");
                        }

                        if (targetFile.exists()) targetFile.delete();
                        if (!partFile.renameTo(targetFile)) {
                            throw new Exception("Failed to save " + names[i]);
                        }
                        completedPriorBytes += targetFile.length();
                    } finally {
                        ACTIVE_CONNECTION.compareAndSet(connection, null);
                        if (connection != null) {
                            try {
                                connection.disconnect();
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }

                if (isInstalled(appCtx)) {
                    final long finalKb = (getThreeFile(appCtx).length() + getControlsFile(appCtx).length()) / 1024L;
                    if (listener != null) {
                        mainHandler.post(() -> listener.onComplete(finalKb));
                    }
                } else {
                    if (listener != null) {
                        mainHandler.post(() -> listener.onError("3D board pack verification failed"));
                    }
                }
            } catch (Exception e) {
                if (PAUSE_FLAG.get()) {
                    long partialBytes = getCurrentDownloadedBytes(appCtx);
                    postPaused(mainHandler, listener, partialBytes, totalExpectedBytes);
                } else if (listener != null) {
                    final String msg = (e.getMessage() != null && !e.getMessage().isEmpty())
                            ? e.getMessage()
                            : "Network error";
                    mainHandler.post(() -> listener.onError(msg));
                }
            }
        });
    }

    private static long getCurrentDownloadedBytes(Context context) {
        long sum = 0L;
        File dir = getBoard3DDir(context);
        if (dir.exists() && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    sum += f.length();
                }
            }
        }
        return sum;
    }

    private static void postProgress(Handler handler, DownloadProgressListener listener, long bytes, long expected) {
        if (listener == null) return;
        final long kb = bytes / 1024L;
        final float frac = Math.max(0.02f, Math.min(0.97f, (float) bytes / (float) Math.max(expected, 1L)));
        handler.post(() -> listener.onProgress(kb, frac));
    }

    private static void postPaused(Handler handler, DownloadProgressListener listener, long bytes, long expected) {
        if (listener == null) return;
        final long kb = bytes / 1024L;
        final float frac = bytes > 0
                ? Math.max(0.02f, Math.min(0.96f, (float) bytes / (float) Math.max(expected, 1L)))
                : 0f;
        handler.post(() -> listener.onPaused(kb, frac));
    }
}
