package com.example.chessera;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manages app settings (Volume, Sound Effects, Haptics, AI Difficulty, Board Wood Theme,
 * Legal Move Hints, Coordinates) and synthesizes realistic 3D wooden chess sound effects offline.
 */
public class SoundAndSettingsManager {

    private static final String PREFS_NAME = "ChesseraSettingsPrefs";
    private static final String KEY_SOUND_ENABLED = "sound_enabled";
    private static final String KEY_SOUND_VOLUME = "sound_volume"; // 0 to 100
    private static final String KEY_VIBRATION_ENABLED = "vibration_enabled";
    private static final String KEY_HAPTIC_INTENSITY = "haptic_intensity"; // 10 to 100
    private static final String KEY_SHOW_LEGAL_MOVES = "show_legal_moves";
    private static final String KEY_SHOW_COORDINATES = "show_coordinates";
    private static final String KEY_AI_DIFFICULTY = "ai_difficulty"; // 1=Bot, 2=Rookie, 3=Warrior, 4=Master, 5=Grandmaster, 6=GOD
    private static final String KEY_WOOD_STYLE = "wood_style"; // 0..7 Board styles (Wood, Tournament Green, Lichess, Ocean, Marble, Slate)
    private static final String KEY_PIECE_STYLE = "chess_piece_style"; // 0..8 Piece styles (Neo, CBurnett, Merida, Wood, Royal Gold, Alpha, Crystal, Minimal, Disc)
    private static final String KEY_AUTO_SAVE_ENABLED = "auto_save_enabled";
    private static final String KEY_SAVED_GAME_STATE = "saved_game_state";
    private static final String KEY_SAVED_GAME_SUMMARY = "saved_game_summary";
    private static final String KEY_UI_APPEARANCE_MODE = "ui_appearance_mode"; // 0=iOS Dark, 1=iOS Light, 2=iOS Midnight
    private static final String KEY_APPLE_FONT_STYLE = "apple_font_style"; // 0=SF Pro, 1=SF Rounded, 2=New York
    private static final String KEY_ACCENT_COLOR_INDEX = "accent_color_index"; // 0=iOS Blue, 1=Gold, 2=Emerald, 3=Indigo
    private static final String KEY_LOW_PROCESSOR_AMOLED_MODE = "low_processor_amoled_mode";
    private static final String KEY_NOTHING_LIGHT_MODE = "nothing_minimal_light_mode";
    private static final String KEY_REDUCE_ANIMATIONS = "reduce_animations_mode";
    private static final String KEY_REDUCE_GLASS_EFFECT = "reduce_glass_effect_mode";
    private static final String KEY_PAUSE_AMBIENT_LIGHTING = "pause_ambient_lighting_mode";
    private static final String KEY_USE_BITCHORD_TAB_TRAY = "use_bitchord_tab_tray";
    private static final String KEY_MINIMAL_SWIPEABLE_TRAY = "minimal_swipeable_tray";
    private static final String KEY_FIRST_LAUNCH_OPT_DONE = "first_launch_optimization_done";
    private static final String KEY_SELECTED_ENGINE_ID = "selected_chess_engine_id";
    private static final String KEY_MAX_UNLOCKED_PREFIX = "engine_max_unlocked_level_";
    private static final String KEY_SAVED_GAME_USED_UNDO = "saved_game_used_undo";
    private static final String KEY_PVP_OPPOSITE_PIECES = "pvp_opposite_pieces";
    private static final String KEY_PVP_3D_AUTO_ROTATE = "pvp_3d_auto_rotate";
    private static final String KEY_3D_WOODEN_PIECES = "board_3d_wooden_pieces";
    private static final String KEY_3D_ROTATION_MODE = "board_3d_rotation_mode"; // 0 = Back & Forth (+180/-180), 1 = One-Way (+180/+180), 2 = Face-to-Face Top Tilt
    private static final String KEY_3D_LOCK_CAMERA = "board_3d_lock_camera";
    private static final String KEY_PROFILE_BANNER_BG = "profile_banner_bg"; // 0..7
    private static final String KEY_PROFILE_BANNER_PIECE = "profile_banner_piece"; // 0=K, 1=Q, 2=R, 3=B, 4=N, 5=P
    private static final String KEY_PROFILE_BANNER_PIECE_WHITE = "profile_banner_piece_white";
    private static final String KEY_PROFILE_BANNER_PIECE_STYLE = "profile_banner_piece_style"; // 0..8
    private static final String KEY_APP_LOGO_SYNC_BANNER = "app_logo_sync_with_banner";
    private static final String KEY_APP_LOGO_BG = "app_logo_bg"; // 0..7
    private static final String KEY_APP_LOGO_PIECE = "app_logo_piece"; // 0..5
    private static final String KEY_APP_LOGO_PIECE_WHITE = "app_logo_piece_white";
    private static final String KEY_APP_LOGO_PIECE_STYLE = "app_logo_piece_style"; // 0..8

    public static final int ROTATION_MODE_BACK_AND_FORTH = 0;
    public static final int ROTATION_MODE_ONE_WAY = 1;
    public static final int ROTATION_MODE_FACE_TO_FACE = 2;

    public static final int DIFFICULTY_COUNT = 6;

    private final Context context;
    private final SharedPreferences prefs;
    private final ExecutorService audioExecutor = Executors.newFixedThreadPool(4);
    private final Random random = new Random();

    private boolean soundEnabled;
    private int soundVolume; // 0..100
    private boolean vibrationEnabled;
    private int hapticIntensity; // 10..100
    private boolean showLegalMoves;
    private boolean showCoordinates;
    private boolean autoSaveEnabled;
    private boolean lowProcessorAmoledMode;
    private boolean nothingLightMode;
    private boolean reduceAnimations;
    private boolean reduceGlassEffect;
    private boolean pauseAmbientLighting;
    private boolean useBitChordTabTray;
    private boolean minimalSwipeableTray;
    private boolean pvpOppositePieces;
    private boolean pvp3DAutoRotate;
    private boolean woodenPieces3D;
    private int board3DRotationMode;
    private boolean board3DLockCamera;
    private int aiDifficulty;
    private String tempUnlockedEngineId = null;
    private int tempUnlockedLevel = -1;
    private int woodStyle;
    private int pieceStyle;
    private int profileBannerBg;
    private int profileBannerPiece;
    private boolean profileBannerPieceWhite;
    private int profileBannerPieceStyle;
    private boolean appLogoSyncWithBanner;
    private int appLogoBg;
    private int appLogoPiece;
    private boolean appLogoPieceWhite;
    private int appLogoPieceStyle;
    private int uiAppearanceMode;
    private int appleFontStyle;
    private int accentColorIndex;
    private String selectedEngineId;

