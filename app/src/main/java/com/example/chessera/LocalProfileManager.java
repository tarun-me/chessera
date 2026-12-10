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
    private static final String KEY_TOTAL_PLAY_SECONDS = "total_play_seconds";
    private static final String KEY_TOTAL_MOVES_PLAYED = "total_moves_played";
    private static final String KEY_BEST_WIN_STREAK = "best_win_streak";
    private static final String KEY_MOVES_3D_PLAYED = "moves_3d_played";
    private static final String KEY_NO_UNDO_AI_WINS = "no_undo_ai_wins";
    private static final String KEY_NOTIFIED_ACHIEVEMENTS = "notified_achievement_ids";
    private static final String KEY_NOTIFIED_LEVEL = "notified_level";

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
        public final long totalPlaySeconds;
        public final int totalMovesPlayed;
        public final int bestWinStreak;
        public final int moves3DPlayed;
        public final int noUndoAiWins;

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
            this(displayName, initials, accentColorArgb, preferredBoardMode,
                    aiStats, passAndPlayStats, freestyleStats, lichessStats,
                    createdAtMs, 0L, 0, 0, 0, 0);
        }

        public ProfileSnapshot(
                String displayName,
                String initials,
                int accentColorArgb,
                String preferredBoardMode,
                ModeStats aiStats,
                ModeStats passAndPlayStats,
                ModeStats freestyleStats,
                ModeStats lichessStats,
                long createdAtMs,
                long totalPlaySeconds,
                int totalMovesPlayed,
                int bestWinStreak,
                int moves3DPlayed,
                int noUndoAiWins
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
            this.totalPlaySeconds = Math.max(0L, totalPlaySeconds);
            this.totalMovesPlayed = Math.max(0, totalMovesPlayed);
            this.bestWinStreak = Math.max(0, bestWinStreak);
            this.moves3DPlayed = Math.max(0, moves3DPlayed);
            this.noUndoAiWins = Math.max(0, noUndoAiWins);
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
        long totalPlaySec = prefs.getLong(KEY_TOTAL_PLAY_SECONDS, 0L);
        int totalMoves = prefs.getInt(KEY_TOTAL_MOVES_PLAYED, 0);
        int bestStreak = prefs.getInt(KEY_BEST_WIN_STREAK, 0);
        int moves3D = prefs.getInt(KEY_MOVES_3D_PLAYED, 0);
        int noUndoWins = prefs.getInt(KEY_NO_UNDO_AI_WINS, 0);
        return new ProfileSnapshot(
                name,
                computeInitials(name),
                color,
                boardMode,
                getStatsForMode(MODE_AI),
                getStatsForMode(MODE_PASS_AND_PLAY),
                getStatsForMode(MODE_FREESTYLE),
                getStatsForMode(MODE_LICHESS),
                createdAt,
                totalPlaySec,
                totalMoves,
                bestStreak,
                moves3D,
                noUndoWins
        );
    }

    public synchronized void addPlayTimeSeconds(long deltaSeconds) {
        if (deltaSeconds <= 0L) return;
        long current = prefs.getLong(KEY_TOTAL_PLAY_SECONDS, 0L);
        prefs.edit().putLong(KEY_TOTAL_PLAY_SECONDS, current + deltaSeconds).apply();
    }

    public synchronized void recordPlayerMove(boolean is3DMode) {
        int totalMoves = prefs.getInt(KEY_TOTAL_MOVES_PLAYED, 0) + 1;
        SharedPreferences.Editor ed = prefs.edit().putInt(KEY_TOTAL_MOVES_PLAYED, totalMoves);
        if (is3DMode) {
            int moves3d = prefs.getInt(KEY_MOVES_3D_PLAYED, 0) + 1;
            ed.putInt(KEY_MOVES_3D_PLAYED, moves3d);
        }
        ed.apply();
    }

    public synchronized void recordBestWinStreak(int streak) {
        if (streak <= 0) return;
        int currentBest = prefs.getInt(KEY_BEST_WIN_STREAK, 0);
        if (streak > currentBest) {
            prefs.edit().putInt(KEY_BEST_WIN_STREAK, streak).apply();
        }
    }

    public synchronized void recordNoUndoAiWin() {
        int current = prefs.getInt(KEY_NO_UNDO_AI_WINS, 0);
        prefs.edit().putInt(KEY_NO_UNDO_AI_WINS, current + 1).apply();
    }

    public synchronized boolean markAchievementNotifiedIfNew(String medalId) {
        if (medalId == null || medalId.trim().isEmpty()) return false;
        String clean = medalId.trim();
        String existing = prefs.getString(KEY_NOTIFIED_ACHIEVEMENTS, "");
        String paddedExisting = "," + (existing == null ? "" : existing) + ",";
        if (paddedExisting.contains("," + clean + ",")) {
            return false;
        }
        String updated = (existing == null || existing.isEmpty()) ? clean : (existing + "," + clean);
        prefs.edit().putString(KEY_NOTIFIED_ACHIEVEMENTS, updated).apply();
        return true;
    }

    public synchronized boolean markLevelNotifiedIfHigher(int currentLevel) {
        int highest = prefs.getInt(KEY_NOTIFIED_LEVEL, 1);
        if (currentLevel > highest) {
            prefs.edit().putInt(KEY_NOTIFIED_LEVEL, currentLevel).apply();
            return true;
        }
        return false;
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
