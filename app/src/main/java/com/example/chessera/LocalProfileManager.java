package com.example.chessera;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/**
 * Manages the zero-account on-device player profile, visual preferences,
 * and per-mode Win/Loss/Draw counters in private SharedPreferences.
 */
public class LocalProfileManager {

    private static final String PREFS_NAME = "ChesseraLocalProfilePrefs";
    private static final String KEY_INITIALIZED = "profile_initialized";
    private static final String KEY_DISPLAY_NAME = "display_name";
    private static final String KEY_ACCENT_COLOR = "accent_color_argb";
    private static final String KEY_PREFERRED_BOARD_MODE = "preferred_board_mode";
    private static final String KEY_CREATED_AT = "created_at_ms";

    public static final String DEFAULT_DISPLAY_NAME = "Player";
    public static final String BOARD_MODE_2D = "2D";
    public static final String BOARD_MODE_3D = "3D";

    public static final String MODE_AI = "ai";
    public static final String MODE_PASS_AND_PLAY = "pass_and_play";
    public static final String MODE_FREESTYLE = "freestyle";
    public static final String MODE_LICHESS = "lichess";

    public static final int[] ACCENT_PALETTE = new int[] {
            0xFF4F46E5, // Indigo
            0xFF0EA5E9, // Sky Blue
            0xFF10B981, // Emerald
            0xFFF59E0B, // Amber
            0xFFEF4444, // Crimson
            0xFF8B5CF6, // Violet
            0xFF14B8A6, // Teal
            0xFFEC4899  // Rose
    };

    public static final class ModeStats {
        public final int wins;
        public final int losses;
        public final int draws;

        public ModeStats(int wins, int losses, int draws) {
            this.wins = Math.max(0, wins);
            this.losses = Math.max(0, losses);
            this.draws = Math.max(0, draws);
        }

        public int totalGames() {
            return wins + losses + draws;
        }
    }

    public static final class ProfileSnapshot {
        public final String displayName;
        public final String initials;
        public final int accentColorArgb;
        public final String preferredBoardMode;
        public final ModeStats aiStats;
        public final ModeStats passAndPlayStats;
        public final ModeStats freestyleStats;
        public final ModeStats lichessStats;
        public final long createdAtMs;

        public ProfileSnapshot(
                String displayName,
                String initials,
                int accentColorArgb,
                String preferredBoardMode,
                ModeStats aiStats,
                ModeStats passAndPlayStats,
                ModeStats freestyleStats,
                ModeStats lichessStats,
                long createdAtMs
        ) {
            this.displayName = displayName;
            this.initials = initials;
            this.accentColorArgb = accentColorArgb;
            this.preferredBoardMode = preferredBoardMode;
            this.aiStats = aiStats;
            this.passAndPlayStats = passAndPlayStats;
            this.freestyleStats = freestyleStats;
            this.lichessStats = lichessStats;
            this.createdAtMs = createdAtMs;
        }

        public int totalWins() {
            return aiStats.wins + passAndPlayStats.wins + freestyleStats.wins + lichessStats.wins;
        }

        public int totalLosses() {
            return aiStats.losses + passAndPlayStats.losses + freestyleStats.losses + lichessStats.losses;
        }

        public int totalDraws() {
            return aiStats.draws + passAndPlayStats.draws + freestyleStats.draws + lichessStats.draws;
        }

        public int totalGames() {
            return totalWins() + totalLosses() + totalDraws();
        }
    }

    private final SharedPreferences prefs;

