package com.example.chessera;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class EngineDownloader {

    public static final String ENGINE_ID_NOVICE = "novice_buddy";
    public static final String ENGINE_ID_CASUAL = "casual_club";
    public static final String ENGINE_ID_TACTICIAN = "tactician_ai";
    public static final String ENGINE_ID_LOZZA = "lozza_uci";
    public static final String ENGINE_ID_STOCKFISH_LITE = "stockfish_10_lite";
    public static final String ENGINE_ID_STOCKFISH_19 = "stockfish_19";

    public static final String ENGINE_URL = "https://raw.githubusercontent.com/tarun-me/chess-engines/refs/heads/main/stockfish-19-asm.js";
    public static final String FILE_NAME = "stockfish-19-asm.js";

    public static class EngineSpec {
        public final String id;
        public final String displayName;
        public final String thinkingStyle;
        public final String eloRange;
        public final String fileName;      // Empty for built-in offline engines
        public final String downloadUrl;   // Empty for built-in offline engines
        public final boolean isBuiltIn;
        public final boolean supportsSkillLevel;
        public final long estimatedSizeKb;

        public EngineSpec(String id, String displayName, String thinkingStyle, String eloRange,
                          String fileName, String downloadUrl, boolean isBuiltIn, boolean supportsSkillLevel,
                          long estimatedSizeKb) {
            this.id = id;
            this.displayName = displayName;
            this.thinkingStyle = thinkingStyle;
            this.eloRange = eloRange;
            this.fileName = fileName;
            this.downloadUrl = downloadUrl;
            this.isBuiltIn = isBuiltIn;
            this.supportsSkillLevel = supportsSkillLevel;
            this.estimatedSizeKb = estimatedSizeKb;
        }
    }

    public interface DownloadProgressListener {
        void onProgress(String engineId, long downloadedKb, float progressFraction);
        void onComplete(String engineId, long totalKb);
        void onError(String engineId, String message);
        default void onPaused(String engineId, long downloadedKb, float progressFraction) {}
    }

    private static final List<EngineSpec> CATALOG = Collections.unmodifiableList(Arrays.asList(
            new EngineSpec(
                    ENGINE_ID_NOVICE,
                    "Novice Buddy",
                    "Very Easy • Friendly Beginner",
                    "ELO 300–750",
                    "",
                    "",
                    true,
                    false,
                    0
            ),
            new EngineSpec(
                    ENGINE_ID_CASUAL,
                    "Casual Club Bot",
                    "Easy–Medium • Balanced Positional",
                    "ELO 700–1350",
                    "",
                    "",
                    true,
                    false,
                    0
            ),
            new EngineSpec(
                    ENGINE_ID_TACTICIAN,
                    "Sharp Tactician",
                    "Medium • Sharp Attacking Style",
                    "ELO 1100–1800",
                    "",
                    "",
                    true,
                    false,
                    0
            ),
            new EngineSpec(
                    ENGINE_ID_LOZZA,
                    "Lozza UCI Engine",
                    "Positional • Human-Like JS UCI",
                    "ELO 900–2300",
                    "lozza-uci.js",
                    "https://cdn.jsdelivr.net/gh/op12no2/lozza@master/lozza.js",
                    false,
                    false,
                    180
            ),
            new EngineSpec(
                    ENGINE_ID_STOCKFISH_LITE,
                    "Stockfish 10 Lite",
                    "Fast Tactical • Lightweight UCI",
                    "ELO 800–2800",
                    "stockfish-10-lite.js",
                    "https://cdn.jsdelivr.net/npm/stockfish.js@10.0.2/stockfish.js",
                    false,
                    true,
                    1250
            ),
            new EngineSpec(
                    ENGINE_ID_STOCKFISH_19,
                    "Stockfish 19",
                    "Grandmaster • Deep Calculation",
                    "ELO 1200–3500+",
                    "stockfish-19-asm.js",
                    ENGINE_URL,
                    false,
                    true,
                    2400
            )
    ));

    private static final ExecutorService DOWNLOAD_EXECUTOR = Executors.newCachedThreadPool();
    private static final ConcurrentHashMap<String, AtomicBoolean> PAUSE_FLAGS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, HttpURLConnection> ACTIVE_CONNECTIONS = new ConcurrentHashMap<>();

    public static void pauseDownload(String engineId) {
        if (engineId == null) return;
        AtomicBoolean flag = PAUSE_FLAGS.get(engineId);
        if (flag != null) {
            flag.set(true);
        }
        HttpURLConnection conn = ACTIVE_CONNECTIONS.get(engineId);
        if (conn != null) {
            DOWNLOAD_EXECUTOR.execute(() -> {
                try {
                    conn.disconnect();
                } catch (Exception ignored) {
                }
            });
        }
    }

    public static List<EngineSpec> getEngineCatalog() {
        return CATALOG;
    }

    public static EngineSpec findEngineById(String engineId) {
        if (engineId != null) {
            for (EngineSpec spec : CATALOG) {
                if (spec.id.equals(engineId)) {
                    return spec;
                }
            }
        }
        return CATALOG.get(CATALOG.size() - 1); // Default Stockfish 19
    }

    public static File getEngineFile(Context context, EngineSpec spec) {
        if (spec == null || spec.isBuiltIn || spec.fileName == null || spec.fileName.isEmpty()) {
            return null;
        }
        File enginesDir = new File(context.getFilesDir(), "engines");
        return new File(enginesDir, spec.fileName);
    }

    public static boolean isEngineInstalled(Context context, EngineSpec spec) {
        if (spec == null) return false;
        if (spec.isBuiltIn) return true;
        File f = getEngineFile(context, spec);
        return f != null && f.exists() && f.length() > 4096;
    }

    public static int countInstalledEngines(Context context) {
        int count = 0;
        for (EngineSpec spec : CATALOG) {
            if (isEngineInstalled(context, spec)) count++;
        }
        return count;
    }

    public static int countDownloadedExternalEngines(Context context) {
        int count = 0;
        for (EngineSpec spec : CATALOG) {
            if (!spec.isBuiltIn && isEngineInstalled(context, spec)) count++;
        }
        return count;
    }

    public static int countDownloadableCatalogEngines() {
        int count = 0;
        for (EngineSpec spec : CATALOG) {
            if (!spec.isBuiltIn) count++;
        }
        return count;
    }

    public static String getInstalledEngineSizeLabel(Context context, EngineSpec spec) {
        if (spec == null || spec.isBuiltIn) return "";
        File f = getEngineFile(context, spec);
        if (f == null || !f.exists() || f.length() <= 4096) return "";
        long kb = f.length() / 1024;
        if (kb >= 1024) {
            return String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0);
        }
        return kb + " KB";
    }

    public static boolean deleteEngine(Context context, EngineSpec spec) {
        if (spec == null || spec.isBuiltIn) return false;
        File f = getEngineFile(context, spec);
        boolean deleted = false;
        if (f != null && f.exists()) {
            deleted = f.delete();
        }
        File enginesDir = new File(context.getFilesDir(), "engines");
        File partFile = new File(enginesDir, spec.fileName + ".part");
        if (partFile.exists()) {
            partFile.delete();
        }
        return deleted;
    }

    public static void downloadEngine(Context context, EngineSpec spec, DownloadProgressListener listener) {
        if (spec == null || spec.isBuiltIn) {
            if (listener != null && spec != null) {
                new Handler(Looper.getMainLooper()).post(() -> listener.onComplete(spec.id, 0));
            }
            return;
        }
        Handler handler = new Handler(Looper.getMainLooper());
        AtomicBoolean pauseFlag = new AtomicBoolean(false);
        PAUSE_FLAGS.put(spec.id, pauseFlag);

        DOWNLOAD_EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            File tempFile = null;
            long total = 0;
            long expectedBytes = Math.max(spec.estimatedSizeKb, 100L) * 1024L;
            try {
                File enginesDir = new File(context.getFilesDir(), "engines");
                if (!enginesDir.exists()) enginesDir.mkdirs();
                File targetFile = new File(enginesDir, spec.fileName);
                tempFile = new File(enginesDir, spec.fileName + ".part");

                long existingBytes = (tempFile.exists() && tempFile.length() > 0) ? tempFile.length() : 0L;

                URL url = new URL(spec.downloadUrl);
                connection = (HttpURLConnection) url.openConnection();
                ACTIVE_CONNECTIONS.put(spec.id, connection);
                connection.setInstanceFollowRedirects(true);
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(20000);
                if (existingBytes > 0) {
                    connection.setRequestProperty("Range", "bytes=" + existingBytes + "-");
                }
                connection.connect();

                if (pauseFlag.get()) {
                    long kb = existingBytes / 1024;
                    float frac = existingBytes > 0 ? Math.max(0.02f, Math.min(0.96f, (float) existingBytes / (float) Math.max(expectedBytes, 1L))) : 0f;
                    if (listener != null) {
                        handler.post(() -> listener.onPaused(spec.id, kb, frac));
                    }
                    return;
                }

                int code = connection.getResponseCode();
                boolean isResumePartial = (code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0);
                if (code == 416 && existingBytes > 4096) {
                    // Range already complete
                    if (targetFile.exists()) targetFile.delete();
                    if (tempFile.renameTo(targetFile)) {
                        final long finalKb = targetFile.length() / 1024;
                        if (listener != null) {
                            handler.post(() -> listener.onComplete(spec.id, finalKb));
                        }
                        return;
                    }
                }
                if (code < 200 || code >= 300) {
                    throw new Exception("HTTP " + code);
                }

                long contentLength = connection.getContentLengthLong();
                if (isResumePartial) {
                    total = existingBytes;
                    if (contentLength > 0) {
                        expectedBytes = existingBytes + contentLength;
                    }
                } else {
                    total = 0;
                    if (contentLength > 0) {
                        expectedBytes = contentLength;
                    }
                }

                InputStream input = connection.getInputStream();
                FileOutputStream output = new FileOutputStream(tempFile, isResumePartial);

                byte[] buffer = new byte[8192];
                int read;
                long lastReportedKb = -1;

                // Report initial progress immediately once connected & streaming starts
                if (listener != null) {
                    final long initKb = total / 1024;
                    final float initFrac = Math.max(0.02f, Math.min(0.96f, (float) total / (float) Math.max(expectedBytes, 1L)));
                    handler.post(() -> listener.onProgress(spec.id, initKb, initFrac));
                }

                while ((read = input.read(buffer)) != -1) {
                    if (pauseFlag.get()) {
                        output.flush();
                        output.close();
                        input.close();
                        final long pausedKb = total / 1024;
                        final float pausedFrac = Math.max(0.02f, Math.min(0.96f, (float) total / (float) Math.max(expectedBytes, 1L)));
                        if (listener != null) {
                            handler.post(() -> listener.onPaused(spec.id, pausedKb, pausedFrac));
                        }
                        return;
                    }
                    total += read;
                    output.write(buffer, 0, read);
                    long kb = total / 1024;
                    if (kb != lastReportedKb && (kb % 8 == 0 || lastReportedKb == -1)) {
                        lastReportedKb = kb;
                        if (listener != null) {
                            final long progressKb = kb;
                            float rawFrac = (float) total / (float) Math.max(expectedBytes, 1L);
                            final float fraction = Math.max(0.02f, Math.min(0.97f, rawFrac));
                            handler.post(() -> listener.onProgress(spec.id, progressKb, fraction));
                        }
                    }
                }

                output.flush();
                output.close();
                input.close();

                if (pauseFlag.get()) {
                    final long pausedKb = total / 1024;
                    final float pausedFrac = Math.max(0.02f, Math.min(0.96f, (float) total / (float) Math.max(expectedBytes, 1L)));
                    if (listener != null) {
                        handler.post(() -> listener.onPaused(spec.id, pausedKb, pausedFrac));
                    }
                    return;
                }

                if (total < 4096) {
                    throw new Exception("Incomplete engine file");
                }
                if (targetFile.exists()) {
                    targetFile.delete();
                }
                if (!tempFile.renameTo(targetFile)) {
                    throw new Exception("Could not save engine file");
                }

                final long finalKb = targetFile.length() / 1024;
                if (listener != null) {
                    handler.post(() -> listener.onComplete(spec.id, finalKb));
                }
            } catch (Exception e) {
                if (pauseFlag.get()) {
                    final long pausedKb = total / 1024;
                    final float pausedFrac = total > 0 ? Math.max(0.02f, Math.min(0.96f, (float) total / (float) Math.max(expectedBytes, 1L))) : 0f;
                    if (listener != null) {
                        handler.post(() -> listener.onPaused(spec.id, pausedKb, pausedFrac));
                    }
                } else {
                    if (tempFile != null && tempFile.exists()) {
                        tempFile.delete();
                    }
                    final String msg = (e.getMessage() != null && !e.getMessage().isEmpty())
                            ? e.getMessage()
                            : "Network unavailable";
                    if (listener != null) {
                        handler.post(() -> listener.onError(spec.id, msg));
                    }
                }
            } finally {
                ACTIVE_CONNECTIONS.remove(spec.id);
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    public static void downloadEngine(Context context, TextView statusText) {
        downloadEngine(context, statusText, null);
    }

    public static void downloadEngine(Context context, TextView statusText, Runnable onComplete) {
        EngineSpec sf19 = findEngineById(ENGINE_ID_STOCKFISH_19);
        downloadEngine(context, sf19, new DownloadProgressListener() {
            @Override
            public void onProgress(String engineId, long downloadedKb, float progressFraction) {
                if (statusText != null) {
                    statusText.setText("Downloading Stockfish 19... " + downloadedKb + " KB");
                }
            }

            @Override
            public void onComplete(String engineId, long totalKb) {
                if (statusText != null) {
                    statusText.setText("Stockfish 19 Ready (" + totalKb + " KB) ✓");
                }
                if (onComplete != null) {
                    onComplete.run();
                }
            }

            @Override
            public void onError(String engineId, String message) {
                if (statusText != null) {
                    statusText.setText("Built-in Chess Engine Active (Offline Mode) ✓");
                }
            }
        });
    }
}