    public SoundAndSettingsManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        loadSettings();
    }

    private void loadSettings() {
        soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true);
        soundVolume = prefs.getInt(KEY_SOUND_VOLUME, 85);
        vibrationEnabled = prefs.getBoolean(KEY_VIBRATION_ENABLED, true);
        hapticIntensity = prefs.getInt(KEY_HAPTIC_INTENSITY, 75);
        showLegalMoves = prefs.getBoolean(KEY_SHOW_LEGAL_MOVES, true);
        showCoordinates = prefs.getBoolean(KEY_SHOW_COORDINATES, true);
        autoSaveEnabled = prefs.getBoolean(KEY_AUTO_SAVE_ENABLED, true);
        applyFirstLaunchHardwareDefaultsIfNeeded();
        boolean defaultLowEndDeviceMode = Build.VERSION.SDK_INT <= Build.VERSION_CODES.R;
        lowProcessorAmoledMode = prefs.getBoolean(KEY_LOW_PROCESSOR_AMOLED_MODE, defaultLowEndDeviceMode);
        nothingLightMode = prefs.getBoolean(KEY_NOTHING_LIGHT_MODE, false);
        reduceAnimations = prefs.getBoolean(KEY_REDUCE_ANIMATIONS, false);
        reduceGlassEffect = prefs.getBoolean(KEY_REDUCE_GLASS_EFFECT, false);
        pauseAmbientLighting = prefs.getBoolean(KEY_PAUSE_AMBIENT_LIGHTING, false);
        useBitChordTabTray = prefs.getBoolean(KEY_USE_BITCHORD_TAB_TRAY, true);
        minimalSwipeableTray = prefs.getBoolean(KEY_MINIMAL_SWIPEABLE_TRAY, true);
        pvpOppositePieces = prefs.getBoolean(KEY_PVP_OPPOSITE_PIECES, true);
        pvp3DAutoRotate = prefs.getBoolean(KEY_PVP_3D_AUTO_ROTATE, true);
        woodenPieces3D = prefs.getBoolean(KEY_3D_WOODEN_PIECES, true);
        board3DRotationMode = prefs.getInt(KEY_3D_ROTATION_MODE, ROTATION_MODE_FACE_TO_FACE);
        board3DLockCamera = prefs.getBoolean(KEY_3D_LOCK_CAMERA, false);
        aiDifficulty = prefs.getInt(KEY_AI_DIFFICULTY, 1);
        woodStyle = prefs.getInt(KEY_WOOD_STYLE, 0);
        pieceStyle = prefs.getInt(KEY_PIECE_STYLE, ChessPieceVectorRenderer.PIECE_STYLE_NEO);
        profileBannerBg = prefs.getInt(KEY_PROFILE_BANNER_BG, 0);
        profileBannerPiece = prefs.getInt(KEY_PROFILE_BANNER_PIECE, 0);
        profileBannerPieceWhite = prefs.getBoolean(KEY_PROFILE_BANNER_PIECE_WHITE, true);
        profileBannerPieceStyle = prefs.getInt(KEY_PROFILE_BANNER_PIECE_STYLE, pieceStyle);
        appLogoSyncWithBanner = prefs.getBoolean(KEY_APP_LOGO_SYNC_BANNER, true);
        appLogoBg = prefs.getInt(KEY_APP_LOGO_BG, resolveLogoBgForBoardStyle(woodStyle));
        appLogoPiece = prefs.getInt(KEY_APP_LOGO_PIECE, 0);
        appLogoPieceWhite = prefs.getBoolean(KEY_APP_LOGO_PIECE_WHITE, true);
        appLogoPieceStyle = prefs.getInt(KEY_APP_LOGO_PIECE_STYLE, pieceStyle);
        uiAppearanceMode = prefs.getInt(KEY_UI_APPEARANCE_MODE, 0);
        appleFontStyle = prefs.getInt(KEY_APPLE_FONT_STYLE, 0);
        accentColorIndex = prefs.getInt(KEY_ACCENT_COLOR_INDEX, 0);
        selectedEngineId = prefs.getString(KEY_SELECTED_ENGINE_ID, EngineDownloader.ENGINE_ID_STOCKFISH_19);
        int maxAllowed = getMaxUnlockedLevel(selectedEngineId);
        if (aiDifficulty > maxAllowed) {
            aiDifficulty = maxAllowed;
        }
    }

    /**
     * Runs once on first app launch to tune graphics, blur, and animations to the device's
     * Android version, RAM tier, and system animator scale without overriding future manual changes.
     */
    private void applyFirstLaunchHardwareDefaultsIfNeeded() {
        if (prefs.getBoolean(KEY_FIRST_LAUNCH_OPT_DONE, false)) {
            return;
        }
        boolean isLowEndOs = Build.VERSION.SDK_INT <= Build.VERSION_CODES.R;
        boolean isLowRamFlag = false;
        long totalRamMb = 0L;
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                isLowRamFlag = am.isLowRamDevice();
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                totalRamMb = mi.totalMem / (1024L * 1024L);
            }
        } catch (Exception ignored) {
        }

        boolean isUnder3GbRam = totalRamMb > 0L && totalRamMb < 3200L;
        boolean isMidRangeRam = totalRamMb > 0L && totalRamMb <= 4400L;
        boolean systemAnimationsDisabled = false;
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
            );
            systemAnimationsDisabled = (scale <= 0.0f);
        } catch (Exception ignored) {
        }

        SharedPreferences.Editor editor = prefs.edit();
        if (!prefs.contains(KEY_LOW_PROCESSOR_AMOLED_MODE) && (isLowEndOs || isLowRamFlag || isUnder3GbRam)) {
            editor.putBoolean(KEY_LOW_PROCESSOR_AMOLED_MODE, true);
        }
        if (!prefs.contains(KEY_PAUSE_AMBIENT_LIGHTING) && (isLowEndOs || isLowRamFlag || isMidRangeRam)) {
            editor.putBoolean(KEY_PAUSE_AMBIENT_LIGHTING, true);
        }
        if (!prefs.contains(KEY_REDUCE_ANIMATIONS) && systemAnimationsDisabled) {
            editor.putBoolean(KEY_REDUCE_ANIMATIONS, true);
        }
        editor.putBoolean(KEY_FIRST_LAUNCH_OPT_DONE, true);
        editor.apply();
    }

    public int getMaxUnlockedLevel(String engineId) {
        String id = (engineId != null && !engineId.isEmpty()) ? engineId : EngineDownloader.ENGINE_ID_STOCKFISH_19;
        int lvl = prefs.getInt(KEY_MAX_UNLOCKED_PREFIX + id, 1);
        return Math.max(1, Math.min(DIFFICULTY_COUNT, lvl));
    }

    public void setMaxUnlockedLevel(String engineId, int level) {
        String id = (engineId != null && !engineId.isEmpty()) ? engineId : EngineDownloader.ENGINE_ID_STOCKFISH_19;
        int clamped = Math.max(1, Math.min(DIFFICULTY_COUNT, level));
        prefs.edit().putInt(KEY_MAX_UNLOCKED_PREFIX + id, clamped).apply();
    }

    public java.util.Map<String, Integer> getAllUnlockedEngineLevels() {
        java.util.Map<String, Integer> map = new java.util.HashMap<>();
        for (EngineDownloader.EngineSpec spec : EngineDownloader.getEngineCatalog()) {
            map.put(spec.id, getMaxUnlockedLevel(spec.id));
        }
        return map;
    }

    public boolean isLevelUnlocked(String engineId, int level) {
        return level <= getMaxUnlockedLevel(engineId) || isTemporarilyUnlocked(engineId, level);
    }

    public boolean isTemporarilyUnlocked(String engineId, int level) {
        String id = (engineId != null && !engineId.isEmpty()) ? engineId : EngineDownloader.ENGINE_ID_STOCKFISH_19;
        return tempUnlockedLevel == level && id.equals(tempUnlockedEngineId);
    }

    public int getTemporaryUnlockedLevel(String engineId) {
        String id = (engineId != null && !engineId.isEmpty()) ? engineId : EngineDownloader.ENGINE_ID_STOCKFISH_19;
        return id.equals(tempUnlockedEngineId) ? tempUnlockedLevel : -1;
    }

    public void grantTemporaryLevelUnlock(String engineId, int level) {
        String id = (engineId != null && !engineId.isEmpty()) ? engineId : EngineDownloader.ENGINE_ID_STOCKFISH_19;
        this.tempUnlockedEngineId = id;
        this.tempUnlockedLevel = Math.max(1, Math.min(DIFFICULTY_COUNT, level));
    }

    public void consumeTemporaryLevelUnlock() {
        if (tempUnlockedLevel != -1) {
            tempUnlockedEngineId = null;
            tempUnlockedLevel = -1;
            int maxAllowed = getMaxUnlockedLevel(getSelectedEngineId());
            if (aiDifficulty > maxAllowed) {
                setAiDifficulty(maxAllowed);
            }
        }
    }

    /**
     * Unlocks the next difficulty level for the specified chess engine when the player
     * wins their current frontier level without using Undo.
     * @return true if a brand-new level was unlocked.
     */
    public boolean unlockNextLevelForEngine(String engineId, int beatenLevel) {
        String id = (engineId != null && !engineId.isEmpty()) ? engineId : EngineDownloader.ENGINE_ID_STOCKFISH_19;
        int currentMax = getMaxUnlockedLevel(id);
        if (beatenLevel >= currentMax && currentMax < DIFFICULTY_COUNT) {
            int nextMax = Math.min(DIFFICULTY_COUNT, beatenLevel + 1);
            prefs.edit().putInt(KEY_MAX_UNLOCKED_PREFIX + id, nextMax).apply();
            return true;
        }
        return false;
    }

    public boolean getSavedGameUsedUndo() {
        return prefs.getBoolean(KEY_SAVED_GAME_USED_UNDO, false);
    }

    public void setSavedGameUsedUndo(boolean used) {
        prefs.edit().putBoolean(KEY_SAVED_GAME_USED_UNDO, used).apply();
    }

    public boolean isNothingLightMode() {
        return nothingLightMode;
    }

    public void setNothingLightMode(boolean light) {
        this.nothingLightMode = light;
        prefs.edit().putBoolean(KEY_NOTHING_LIGHT_MODE, light).apply();
    }

    public boolean isReduceAnimations() {
        return reduceAnimations;
    }

    public void setReduceAnimations(boolean reduce) {
        this.reduceAnimations = reduce;
        prefs.edit().putBoolean(KEY_REDUCE_ANIMATIONS, reduce).apply();
    }

    public boolean isReduceGlassEffect() {
        return reduceGlassEffect;
    }

    public void setReduceGlassEffect(boolean reduce) {
        this.reduceGlassEffect = reduce;
        prefs.edit().putBoolean(KEY_REDUCE_GLASS_EFFECT, reduce).apply();
    }

    public boolean isPauseAmbientLighting() {
        return pauseAmbientLighting;
    }

    public void setPauseAmbientLighting(boolean pause) {
        this.pauseAmbientLighting = pause;
        prefs.edit().putBoolean(KEY_PAUSE_AMBIENT_LIGHTING, pause).apply();
    }

    public boolean isPvpOppositePieces() {
        return pvpOppositePieces;
    }

    public void setPvpOppositePieces(boolean enabled) {
        this.pvpOppositePieces = enabled;
        prefs.edit().putBoolean(KEY_PVP_OPPOSITE_PIECES, enabled).apply();
    }

    public boolean isPvp3DAutoRotate() {
        return pvp3DAutoRotate;
    }

    public void setPvp3DAutoRotate(boolean enabled) {
        this.pvp3DAutoRotate = enabled;
        prefs.edit().putBoolean(KEY_PVP_3D_AUTO_ROTATE, enabled).apply();
    }

    public boolean isWoodenPieces3D() {
        return woodenPieces3D;
    }

    public void setWoodenPieces3D(boolean enabled) {
        this.woodenPieces3D = enabled;
        prefs.edit().putBoolean(KEY_3D_WOODEN_PIECES, enabled).apply();
    }

    public int getBoard3DRotationMode() {
        return board3DRotationMode;
    }

    public void setBoard3DRotationMode(int mode) {
        if (mode < ROTATION_MODE_BACK_AND_FORTH || mode > ROTATION_MODE_FACE_TO_FACE) {
            mode = ROTATION_MODE_FACE_TO_FACE;
        }
        this.board3DRotationMode = mode;
        prefs.edit().putInt(KEY_3D_ROTATION_MODE, this.board3DRotationMode).apply();
    }

    public boolean isBoard3DLockCamera() {
        return board3DLockCamera;
    }

    public void setBoard3DLockCamera(boolean locked) {
        this.board3DLockCamera = locked;
        prefs.edit().putBoolean(KEY_3D_LOCK_CAMERA, locked).apply();
    }

    public String getSelectedEngineId() {
        return (selectedEngineId != null && !selectedEngineId.isEmpty())
                ? selectedEngineId
                : EngineDownloader.ENGINE_ID_STOCKFISH_19;
    }

    public void setSelectedEngineId(String engineId) {
        if (engineId == null || engineId.isEmpty()) return;
        this.selectedEngineId = engineId;
        prefs.edit().putString(KEY_SELECTED_ENGINE_ID, engineId).apply();
        int maxAllowed = getMaxUnlockedLevel(engineId);
        if (this.aiDifficulty > maxAllowed) {
            setAiDifficulty(maxAllowed);
        }
    }

    public String getSelectedEngineName() {
        return EngineDownloader.findEngineById(getSelectedEngineId()).displayName;
    }

    public boolean isLowProcessorAmoledMode() {
        return lowProcessorAmoledMode;
    }

    public void setLowProcessorAmoledMode(boolean enabled) {
        this.lowProcessorAmoledMode = enabled;
        prefs.edit().putBoolean(KEY_LOW_PROCESSOR_AMOLED_MODE, enabled).apply();
    }

    public boolean isUseBitChordTabTray() {
        return useBitChordTabTray;
    }

    public void setUseBitChordTabTray(boolean enabled) {
        this.useBitChordTabTray = enabled;
        prefs.edit().putBoolean(KEY_USE_BITCHORD_TAB_TRAY, enabled).apply();
    }

    public boolean isMinimalSwipeableTray() {
        return minimalSwipeableTray;
    }

    public void setMinimalSwipeableTray(boolean enabled) {
        this.minimalSwipeableTray = enabled;
        prefs.edit().putBoolean(KEY_MINIMAL_SWIPEABLE_TRAY, enabled).apply();
    }

    public int getUiAppearanceMode() {
        return uiAppearanceMode;
    }

    public void setUiAppearanceMode(int mode) {
        this.uiAppearanceMode = Math.max(0, Math.min(2, mode));
        prefs.edit().putInt(KEY_UI_APPEARANCE_MODE, this.uiAppearanceMode).apply();
    }

    public boolean isLightAppearance() {
        return uiAppearanceMode == 1;
    }

    public int getAppleFontStyle() {
        return appleFontStyle;
    }

    public void setAppleFontStyle(int style) {
        this.appleFontStyle = Math.max(0, Math.min(2, style));
        prefs.edit().putInt(KEY_APPLE_FONT_STYLE, this.appleFontStyle).apply();
    }

    public int getAccentColorIndex() {
        return accentColorIndex;
    }

    public void setAccentColorIndex(int idx) {
        this.accentColorIndex = Math.max(0, Math.min(3, idx));
        prefs.edit().putInt(KEY_ACCENT_COLOR_INDEX, this.accentColorIndex).apply();
    }

    public String getAccentColorHex() {
        switch (accentColorIndex) {
            case 1: return "#FF9F0A"; // iOS Amber Gold
            case 2: return "#30D158"; // iOS Emerald Green
            case 3: return "#5E5CE6"; // iOS Indigo
            case 0:
            default: return isLightAppearance() ? "#007AFF" : "#0A84FF"; // Authentic iPhone System Blue
        }
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public void setSoundEnabled(boolean enabled) {
        this.soundEnabled = enabled;
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply();
    }

    public int getSoundVolume() {
        return soundVolume;
    }

    public void setSoundVolume(int volume) {
        this.soundVolume = Math.max(0, Math.min(100, volume));
        prefs.edit().putInt(KEY_SOUND_VOLUME, this.soundVolume).apply();
    }

    public boolean isVibrationEnabled() {
        return vibrationEnabled;
    }

    public void setVibrationEnabled(boolean enabled) {
        this.vibrationEnabled = enabled;
        prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply();
    }

    public int getHapticIntensity() {
        return hapticIntensity;
    }

    public void setHapticIntensity(int intensity) {
        this.hapticIntensity = Math.max(10, Math.min(100, intensity));
        prefs.edit().putInt(KEY_HAPTIC_INTENSITY, this.hapticIntensity).apply();
    }

    public String getHapticIntensityLabel() {
        if (!vibrationEnabled) return "Off";
        if (hapticIntensity <= 40) return "Light";
        if (hapticIntensity <= 75) return "Medium";
        return "Strong";
    }

    public boolean isShowLegalMoves() {
        return showLegalMoves;
    }

    public void setShowLegalMoves(boolean show) {
        this.showLegalMoves = show;
        prefs.edit().putBoolean(KEY_SHOW_LEGAL_MOVES, show).apply();
    }

    public boolean isShowCoordinates() {
        return showCoordinates;
    }

    public void setShowCoordinates(boolean show) {
        this.showCoordinates = show;
        prefs.edit().putBoolean(KEY_SHOW_COORDINATES, show).apply();
    }

    public boolean isAutoSaveEnabled() {
        return autoSaveEnabled;
    }

    public void setAutoSaveEnabled(boolean enabled) {
        this.autoSaveEnabled = enabled;
        prefs.edit().putBoolean(KEY_AUTO_SAVE_ENABLED, enabled).apply();
    }

    public void saveGame(chessGame game) {
        if (game == null) return;
        String serialized = game.serializeState();
        String modeName;
        if (game.isFreestyleMode()) {
            modeName = "Freestyle Sandbox";
        } else if (game.isPassAndPlayMode()) {
            modeName = "Pass & Play (2P)";
        } else {
            modeName = "Vs " + getDifficultyLabel();
        }
        String turnName = game.isWhiteTurn() ? "White's Turn" : "Black's Turn";
        String summary = modeName + " • " + turnName;

        prefs.edit()
                .putString(KEY_SAVED_GAME_STATE, serialized)
                .putString(KEY_SAVED_GAME_SUMMARY, summary)
                .apply();
    }

    public boolean hasSavedGame() {
        String state = prefs.getString(KEY_SAVED_GAME_STATE, null);
        return state != null && !state.isEmpty();
    }

    public boolean loadSavedGame(chessGame game) {
        if (game == null || !hasSavedGame()) return false;
        String state = prefs.getString(KEY_SAVED_GAME_STATE, null);
        return game.deserializeState(state);
    }

    public void clearSavedGame() {
        prefs.edit()
                .remove(KEY_SAVED_GAME_STATE)
                .remove(KEY_SAVED_GAME_SUMMARY)
                .remove(KEY_SAVED_GAME_USED_UNDO)
                .apply();
    }

    public String getSavedGameSummary() {
        return prefs.getString(KEY_SAVED_GAME_SUMMARY, "Saved Match in Progress");
    }

    // =========================================================================
    // MATCH HISTORY & PLAYER PROFILE STATS
    // =========================================================================

    private static final String KEY_HISTORY_LIST = "match_history_list_v1";
    private static final String KEY_LAST_GAME_ANALYSIS_LOG = "last_game_analysis_log_v1";
    private static final String KEY_GAMES_PLAYED = "profile_games_played";
    private static final String KEY_GAMES_WON = "profile_games_won";
    private static final String KEY_GAMES_LOST = "profile_games_lost";
    private static final String KEY_GAMES_DRAWN = "profile_games_drawn";
    private static final String KEY_WIN_STREAK = "profile_win_streak";
    private static final String KEY_PLAYER_ELO = "profile_player_elo";
    private static final String KEY_PLAYER_NAME = "profile_player_name";

    public static class MatchHistoryItem {
        public final String title;
        public final String subtitle;
        public final String badge;
        public final String serializedState;

        public MatchHistoryItem(String title, String subtitle, String badge, String serializedState) {
            this.title = title;
            this.subtitle = subtitle;
            this.badge = badge;
            this.serializedState = serializedState;
        }
    }

    public void recordMatchToHistory(chessGame game, String badgeResult) {
        if (game == null) return;
        String modeName;
        if (game.isFreestyleMode()) {
            modeName = "Freestyle Sandbox";
        } else if (game.isPassAndPlayMode()) {
            modeName = "Pass & Play (2P)";
        } else {
            modeName = "Vs " + getDifficultyLabel();
        }
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MMM d • HH:mm", java.util.Locale.US);
        String timeStr = sdf.format(new java.util.Date());
        String subtitle = timeStr + "  •  " + getWoodStyleLabel() + " Board";
        String state = game.serializeState();

        String entry = modeName.replace(";", ",") + "~"
                + subtitle.replace(";", ",") + "~"
                + badgeResult.replace(";", ",") + "~"
                + state;

        String existing = prefs.getString(KEY_HISTORY_LIST, "");
        String updated = existing.isEmpty() ? entry : (entry + ";;" + existing);
        // Keep top 20 history items
        String[] items = updated.split(";;");
        if (items.length > 20) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 20; i++) {
                if (i > 0) sb.append(";;");
                sb.append(items[i]);
            }
            updated = sb.toString();
        }
        prefs.edit()
                .putString(KEY_HISTORY_LIST, updated)
                .putString(KEY_LAST_GAME_ANALYSIS_LOG, game.serializeAnalysisLog())
                .apply();
    }

    public boolean hasLastGameAnalysisLog() {
        String raw = prefs.getString(KEY_LAST_GAME_ANALYSIS_LOG, "");
        return raw != null && !raw.isEmpty();
    }

    public java.util.List<chessGame.MoveAnalysisRecord> getLastGameAnalysisRecords() {
        String raw = prefs.getString(KEY_LAST_GAME_ANALYSIS_LOG, "");
        return chessGame.deserializeAnalysisLog(raw);
    }

    public java.util.List<MatchHistoryItem> getMatchHistoryList() {
        java.util.List<MatchHistoryItem> list = new java.util.ArrayList<>();
        String raw = prefs.getString(KEY_HISTORY_LIST, "");
        if (raw == null || raw.isEmpty()) return list;
        String[] entries = raw.split(";;");
        for (String e : entries) {
            String[] fields = e.split("~");
            if (fields.length >= 4) {
                list.add(new MatchHistoryItem(fields[0], fields[1], fields[2], fields[3]));
            }
        }
        return list;
    }

    public void clearMatchHistory() {
        prefs.edit()
                .remove(KEY_HISTORY_LIST)
                .remove(KEY_LAST_GAME_ANALYSIS_LOG)
                .apply();
    }

    public void recordGameOutcome(boolean playerWon, boolean isDraw) {
        int played = getGamesPlayed() + 1;
        int won = getGamesWon() + (playerWon ? 1 : 0);
        int lost = getGamesLost() + ((!playerWon && !isDraw) ? 1 : 0);
        int drawn = getGamesDrawn() + (isDraw ? 1 : 0);
        int streak = playerWon ? (getWinStreak() + 1) : (isDraw ? getWinStreak() : 0);
        int eloDelta = isDraw ? (aiDifficulty * 2) : (playerWon ? (10 + aiDifficulty * 6) : -(12 - aiDifficulty));
        int nextElo = Math.max(400, getPlayerElo() + eloDelta);

        prefs.edit()
                .putInt(KEY_GAMES_PLAYED, played)
                .putInt(KEY_GAMES_WON, won)
                .putInt(KEY_GAMES_LOST, lost)
                .putInt(KEY_GAMES_DRAWN, drawn)
                .putInt(KEY_WIN_STREAK, streak)
                .putInt(KEY_PLAYER_ELO, nextElo)
                .apply();
    }

    public int getGamesPlayed() {
        return prefs.getInt(KEY_GAMES_PLAYED, 0);
    }

    public int getGamesWon() {
        return prefs.getInt(KEY_GAMES_WON, 0);
    }

    public int getGamesLost() {
        return prefs.getInt(KEY_GAMES_LOST, 0);
    }

    public int getGamesDrawn() {
        return prefs.getInt(KEY_GAMES_DRAWN, 0);
    }

    public int getWinStreak() {
        return prefs.getInt(KEY_WIN_STREAK, 0);
    }

    public int getPlayerElo() {
        return prefs.getInt(KEY_PLAYER_ELO, 1250);
    }

    public String getPlayerName() {
        return prefs.getString(KEY_PLAYER_NAME, "Grandmaster");
    }

    public void setPlayerName(String name) {
        prefs.edit().putString(KEY_PLAYER_NAME, name).apply();
    }

    public int getProfileBannerBg() {
        return Math.max(0, Math.min(7, profileBannerBg));
    }

    public void setProfileBannerBg(int bg) {
        this.profileBannerBg = Math.max(0, Math.min(7, bg));
        prefs.edit().putInt(KEY_PROFILE_BANNER_BG, this.profileBannerBg).apply();
    }

    public int getProfileBannerPiece() {
        return Math.max(0, Math.min(5, profileBannerPiece));
    }

    public void setProfileBannerPiece(int piece) {
        this.profileBannerPiece = Math.max(0, Math.min(5, piece));
        prefs.edit().putInt(KEY_PROFILE_BANNER_PIECE, this.profileBannerPiece).apply();
    }

    public boolean isProfileBannerPieceWhite() {
        return profileBannerPieceWhite;
    }

    public void setProfileBannerPieceWhite(boolean isWhite) {
        this.profileBannerPieceWhite = isWhite;
        prefs.edit().putBoolean(KEY_PROFILE_BANNER_PIECE_WHITE, isWhite).apply();
    }

    public int getProfileBannerPieceStyle() {
        return Math.max(0, Math.min(ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1, profileBannerPieceStyle));
    }

    public void setProfileBannerPieceStyle(int style) {
        this.profileBannerPieceStyle = Math.max(0, Math.min(ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1, style));
        prefs.edit().putInt(KEY_PROFILE_BANNER_PIECE_STYLE, this.profileBannerPieceStyle).apply();
    }

    public boolean isAppLogoSyncWithBanner() {
        return appLogoSyncWithBanner;
    }

    public void setAppLogoSyncWithBanner(boolean sync) {
        this.appLogoSyncWithBanner = sync;
        prefs.edit().putBoolean(KEY_APP_LOGO_SYNC_BANNER, sync).apply();
    }

    public int getAppLogoBg() {
        return Math.max(0, Math.min(7, appLogoBg));
    }

    public void setAppLogoBg(int bg) {
        this.appLogoBg = Math.max(0, Math.min(7, bg));
        prefs.edit().putInt(KEY_APP_LOGO_BG, this.appLogoBg).apply();
    }

    public int getAppLogoPiece() {
        return Math.max(0, Math.min(5, appLogoPiece));
    }

    public void setAppLogoPiece(int piece) {
        this.appLogoPiece = Math.max(0, Math.min(5, piece));
        prefs.edit().putInt(KEY_APP_LOGO_PIECE, this.appLogoPiece).apply();
    }

    public boolean isAppLogoPieceWhite() {
        return appLogoPieceWhite;
    }

    public void setAppLogoPieceWhite(boolean isWhite) {
        this.appLogoPieceWhite = isWhite;
        prefs.edit().putBoolean(KEY_APP_LOGO_PIECE_WHITE, isWhite).apply();
    }

    public int getAppLogoPieceStyle() {
        return Math.max(0, Math.min(ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1, appLogoPieceStyle));
    }

    public void setAppLogoPieceStyle(int style) {
        this.appLogoPieceStyle = Math.max(0, Math.min(ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1, style));
        prefs.edit().putInt(KEY_APP_LOGO_PIECE_STYLE, this.appLogoPieceStyle).apply();
    }

    public static int resolveLogoBgForBoardStyle(int boardStyle) {
        switch (boardStyle) {
            case ChessPieceVectorRenderer.BOARD_ROSEWOOD: return 3;       // Crimson
            case ChessPieceVectorRenderer.BOARD_EBONY: return 2;          // Midnight
            case ChessPieceVectorRenderer.BOARD_TOURNAMENT_GREEN: return 1; // Emerald
            case ChessPieceVectorRenderer.BOARD_LICHESS_BROWN: return 5;  // Amber
            case ChessPieceVectorRenderer.BOARD_OCEAN_BLUE: return 4;     // Ocean
            case ChessPieceVectorRenderer.BOARD_EMERALD_MARBLE: return 6; // Marble
            case ChessPieceVectorRenderer.BOARD_MIDNIGHT_SLATE: return 7; // Mono Slate
            case ChessPieceVectorRenderer.BOARD_WALNUT:
            default: return 0;                                            // Walnut
        }
    }

    public int getEffectiveAppLogoBg() {
        return appLogoSyncWithBanner ? resolveLogoBgForBoardStyle(woodStyle) : getAppLogoBg();
    }

    public int getEffectiveAppLogoPiece() {
        return getAppLogoPiece();
    }

    public boolean isEffectiveAppLogoPieceWhite() {
        return isAppLogoPieceWhite();
    }

    public int getEffectiveAppLogoPieceStyle() {
        return appLogoSyncWithBanner ? getPieceStyle() : getAppLogoPieceStyle();
    }

    public void release() {
        audioExecutor.shutdownNow();
    }

    public String getRawMatchHistory() {
        return prefs.getString(KEY_HISTORY_LIST, "");
    }

    public String getRawLastGameAnalysisLog() {
        return prefs.getString(KEY_LAST_GAME_ANALYSIS_LOG, "");
    }

    public void applyMergedCareerStats(
            int played,
            int won,
            int lost,
            int drawn,
            int streak,
            int elo,
            String rawHistory,
            String lastAnalysisLog,
            java.util.Map<String, Integer> unlockedLevels
    ) {
        SharedPreferences.Editor editor = prefs.edit()
                .putInt(KEY_GAMES_PLAYED, Math.max(0, played))
                .putInt(KEY_GAMES_WON, Math.max(0, won))
                .putInt(KEY_GAMES_LOST, Math.max(0, lost))
                .putInt(KEY_GAMES_DRAWN, Math.max(0, drawn))
                .putInt(KEY_WIN_STREAK, Math.max(0, streak))
                .putInt(KEY_PLAYER_ELO, Math.max(400, elo));

        if (rawHistory != null) {
            if (rawHistory.isEmpty()) {
                editor.remove(KEY_HISTORY_LIST);
            } else {
                editor.putString(KEY_HISTORY_LIST, rawHistory);
            }
        }
        if (lastAnalysisLog != null) {
            if (lastAnalysisLog.isEmpty()) {
                editor.remove(KEY_LAST_GAME_ANALYSIS_LOG);
            } else {
                editor.putString(KEY_LAST_GAME_ANALYSIS_LOG, lastAnalysisLog);
            }
        }
        for (EngineDownloader.EngineSpec spec : EngineDownloader.getEngineCatalog()) {
            int lvl = 1;
            if (unlockedLevels != null && unlockedLevels.containsKey(spec.id) && unlockedLevels.get(spec.id) != null) {
                lvl = Math.max(1, Math.min(DIFFICULTY_COUNT, unlockedLevels.get(spec.id)));
            }
            editor.putInt(KEY_MAX_UNLOCKED_PREFIX + spec.id, lvl);
        }
        editor.apply();
    }

    public static String mergeRawMatchHistories(String localRaw, String remoteRaw) {
        String loc = (localRaw != null) ? localRaw.trim() : "";
        String rem = (remoteRaw != null) ? remoteRaw.trim() : "";
        if (loc.isEmpty()) return rem;
        if (rem.isEmpty()) return loc;
        if (loc.equals(rem)) return loc;

        java.util.LinkedHashSet<String> merged = new java.util.LinkedHashSet<>();
        for (String item : loc.split(";;")) {
            if (!item.trim().isEmpty()) merged.add(item);
        }
        for (String item : rem.split(";;")) {
            if (!item.trim().isEmpty()) merged.add(item);
        }

        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (String item : merged) {
            if (count >= 20) break;
            if (count > 0) sb.append(";;");
            sb.append(item);
            count++;
        }
        return sb.toString();
    }

    public String getPlayerTitleBadge() {
        int elo = getPlayerElo();
        if (elo >= 2200) return "Chess GOD";
        if (elo >= 1800) return "Grandmaster";
        if (elo >= 1500) return "Master";
        if (elo >= 1300) return "Tactician";
        return "Contender";
    }

    public int getAiDifficulty() {
        return aiDifficulty;
    }

    public void setAiDifficulty(int difficulty) {
        int clamped = Math.max(1, Math.min(DIFFICULTY_COUNT, difficulty));
        String activeId = getSelectedEngineId();
        if (!isLevelUnlocked(activeId, clamped)) {
            clamped = getMaxUnlockedLevel(activeId);
        }
        this.aiDifficulty = clamped;
        prefs.edit().putInt(KEY_AI_DIFFICULTY, this.aiDifficulty).apply();
    }

    public int getStockfishDepth() {
        switch (aiDifficulty) {
            case 1: return 1;  // Bot
            case 2: return 3;  // Rookie
            case 3: return 6;  // Warrior
            case 4: return 10; // Master
            case 5: return 15; // Grandmaster
            case 6: return 20; // GOD
            default: return 6;
        }
    }

    public int getStockfishSkillLevel() {
        switch (aiDifficulty) {
            case 1: return 0;  // Bot
            case 2: return 3;  // Rookie
            case 3: return 7;  // Warrior
            case 4: return 12; // Master
            case 5: return 17; // Grandmaster
            case 6: return 20; // GOD
            default: return 7;
        }
    }

    public int getBuiltInFallbackDepth() {
        switch (aiDifficulty) {
            case 1: return 1;
            case 2:
            case 3: return 2;
            case 4:
            case 5: return 3;
            case 6: return 4;
            default: return 2;
        }
    }

    public String getDifficultyLabel() {
        return getDifficultyLabel(aiDifficulty);
    }

    public static String getDifficultyLabel(int level) {
        switch (level) {
            case 1: return "Bot";
            case 2: return "Rookie";
            case 3: return "Warrior";
            case 4: return "Master";
            case 5: return "Grandmaster";
            case 6: return "GOD";
            default: return "Warrior";
        }
    }

    public static String getDifficultySubtitle(int level) {
        switch (level) {
            case 1: return "ELO ~400 • Harmless Beginner Bot";
            case 2: return "ELO ~850 • Casual Novice";
            case 3: return "ELO ~1350 • Tactical Club Fighter";
            case 4: return "ELO ~1950 • Sharp Chess Master";
            case 5: return "ELO ~2600 • Elite Grandmaster";
            case 6: return "ELO 3500+ • Unbeatable Chess GOD";
            default: return "ELO ~1350 • Tactical Club Fighter";
        }
    }

    public int getWoodStyle() {
        return woodStyle;
    }

    public void setWoodStyle(int style) {
        this.woodStyle = Math.max(0, Math.min(ChessPieceVectorRenderer.BOARD_STYLE_COUNT - 1, style));
        prefs.edit().putInt(KEY_WOOD_STYLE, this.woodStyle).apply();
    }

    public String getWoodStyleLabel() {
        return ChessPieceVectorRenderer.getBoardStyleName(woodStyle);
    }

    public int getPieceStyle() {
        return pieceStyle;
    }

    public void setPieceStyle(int style) {
        this.pieceStyle = Math.max(0, Math.min(ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1, style));
        prefs.edit().putInt(KEY_PIECE_STYLE, this.pieceStyle).apply();
    }

    public String getPieceStyleLabel() {
        return ChessPieceVectorRenderer.getPieceStyleName(pieceStyle);
    }

    public static String getPieceStyleName(int style) {
        return ChessPieceVectorRenderer.getPieceStyleName(style);
    }

    // =========================================================================
    // HAPTIC FEEDBACK
    // =========================================================================

    public void vibrate(long durationMs) {
        if (!vibrationEnabled || hapticIntensity <= 0) return;
        try {
            Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                float factor = hapticIntensity / 100f;
                // Scale pulse length smoothly so even devices without hardware amplitude control feel Light/Medium/Strong
                long scaledDuration = Math.max(4L, Math.round(durationMs * (0.45f + 0.80f * factor)));
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    int amplitude = vibrator.hasAmplitudeControl()
                            ? Math.max(18, Math.min(255, Math.round(255f * factor)))
                            : VibrationEffect.DEFAULT_AMPLITUDE;
                    vibrator.vibrate(VibrationEffect.createOneShot(scaledDuration, amplitude));
                } else {
                    vibrator.vibrate(scaledDuration);
                }
            }
        } catch (Exception ignored) {
        }
    }

    // =========================================================================
    // STUDIO 44.1 kHz ACOUSTIC WOODEN CHESS SOUND EFFECTS ENGINE
    // =========================================================================

    private static final int SFX_SAMPLE_RATE = 44100;

    /**
     * Synthesizes a realistic acoustic wooden piece placement (felt sub-thud + hardwood
     * modal body resonances + filtered contact transient) into an additive double buffer.
     */
    private void addWoodImpact(double[] mix, int sampleRate, double startSec,
                               double pitchScale, double gain, double brightness) {
        int startIdx = Math.max(0, (int) (startSec * sampleRate));
        int len = Math.min(mix.length - startIdx, (int) (0.095 * sampleRate));
        if (len <= 0) return;

        // One-pole lowpass state for shaping transient contact noise into crisp hardwood click
        double lp1 = 0.0;
        double lp2 = 0.0;
        double alphaFast = Math.min(0.65, 0.24 + brightness * 0.26);
        double alphaBody = 0.09;
        double phaseSub = 0.0;

        for (int i = 0; i < len; i++) {
            double t = i / (double) sampleRate;
            // Smooth 1.2ms attack eliminates digital clicks
            double attack = Math.min(1.0, t / 0.0012);
            double envSub = Math.exp(-t * 48.0) * attack;
            double envWood = Math.exp(-t * 82.0) * attack;
            double envClick = Math.exp(-t * 340.0) * attack;

            // Pitch-dropping board cavity thump (165 Hz -> 88 Hz)
            double fSub = (88.0 + 78.0 * Math.exp(-t * 95.0)) * pitchScale;
            phaseSub += (2.0 * Math.PI * fSub) / sampleRate;
            double subThud = Math.sin(phaseSub);

            // Hardwood piece modal resonances
            double woodBody = Math.sin(2.0 * Math.PI * (335.0 * pitchScale) * t) * 0.62
                    + Math.sin(2.0 * Math.PI * (690.0 * pitchScale) * t) * 0.26
                    + Math.sin(2.0 * Math.PI * (1180.0 * pitchScale) * t) * 0.12 * brightness;

            // Band-shaped contact transient (bandpass = fastLP - slowLP)
            double white = random.nextDouble() * 2.0 - 1.0;
            lp1 += alphaFast * (white - lp1);
            lp2 += alphaBody * (white - lp2);
            double woodyClick = (lp1 - lp2) * 1.85;

            double sample = (subThud * envSub * 0.56
                    + woodBody * envWood * 0.42
                    + woodyClick * envClick * (0.48 + 0.35 * brightness)) * gain;
            mix[startIdx + i] += sample;
        }
    }

    /**
     * Adds subtle warm tabletop early reflection + soft tanh saturation + click-free edge fades.
     */
    private short[] finalizeSfxMix(double[] mix, int sampleRate, double masterVol, double roomMix) {
        int n = mix.length;
        int delay1 = (int) (0.0135 * sampleRate); // 13.5ms tabletop bounce
        int delay2 = (int) (0.0245 * sampleRate); // 24.5ms soft room reflection
        int fadeOutSamples = Math.min(n / 4, (int) (0.012 * sampleRate));
        short[] out = new short[n];

        for (int i = 0; i < n; i++) {
            double s = mix[i];
            if (roomMix > 0.0) {
                if (i >= delay1) s += mix[i - delay1] * roomMix * 0.62;
                if (i >= delay2) s += mix[i - delay2] * roomMix * 0.34;
            }
            if (i >= n - fadeOutSamples && fadeOutSamples > 0) {
                double rem = (n - 1 - i) / (double) fadeOutSamples;
                s *= 0.5 - 0.5 * Math.cos(Math.PI * rem);
            }
            // Warm analog-style soft limiter prevents harsh clipping
            double shaped = Math.tanh(s * masterVol * 1.15);
            out[i] = clampSample(shaped);
        }
        return out;
    }

    /**
     * Crisp, organic tournament wooden piece placement sound (with micro-pitch variation).
     */
    public void playMoveSound() {
        vibrate(18);
        if (!soundEnabled || soundVolume <= 0) return;

        audioExecutor.execute(() -> {
            int numSamples = (SFX_SAMPLE_RATE * 115) / 1000;
            double[] mix = new double[numSamples];
            double pitchJitter = 0.965 + random.nextDouble() * 0.07;
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.0, pitchJitter, 0.95, 0.68);
            double vol = (soundVolume / 100.0) * 0.92;
            playPcmBuffer(finalizeSfxMix(mix, SFX_SAMPLE_RATE, vol, 0.16), SFX_SAMPLE_RATE);
        });
    }

    /**
     * Realistic double-knock wooden capture: crisp piece-on-piece clack followed by heavy weighted landing.
     */
    public void playCaptureSound() {
        vibrate(38);
        if (!soundEnabled || soundVolume <= 0) return;

        audioExecutor.execute(() -> {
            int numSamples = (SFX_SAMPLE_RATE * 155) / 1000;
            double[] mix = new double[numSamples];
            double pitchJitter = 0.97 + random.nextDouble() * 0.06;
            // 1. Sharp piece-against-piece clack
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.0, 1.24 * pitchJitter, 0.72, 1.0);
            // 2. Deeper weighted Staunton landing thud
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.026, 0.86 * pitchJitter, 1.05, 0.55);
            double vol = (soundVolume / 100.0) * 0.98;
            playPcmBuffer(finalizeSfxMix(mix, SFX_SAMPLE_RATE, vol, 0.18), SFX_SAMPLE_RATE);
        });
    }

    /**
     * Distinct two-step wooden castling sound (King slides & lands, then Rook snaps beside it).
     */
    public void playCastleSound() {
        vibrate(28);
        if (!soundEnabled || soundVolume <= 0) return;

        audioExecutor.execute(() -> {
            int numSamples = (SFX_SAMPLE_RATE * 215) / 1000;
            double[] mix = new double[numSamples];
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.0, 0.92, 0.88, 0.62);
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.078, 1.12, 0.94, 0.82);
            double vol = (soundVolume / 100.0) * 0.94;
            playPcmBuffer(finalizeSfxMix(mix, SFX_SAMPLE_RATE, vol, 0.18), SFX_SAMPLE_RATE);
        });
    }

    /**
     * Royal pawn promotion: crisp wooden landing blended with a bright ascending harmonic shimmer.
     */
    public void playPromotionSound() {
        vibrate(46);
        if (!soundEnabled || soundVolume <= 0) return;

        audioExecutor.execute(() -> {
            int numSamples = (SFX_SAMPLE_RATE * 360) / 1000;
            double[] mix = new double[numSamples];
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.0, 1.04, 0.78, 0.75);

            double[] freqs = {523.25, 783.99, 1046.50, 1318.51}; // C5 - G5 - C6 - E6
            double[] starts = {0.012, 0.058, 0.104, 0.148};
            for (int n = 0; n < freqs.length; n++) {
                int sIdx = (int) (starts[n] * SFX_SAMPLE_RATE);
                double f = freqs[n];
                for (int i = sIdx; i < numSamples; i++) {
                    double lt = (i - sIdx) / (double) SFX_SAMPLE_RATE;
                    double att = Math.min(1.0, lt / 0.004);
                    double env = Math.exp(-lt * 9.5) * att;
                    double tone = Math.sin(2.0 * Math.PI * f * lt) * 0.72
                            + Math.sin(2.0 * Math.PI * (f * 2.0) * lt) * 0.22 * Math.exp(-lt * 16.0)
                            + Math.sin(2.0 * Math.PI * (f * 3.0) * lt) * 0.06 * Math.exp(-lt * 24.0);
                    mix[i] += tone * env * 0.30;
                }
            }
            double vol = (soundVolume / 100.0) * 0.90;
            playPcmBuffer(finalizeSfxMix(mix, SFX_SAMPLE_RATE, vol, 0.20), SFX_SAMPLE_RATE);
        });
    }

    /**
     * Authoritative wooden impact paired with a tight, dramatic fifth-interval check chime.
     */
    public void playCheckSound() {
        vibrate(65);
        if (!soundEnabled || soundVolume <= 0) return;

        audioExecutor.execute(() -> {
            int numSamples = (SFX_SAMPLE_RATE * 290) / 1000;
            double[] mix = new double[numSamples];
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.0, 0.94, 0.92, 0.85);

            // Warm resonant bell fifth (D5 + A5) with smooth attack and crisp upper overtone
            for (int i = 0; i < numSamples; i++) {
                double t = i / (double) SFX_SAMPLE_RATE;
                double att = Math.min(1.0, t / 0.0035);
                double env1 = Math.exp(-t * 11.5) * att;
                double env2 = (t >= 0.032) ? Math.exp(-(t - 0.032) * 10.5) * Math.min(1.0, (t - 0.032) / 0.0035) : 0.0;

                double n1 = Math.sin(2.0 * Math.PI * 587.33 * t) * 0.72
                        + Math.sin(2.0 * Math.PI * 1174.66 * t) * 0.20 * Math.exp(-t * 22.0);
                double lt2 = Math.max(0.0, t - 0.032);
                double n2 = Math.sin(2.0 * Math.PI * 880.00 * lt2) * 0.70
                        + Math.sin(2.0 * Math.PI * 1760.00 * lt2) * 0.18 * Math.exp(-lt2 * 24.0);

                mix[i] += (n1 * env1 * 0.38 + n2 * env2 * 0.34);
            }
            double vol = (soundVolume / 100.0) * 0.92;
            playPcmBuffer(finalizeSfxMix(mix, SFX_SAMPLE_RATE, vol, 0.22), SFX_SAMPLE_RATE);
        });
    }

    /**
     * Warm polyphonic Grandmaster arpeggio chord fanfare when a match ends.
     */
    public void playGameOverSound() {
        vibrate(110);
        if (!soundEnabled || soundVolume <= 0) return;

        audioExecutor.execute(() -> {
            int numSamples = (SFX_SAMPLE_RATE * 720) / 1000;
            double[] mix = new double[numSamples];
            addWoodImpact(mix, SFX_SAMPLE_RATE, 0.0, 0.88, 0.65, 0.55);

            // Overlapping warm celesta/piano major-9th arpeggio: C5 - E5 - G5 - B5 - C6
            double[] freqs = {523.25, 659.25, 783.99, 987.77, 1046.50};
            double[] starts = {0.010, 0.085, 0.160, 0.235, 0.310};
            double[] gains = {0.26, 0.25, 0.26, 0.22, 0.32};

            for (int n = 0; n < freqs.length; n++) {
                int sIdx = (int) (starts[n] * SFX_SAMPLE_RATE);
                double f = freqs[n];
                double g = gains[n];
                for (int i = sIdx; i < numSamples; i++) {
                    double lt = (i - sIdx) / (double) SFX_SAMPLE_RATE;
                    double att = Math.min(1.0, lt / 0.006);
                    double env = Math.exp(-lt * 5.2) * att;
                    // Subtle chorus detune for rich acoustic bloom
                    double fund = (Math.sin(2.0 * Math.PI * f * lt)
                            + Math.sin(2.0 * Math.PI * (f * 1.003) * lt)) * 0.5;
                    double harm2 = Math.sin(2.0 * Math.PI * (f * 2.0) * lt) * Math.exp(-lt * 10.0);
                    double harm3 = Math.sin(2.0 * Math.PI * (f * 3.0) * lt) * Math.exp(-lt * 18.0);
                    mix[i] += (fund * 0.72 + harm2 * 0.21 + harm3 * 0.07) * env * g;
                }
            }
            double vol = (soundVolume / 100.0) * 0.88;
            playPcmBuffer(finalizeSfxMix(mix, SFX_SAMPLE_RATE, vol, 0.24), SFX_SAMPLE_RATE);
        });
    }

    /**
     * Ultra-crisp Apple-style tactile glass/wood micro-tick for menu buttons and controls.
     */
    public void playClickSound() {
        vibrate(10);
        if (!soundEnabled || soundVolume <= 0) return;

        audioExecutor.execute(() -> {
            int numSamples = (SFX_SAMPLE_RATE * 30) / 1000;
            double[] mix = new double[numSamples];
            double phase = 0.0;
            double lp = 0.0;

            for (int i = 0; i < numSamples; i++) {
                double t = i / (double) SFX_SAMPLE_RATE;
                double att = Math.min(1.0, t / 0.0008);
                double env = Math.exp(-t * 175.0) * att;
                double f = 560.0 + 780.0 * Math.exp(-t * 240.0);
                phase += (2.0 * Math.PI * f) / SFX_SAMPLE_RATE;

                double white = random.nextDouble() * 2.0 - 1.0;
                lp += 0.32 * (white - lp);
                double click = Math.sin(phase) * 0.68 + lp * Math.exp(-t * 420.0) * 0.32;
                mix[i] = click * env * 0.58;
            }
            double vol = (soundVolume / 100.0) * 0.72;
            playPcmBuffer(finalizeSfxMix(mix, SFX_SAMPLE_RATE, vol, 0.0), SFX_SAMPLE_RATE);
        });
    }

    private short clampSample(double normalized) {
        double clamped = Math.max(-1.0, Math.min(1.0, normalized));
        return (short) (clamped * Short.MAX_VALUE);
    }

    private void playPcmBuffer(short[] buffer, int sampleRate) {
        AudioTrack track = null;
        try {
            int byteCount = buffer.length * 2;
            track = new AudioTrack(
                    new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    byteCount,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
            );
            track.write(buffer, 0, buffer.length);
            track.play();
            long sleepMs = (buffer.length * 1000L) / sampleRate + 35L;
            Thread.sleep(sleepMs);
        } catch (Exception ignored) {
        } finally {
            if (track != null) {
                try {
                    track.stop();
                } catch (Exception ignored) {
                }
                try {
                    track.release();
                } catch (Exception ignored) {
                }
            }
        }
    }

    // =========================================================================
    // SETTINGS EXPORT & IMPORT (OFFLINE JSON BACKUP)
    // =========================================================================

    public String exportSettingsToJson(LocalProfileManager profileManager) {
        java.util.LinkedHashMap<String, Object> s = new java.util.LinkedHashMap<>();
        s.put("soundEnabled", soundEnabled);
        s.put("soundVolume", soundVolume);
        s.put("vibrationEnabled", vibrationEnabled);
        s.put("hapticIntensity", hapticIntensity);
        s.put("showLegalMoves", showLegalMoves);
        s.put("showCoordinates", showCoordinates);
        s.put("aiDifficulty", aiDifficulty);
        s.put("selectedEngineId", getSelectedEngineId());
        s.put("woodStyle", woodStyle);
        s.put("pieceStyle", pieceStyle);
        s.put("autoSaveEnabled", autoSaveEnabled);
        s.put("uiAppearanceMode", uiAppearanceMode);
        s.put("appleFontStyle", appleFontStyle);
        s.put("accentColorIndex", accentColorIndex);
        s.put("lowProcessorAmoledMode", lowProcessorAmoledMode);
        s.put("nothingLightMode", nothingLightMode);
        s.put("reduceAnimations", reduceAnimations);
        s.put("reduceGlassEffect", reduceGlassEffect);
        s.put("pauseAmbientLighting", pauseAmbientLighting);
        s.put("useBitChordTabTray", useBitChordTabTray);
        s.put("minimalSwipeableTray", minimalSwipeableTray);
        s.put("pvpOppositePieces", pvpOppositePieces);
        s.put("pvp3DAutoRotate", pvp3DAutoRotate);
        s.put("woodenPieces3D", woodenPieces3D);
        s.put("board3DRotationMode", board3DRotationMode);
        s.put("board3DLockCamera", board3DLockCamera);
        s.put("profileBannerBg", getProfileBannerBg());
        s.put("profileBannerPiece", getProfileBannerPiece());
        s.put("profileBannerPieceWhite", profileBannerPieceWhite);
        s.put("profileBannerPieceStyle", getProfileBannerPieceStyle());
        s.put("appLogoSyncWithBoard", appLogoSyncWithBanner);
        s.put("appLogoBg", getAppLogoBg());
        s.put("appLogoPiece", getAppLogoPiece());
        s.put("appLogoPieceWhite", appLogoPieceWhite);
        s.put("appLogoPieceStyle", getAppLogoPieceStyle());

        java.util.LinkedHashMap<String, Object> p = null;
        if (profileManager != null) {
            p = new java.util.LinkedHashMap<>();
            LocalProfileManager.ProfileSnapshot snap = profileManager.getSnapshot();
            p.put("displayName", snap.displayName);
            p.put("accentColorArgb", snap.accentColorArgb);
            p.put("preferredBoardMode", snap.preferredBoardMode);
        }
        return SettingsBackupCodec.encodeJson(s, p, System.currentTimeMillis());
    }

    public int importSettingsFromJson(String rawJson, LocalProfileManager profileManager) {
        SettingsBackupCodec.ParsedBackup parsed = SettingsBackupCodec.decodeJson(rawJson);
        java.util.Map<String, Object> s = parsed.settings;
        SharedPreferences.Editor ed = prefs.edit();
        int applied = 0;

        Boolean b;
        Integer n;
        String str;

        if ((b = readBool(s, "soundEnabled")) != null) { ed.putBoolean(KEY_SOUND_ENABLED, b); applied++; }
        if ((n = readInt(s, "soundVolume")) != null) { ed.putInt(KEY_SOUND_VOLUME, clamp(n, 0, 100)); applied++; }
        if ((b = readBool(s, "vibrationEnabled")) != null) { ed.putBoolean(KEY_VIBRATION_ENABLED, b); applied++; }
        if ((n = readInt(s, "hapticIntensity")) != null) { ed.putInt(KEY_HAPTIC_INTENSITY, clamp(n, 10, 100)); applied++; }
        if ((b = readBool(s, "showLegalMoves")) != null) { ed.putBoolean(KEY_SHOW_LEGAL_MOVES, b); applied++; }
        if ((b = readBool(s, "showCoordinates")) != null) { ed.putBoolean(KEY_SHOW_COORDINATES, b); applied++; }
        if ((n = readInt(s, "aiDifficulty")) != null) { ed.putInt(KEY_AI_DIFFICULTY, clamp(n, 1, DIFFICULTY_COUNT)); applied++; }
        if ((str = readString(s, "selectedEngineId")) != null && !str.isEmpty()) {
            EngineDownloader.EngineSpec spec = EngineDownloader.findEngineById(str);
            if (spec != null && spec.id != null && spec.id.equals(str)) {
                ed.putString(KEY_SELECTED_ENGINE_ID, str);
                applied++;
            }
        }
        if ((n = readInt(s, "woodStyle")) != null) { ed.putInt(KEY_WOOD_STYLE, clamp(n, 0, ChessPieceVectorRenderer.BOARD_STYLE_COUNT - 1)); applied++; }
        if ((n = readInt(s, "pieceStyle")) != null) { ed.putInt(KEY_PIECE_STYLE, clamp(n, 0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1)); applied++; }
        if ((b = readBool(s, "autoSaveEnabled")) != null) { ed.putBoolean(KEY_AUTO_SAVE_ENABLED, b); applied++; }
        if ((n = readInt(s, "uiAppearanceMode")) != null) { ed.putInt(KEY_UI_APPEARANCE_MODE, clamp(n, 0, 2)); applied++; }
        if ((n = readInt(s, "appleFontStyle")) != null) { ed.putInt(KEY_APPLE_FONT_STYLE, clamp(n, 0, 2)); applied++; }
        if ((n = readInt(s, "accentColorIndex")) != null) { ed.putInt(KEY_ACCENT_COLOR_INDEX, clamp(n, 0, 3)); applied++; }
        if ((b = readBool(s, "lowProcessorAmoledMode")) != null) { ed.putBoolean(KEY_LOW_PROCESSOR_AMOLED_MODE, b); applied++; }
        if ((b = readBool(s, "nothingLightMode")) != null) { ed.putBoolean(KEY_NOTHING_LIGHT_MODE, b); applied++; }
        if ((b = readBool(s, "reduceAnimations")) != null) { ed.putBoolean(KEY_REDUCE_ANIMATIONS, b); applied++; }
        if ((b = readBool(s, "reduceGlassEffect")) != null) { ed.putBoolean(KEY_REDUCE_GLASS_EFFECT, b); applied++; }
        if ((b = readBool(s, "pauseAmbientLighting")) != null) { ed.putBoolean(KEY_PAUSE_AMBIENT_LIGHTING, b); applied++; }
        if ((b = readBool(s, "useBitChordTabTray")) != null) { ed.putBoolean(KEY_USE_BITCHORD_TAB_TRAY, b); applied++; }
        if ((b = readBool(s, "minimalSwipeableTray")) != null) { ed.putBoolean(KEY_MINIMAL_SWIPEABLE_TRAY, b); applied++; }
        if ((b = readBool(s, "pvpOppositePieces")) != null) { ed.putBoolean(KEY_PVP_OPPOSITE_PIECES, b); applied++; }
        if ((b = readBool(s, "pvp3DAutoRotate")) != null) { ed.putBoolean(KEY_PVP_3D_AUTO_ROTATE, b); applied++; }
        if ((b = readBool(s, "woodenPieces3D")) != null) { ed.putBoolean(KEY_3D_WOODEN_PIECES, b); applied++; }
        if ((n = readInt(s, "board3DRotationMode")) != null) { ed.putInt(KEY_3D_ROTATION_MODE, clamp(n, ROTATION_MODE_BACK_AND_FORTH, ROTATION_MODE_FACE_TO_FACE)); applied++; }
        if ((b = readBool(s, "board3DLockCamera")) != null) { ed.putBoolean(KEY_3D_LOCK_CAMERA, b); applied++; }
        if ((n = readInt(s, "profileBannerBg")) != null) { ed.putInt(KEY_PROFILE_BANNER_BG, clamp(n, 0, 7)); applied++; }
        if ((n = readInt(s, "profileBannerPiece")) != null) { ed.putInt(KEY_PROFILE_BANNER_PIECE, clamp(n, 0, 5)); applied++; }
        if ((b = readBool(s, "profileBannerPieceWhite")) != null) { ed.putBoolean(KEY_PROFILE_BANNER_PIECE_WHITE, b); applied++; }
        if ((n = readInt(s, "profileBannerPieceStyle")) != null) { ed.putInt(KEY_PROFILE_BANNER_PIECE_STYLE, clamp(n, 0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1)); applied++; }
        Boolean syncLogo = readBool(s, "appLogoSyncWithBoard");
        if (syncLogo == null) syncLogo = readBool(s, "appLogoSyncWithBanner");
        if (syncLogo != null) { ed.putBoolean(KEY_APP_LOGO_SYNC_BANNER, syncLogo); applied++; }
        if ((n = readInt(s, "appLogoBg")) != null) { ed.putInt(KEY_APP_LOGO_BG, clamp(n, 0, 7)); applied++; }
        if ((n = readInt(s, "appLogoPiece")) != null) { ed.putInt(KEY_APP_LOGO_PIECE, clamp(n, 0, 5)); applied++; }
        if ((b = readBool(s, "appLogoPieceWhite")) != null) { ed.putBoolean(KEY_APP_LOGO_PIECE_WHITE, b); applied++; }
        if ((n = readInt(s, "appLogoPieceStyle")) != null) { ed.putInt(KEY_APP_LOGO_PIECE_STYLE, clamp(n, 0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1)); applied++; }

        ed.commit();
        loadSettings();

        if (profileManager != null && parsed.localProfile != null) {
            String pName = readString(parsed.localProfile, "displayName");
            if (pName != null && !pName.trim().isEmpty()) {
                profileManager.setDisplayName(pName);
                applied++;
            }
            Integer pColor = readInt(parsed.localProfile, "accentColorArgb");
            if (pColor != null) {
                profileManager.setAccentColorArgb(pColor);
                applied++;
            }
            String pMode = readString(parsed.localProfile, "preferredBoardMode");
            if (pMode != null) {
                profileManager.setPreferredBoardMode(pMode);
                applied++;
            }
        }
        return applied;
    }

    private static Boolean readBool(java.util.Map<String, Object> m, String key) {
        Object v = m.get(key);
        return (v instanceof Boolean) ? (Boolean) v : null;
    }

    private static Integer readInt(java.util.Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v instanceof Number) return ((Number) v).intValue();
        return null;
    }

    private static String readString(java.util.Map<String, Object> m, String key) {
        Object v = m.get(key);
        return (v instanceof String) ? (String) v : null;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