    public LocalProfileManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        ensureInitialized();
    }

    private synchronized void ensureInitialized() {
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            prefs.edit()
                    .putBoolean(KEY_INITIALIZED, true)
                    .putString(KEY_DISPLAY_NAME, DEFAULT_DISPLAY_NAME)
                    .putInt(KEY_ACCENT_COLOR, ACCENT_PALETTE[0])
                    .putString(KEY_PREFERRED_BOARD_MODE, BOARD_MODE_2D)
                    .putLong(KEY_CREATED_AT, System.currentTimeMillis())
                    .apply();
        }
    }

    public ProfileSnapshot getSnapshot() {
        ensureInitialized();
        String name = sanitizeDisplayName(prefs.getString(KEY_DISPLAY_NAME, DEFAULT_DISPLAY_NAME));
        int color = prefs.getInt(KEY_ACCENT_COLOR, ACCENT_PALETTE[0]);
        String boardMode = normalizeBoardMode(prefs.getString(KEY_PREFERRED_BOARD_MODE, BOARD_MODE_2D));
        long createdAt = prefs.getLong(KEY_CREATED_AT, System.currentTimeMillis());
        return new ProfileSnapshot(
                name,
                computeInitials(name),
                color,
                boardMode,
                getStatsForMode(MODE_AI),
                getStatsForMode(MODE_PASS_AND_PLAY),
                getStatsForMode(MODE_FREESTYLE),
                getStatsForMode(MODE_LICHESS),
                createdAt
        );
    }

    public String getDisplayName() {
        ensureInitialized();
        return sanitizeDisplayName(prefs.getString(KEY_DISPLAY_NAME, DEFAULT_DISPLAY_NAME));
    }

    public synchronized String setDisplayName(String displayName) {
        String sanitized = sanitizeDisplayName(displayName);
        prefs.edit().putString(KEY_DISPLAY_NAME, sanitized).apply();
        return sanitized;
    }

    public int getAccentColorArgb() {
        ensureInitialized();
        return prefs.getInt(KEY_ACCENT_COLOR, ACCENT_PALETTE[0]);
    }

    public synchronized void setAccentColorArgb(int colorArgb) {
        prefs.edit().putInt(KEY_ACCENT_COLOR, colorArgb).apply();
    }

    public String getPreferredBoardMode() {
        ensureInitialized();
        return normalizeBoardMode(prefs.getString(KEY_PREFERRED_BOARD_MODE, BOARD_MODE_2D));
    }

    public synchronized void setPreferredBoardMode(String mode) {
        prefs.edit().putString(KEY_PREFERRED_BOARD_MODE, normalizeBoardMode(mode)).apply();
    }

    public ModeStats getStatsForMode(String rawMode) {
        String mode = normalizeModeKey(rawMode);
        return new ModeStats(
                prefs.getInt("w_" + mode, 0),
                prefs.getInt("l_" + mode, 0),
                prefs.getInt("d_" + mode, 0)
        );
    }

    /**
     * Updates W/L/D counters from a finished game result ("1-0", "0-1", or "1/2-1/2").
     */
    public synchronized void recordOutcome(String rawMode, String result, boolean localPlayedWhite) {
        String mode = normalizeModeKey(rawMode);
        String normalizedResult = result == null ? "" : result.trim();
        String counterPrefix;
        if ("1/2-1/2".equals(normalizedResult)) {
            counterPrefix = "d_";
        } else if ("1-0".equals(normalizedResult)) {
            counterPrefix = localPlayedWhite ? "w_" : "l_";
        } else if ("0-1".equals(normalizedResult)) {
            counterPrefix = localPlayedWhite ? "l_" : "w_";
        } else {
            return;
        }
        String key = counterPrefix + mode;
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply();
    }

    public synchronized void resetStats() {
        SharedPreferences.Editor editor = prefs.edit();
        String[] modes = new String[] {MODE_AI, MODE_PASS_AND_PLAY, MODE_FREESTYLE, MODE_LICHESS};
        for (String m : modes) {
            editor.putInt("w_" + m, 0).putInt("l_" + m, 0).putInt("d_" + m, 0);
        }
        editor.apply();
    }

    public static String sanitizeDisplayName(String raw) {
        if (raw == null) return DEFAULT_DISPLAY_NAME;
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        if (collapsed.isEmpty()) return DEFAULT_DISPLAY_NAME;
        if (collapsed.length() > 24) {
            collapsed = collapsed.substring(0, 24).trim();
        }
        return collapsed.isEmpty() ? DEFAULT_DISPLAY_NAME : collapsed;
    }

    public static String computeInitials(String name) {
        String clean = sanitizeDisplayName(name);
        String[] parts = clean.split(" ");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return ("" + Character.toUpperCase(parts[0].charAt(0))
                    + Character.toUpperCase(parts[1].charAt(0)));
        }
        if (clean.length() >= 2) {
            return clean.substring(0, 2).toUpperCase(Locale.ROOT);
        }
        return clean.toUpperCase(Locale.ROOT);
    }

    public static String normalizeBoardMode(String mode) {
        return BOARD_MODE_3D.equalsIgnoreCase(mode) ? BOARD_MODE_3D : BOARD_MODE_2D;
    }

    public static String normalizeModeKey(String rawMode) {
        if (rawMode == null) return MODE_AI;
        String lower = rawMode.trim().toLowerCase(Locale.ROOT);
        if (lower.equals(MODE_LICHESS) || lower.contains("online")) return MODE_LICHESS;
        if (lower.equals(MODE_PASS_AND_PLAY) || lower.equals("pass & play")) return MODE_PASS_AND_PLAY;
        if (lower.equals(MODE_FREESTYLE)) return MODE_FREESTYLE;
        return MODE_AI;
    }
}
