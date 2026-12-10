package com.example.chessera;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import kotlin.Unit;

public class MainActivity extends AppCompatActivity {

    private EngineRunner chessEngine;
    private boolean stockfishReady = false;
    private chessGame game;
    private SoundAndSettingsManager settingsManager;
    private LocalProfileManager localProfileManager;
    private LocalHistoryDb localHistoryDb;
    private TokenVault tokenVault;
    private LichessAuthManager lichessAuthManager;
    private LichessBoardClient lichessBoardClient;
    private LichessFriendManager lichessFriendManager;
    private LichessChallengeManager lichessChallengeManager;
    private LichessRoomManager lichessRoomManager;
    private ChessBoardView chessBoardView;
    private ChessBoard3DView chessBoard3DView;
    private ComposeUiController uiController;

    private volatile boolean isActivityInForeground = true;
    private volatile String activeLichessGameId = null;
    private volatile String activeLichessWhiteName = "White";
    private volatile String activeLichessBlackName = "Black";
    private volatile boolean lichessMatchFinished = false;

    private boolean isPlayingGame = false;
    private int aiRequestId = 0;
    private static final long AI_MIN_THINK_PAUSE_MS = 420L;
    private static final long PLAY_TIME_TICK_INTERVAL_MS = 5000L;
    private volatile long aiMoveRequestedAtMs = 0L;
    private long lastPlayTimeTickMs = 0L;
    private final ExecutorService fallbackAiExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable playTimeTickerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isPlayingGame || !isActivityInForeground || game == null || game.isGameOver()
                    || (uiController != null && uiController.isPostGameReviewMode())) {
                lastPlayTimeTickMs = 0L;
                return;
            }
            flushActivePlayTime(true);
            mainHandler.postDelayed(this, PLAY_TIME_TICK_INTERVAL_MS);
        }
    };

    // Stockfish UCI Evaluation Tracking (normalized from White's perspective)
    private volatile boolean activeSearchIsWhiteTurn = true;
    private volatile int latestStockfishWhiteCp = 0;
    private volatile int latestStockfishWhiteMate = 0;
    private volatile int latestPv2WhiteCp = 0;
    private volatile int latestPv2WhiteMate = 0;
    private volatile boolean latestHasPv2 = false;

    // Historical Review Cursor (-2 = Live position, -1 = Start of game |<, 0..N-1 = specific move ply)
    private int reviewCursorPly = -2;

    // Sequential Background Stockfish Game Analysis State (evaluates N+1 positions with MultiPV 2)
    private boolean isRunningBatchAnalysis = false;
    private int batchPosIndex = 0;
    private int batchAnalysisTicket = 0;
    private int[] batchPosWhiteCp;
    private int[] batchPosWhiteMate;
    private int[] batchPosPv2WhiteCp;
    private int[] batchPosPv2WhiteMate;
    private boolean[] batchPosHasPv2;
    private String[] batchPosBestUci;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setRequestedOrientation(preferredBaseOrientation());

        settingsManager = new SoundAndSettingsManager(this);
        localProfileManager = new LocalProfileManager(this);
        localHistoryDb = new LocalHistoryDb(this);
        tokenVault = new TokenVault(this);
        lichessAuthManager = new LichessAuthManager(this, tokenVault);
        lichessBoardClient = new LichessBoardClient();
        lichessFriendManager = new LichessFriendManager();
        lichessChallengeManager = new LichessChallengeManager();
        lichessRoomManager = new LichessRoomManager();
        settingsManager.setPlayerName(localProfileManager.getDisplayName());
        game = new chessGame("standard");

        uiController = new ComposeUiController(
                mode -> {
                    startGameWithMode(mode);
                    return Unit.INSTANCE;
                },
                () -> {
                    resumeSavedMatch();
                    return Unit.INSTANCE;
                },
                serializedHistoryState -> {
                    loadHistoryMatch(serializedHistoryState);
                    return Unit.INSTANCE;
                },
                () -> {
                    settingsManager.playClickSound();
                    cancelSequentialStockfishAnalysis();
                    if (settingsManager.isAutoSaveEnabled() && !game.isGameOver()) {
                        settingsManager.saveGame(game);
                    }
                    showHomeScreen();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleUndoMove();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleSaveMatch();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleNewGame();
                    return Unit.INSTANCE;
                },
                targetMode -> {
                    switchLiveModeFromFreestyle(targetMode);
                    return Unit.INSTANCE;
                },
                (stateAfter, playedUci, bestUci) -> {
                    previewAnalysisStepOn3DBoard(stateAfter, playedUci, bestUci);
                    return Unit.INSTANCE;
                },
                () -> {
                    handleReviewFirst();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleReviewPrev();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleReviewNext();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleReviewLive();
                    return Unit.INSTANCE;
                },
                plyIndex -> {
                    handleSelectReviewPly(plyIndex);
                    return Unit.INSTANCE;
                },
                () -> {
                    startSequentialStockfishGameAnalysis();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleResumeFromReviewPly();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleOpenPreviousGameReviewOnBoard();
                    return Unit.INSTANCE;
                },
                engineId -> {
                    handleSelectChessEngine(engineId);
                    return Unit.INSTANCE;
                },
                engineId -> {
                    handleDownloadChessEngine(engineId);
                    return Unit.INSTANCE;
                },
                isLightSystemBar -> {
                    updateHomeSystemBarAppearance(isLightSystemBar);
                    return Unit.INSTANCE;
                },
                engineId -> {
                    handleDeleteChessEngine(engineId);
                    return Unit.INSTANCE;
                },
                engineId -> {
                    handlePauseChessEngine(engineId);
                    return Unit.INSTANCE;
                },
                enable3D -> {
                    handleToggle3DBoard(enable3D);
                    return Unit.INSTANCE;
                },
                () -> {
                    handleDownloadBoard3D();
                    return Unit.INSTANCE;
                },
                () -> {
                    handlePauseBoard3D();
                    return Unit.INSTANCE;
                },
                () -> {
                    handleDeleteBoard3D();
                    return Unit.INSTANCE;
                }
        );

        uiController.setBoard3DInstalled(Board3DDownloader.isInstalled(this));
        wireLocalAndLichessUiCallbacks();
        refreshLocalProfileAndHistoryUi(false);
        if (lichessAuthManager.isLinked()) {
            uiController.setLichessLinked(true);
            uiController.setLichessAccountSummary(lichessAuthManager.getCachedSummary());
            uiController.setMissingLichessChallengeScope(!lichessAuthManager.hasFriendChallengeScope());
            refreshLichessProfileInternal(false);
            ensurePersistentLichessEventStream();
        }

        chessBoardView = new ChessBoardView(this, game, settingsManager, (fen, isGameOver, statusMsg) ->
                handlePlayerMoveCompleted(fen, isGameOver, statusMsg, false)
        );

        chessBoard3DView = new ChessBoard3DView(this, game, settingsManager, (fen, isGameOver, statusMsg) ->
                handlePlayerMoveCompleted(fen, isGameOver, statusMsg, true)
        );

        // Wire Interactive Pawn Promotion Picker (Queen, Rook, Bishop, Knight) on both 2D and 3D boards
        ChessBoardView.OnPromotionRequestedListener promotionListener = (fromR, fromC, toR, toC, isWhite) ->
                uiController.setPendingPromotion(new PendingPromotionMove(fromR, fromC, toR, toC, isWhite));
        chessBoardView.setPromotionListener(promotionListener);
        chessBoard3DView.setPromotionListener(promotionListener);

        ComposeView composeView = ChesseraComposeHost.createComposeView(
                this,
                game,
                settingsManager,
                chessBoardView,
                chessBoard3DView,
                uiController
        );
        setContentView(composeView);
        showHomeScreen();

        // System Back Button / Gesture: Step-by-step navigation across modals, sub-pages, tabs & gameplay
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (uiController != null && uiController.consumeDeviceBackStep()) {
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });

        // Schedule twice-daily playful chess reminders with custom notification chime
        ChesseraPlayReminderScheduler.ensureScheduled(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(
                        this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        1042
                );
            }
        }

        // Defer heavy background engine WebView/download until after first frame & opening animation settle
        mainHandler.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            handleLichessRedirectIfPresent(getIntent());
            handleRoomDeepLinkIfPresent(getIntent());
            fallbackAiExecutor.execute(() -> ChesseraUpdateManager.INSTANCE.cleanupCachedUpdates(this));
            EngineDownloader.EngineSpec initialSpec = EngineDownloader.findEngineById(settingsManager.getSelectedEngineId());
            if (!initialSpec.isBuiltIn && EngineDownloader.isEngineInstalled(this, initialSpec)) {
                startStockfishEngine(initialSpec.fileName);
            } else {
                EngineDownloader.EngineSpec sf19 = EngineDownloader.findEngineById(EngineDownloader.ENGINE_ID_STOCKFISH_19);
                if (EngineDownloader.isEngineInstalled(this, sf19)) {
                    startStockfishEngine(sf19.fileName);
                } else {
                    uiController.setEngineStatusText("Downloading Stockfish 19...");
                    EngineDownloader.downloadEngine(this, null, () -> {
                        uiController.setEngineCatalogVersion(uiController.getEngineCatalogVersion() + 1);
                        startStockfishEngine(sf19.fileName);
                    });
                }
            }
        }, 950L);
    }

    private void handleSelectChessEngine(String engineId) {
        EngineDownloader.EngineSpec spec = EngineDownloader.findEngineById(engineId);
        settingsManager.setSelectedEngineId(spec.id);
        uiController.setEngineStatusText(spec.displayName + " Ready");
        uiController.setEngineCatalogVersion(uiController.getEngineCatalogVersion() + 1);

        if (!spec.isBuiltIn && EngineDownloader.isEngineInstalled(this, spec)) {
            startStockfishEngine(spec.fileName);
        }
    }

    private void handleDownloadChessEngine(String engineId) {
        if (uiController.getDownloadingEngineId() != null) return;
        EngineDownloader.EngineSpec spec = EngineDownloader.findEngineById(engineId);
        if (spec.isBuiltIn || EngineDownloader.isEngineInstalled(this, spec)) {
            handleSelectChessEngine(spec.id);
            return;
        }

        boolean resumingSame = spec.id.equals(uiController.getPausedDownloadEngineId());
        float initialFrac = resumingSame ? uiController.getPausedDownloadProgressFraction() : 0f;
        String initialText = resumingSame ? uiController.getPausedDownloadProgressText() : "";

        uiController.setPausedDownloadEngineId(null);
        uiController.setDownloadingEngineId(spec.id);
        uiController.setEngineDownloadConnecting(true);
        uiController.setEngineDownloadProgressText(initialText);
        uiController.setEngineDownloadProgressFraction(initialFrac);

        EngineDownloader.downloadEngine(this, spec, new EngineDownloader.DownloadProgressListener() {
            @Override
            public void onProgress(String id, long downloadedKb, float progressFraction) {
                if (!id.equals(uiController.getDownloadingEngineId())) return;
                uiController.setEngineDownloadConnecting(false);
                int pct = Math.max(1, Math.min(99, Math.round(progressFraction * 100f)));
                uiController.setEngineDownloadProgressText(pct + "% • " + downloadedKb + " KB");
                uiController.setEngineDownloadProgressFraction(progressFraction);
            }

            @Override
            public void onPaused(String id, long downloadedKb, float progressFraction) {
                uiController.setDownloadingEngineId(null);
                uiController.setEngineDownloadConnecting(false);
                if (downloadedKb > 0 && progressFraction > 0.01f) {
                    int pct = Math.max(1, Math.min(99, Math.round(progressFraction * 100f)));
                    uiController.setPausedDownloadEngineId(id);
                    uiController.setPausedDownloadProgressFraction(progressFraction);
                    uiController.setPausedDownloadProgressText(pct + "% • " + downloadedKb + " KB");
                } else {
                    uiController.setPausedDownloadEngineId(null);
                    uiController.setPausedDownloadProgressFraction(0f);
                    uiController.setPausedDownloadProgressText("");
                }
                uiController.setEngineDownloadProgressText("");
                uiController.setEngineDownloadProgressFraction(0f);
            }

            @Override
            public void onComplete(String id, long totalKb) {
                uiController.setDownloadingEngineId(null);
                uiController.setEngineDownloadConnecting(false);
                uiController.setPausedDownloadEngineId(null);
                uiController.setEngineDownloadProgressText("");
                uiController.setEngineDownloadProgressFraction(0f);
                handleSelectChessEngine(id);
            }

            @Override
            public void onError(String id, String message) {
                uiController.setDownloadingEngineId(null);
                uiController.setEngineDownloadConnecting(false);
                uiController.setEngineDownloadProgressText("");
                uiController.setEngineDownloadProgressFraction(0f);
                uiController.setEngineStatusText("Download failed: " + message);
                uiController.setEngineCatalogVersion(uiController.getEngineCatalogVersion() + 1);
            }
        });
    }

    private void handlePauseChessEngine(String engineId) {
        if (engineId == null) return;
        if (engineId.equals(uiController.getDownloadingEngineId())) {
            EngineDownloader.pauseDownload(engineId);
        }
    }

    private void handleDeleteChessEngine(String engineId) {
        EngineDownloader.EngineSpec spec = EngineDownloader.findEngineById(engineId);
        if (spec == null || spec.isBuiltIn) return;

        EngineDownloader.deleteEngine(this, spec);

        if (spec.id.equals(settingsManager.getSelectedEngineId())) {
            String fallbackId = EngineDownloader.ENGINE_ID_TACTICIAN;
            for (EngineDownloader.EngineSpec candidate : EngineDownloader.getEngineCatalog()) {
                if (!candidate.id.equals(spec.id) && !candidate.isBuiltIn && EngineDownloader.isEngineInstalled(this, candidate)) {
                    fallbackId = candidate.id;
                    break;
                }
            }
            handleSelectChessEngine(fallbackId);
        } else {
            uiController.setEngineCatalogVersion(uiController.getEngineCatalogVersion() + 1);
            uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        }
    }

    private boolean usedUndoInCurrentMatch = false;

    private void recordCompletedGameResult() {
        if (game.isOnlineMultiplayerMode()) {
            return; // Lichess outcomes & history are persisted cleanly by finishLichessMatch()
        }
        uiController.setUnlockNoticeMessage(null);
        boolean inCheck = game.isKingInCheck(game.isWhiteTurn());
        String reason = game.getGameOverReason();
        String pgnResult;
        if (!inCheck || (reason != null && reason.startsWith("Draw"))) {
            pgnResult = "1/2-1/2";
            settingsManager.recordGameOutcome(false, true);
            String badge = (reason != null && !reason.isEmpty()) ? reason + " 🤝" : "Draw 🤝";
            settingsManager.recordMatchToHistory(game, badge);
        } else {
            boolean whiteWon = !game.isWhiteTurn();
            pgnResult = whiteWon ? "1-0" : "0-1";
            settingsManager.recordGameOutcome(whiteWon, false);
            settingsManager.recordMatchToHistory(game, whiteWon ? "Victory 🏆" : "Checkmate");

            // Unlock next difficulty level for the active chess engine if won WITHOUT Undo
            boolean isVsBotMatch = !game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isOnlineMultiplayerMode();
            if (whiteWon && isVsBotMatch) {
                String engineId = settingsManager.getSelectedEngineId();
                int currentLevel = settingsManager.getAiDifficulty();
                int maxBefore = settingsManager.getMaxUnlockedLevel(engineId);
                if (!usedUndoInCurrentMatch) {
                    localProfileManager.recordNoUndoAiWin();
                    if (settingsManager.unlockNextLevelForEngine(engineId, currentLevel)) {
                        String nextLabel = SoundAndSettingsManager.getDifficultyLabel(currentLevel + 1);
                        String engName = EngineDownloader.findEngineById(engineId).displayName;
                        uiController.setUnlockNoticeMessage("Unlocked " + nextLabel + " for " + engName + "!");
                        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
                    }
                } else if (currentLevel >= maxBefore && maxBefore < SoundAndSettingsManager.DIFFICULTY_COUNT) {
                    String nextLabel = SoundAndSettingsManager.getDifficultyLabel(currentLevel + 1);
                    uiController.setUnlockNoticeMessage("Undo was used — win without Undo to unlock " + nextLabel + ".");
                }
            }
        }
        // Expire one-time cracked-ice temporary level pass once the match concludes
        settingsManager.consumeTemporaryLevelUnlock();

        String storageMode = game.isFreestyleMode()
                ? LocalProfileManager.MODE_FREESTYLE
                : (game.isPassAndPlayMode() ? LocalProfileManager.MODE_PASS_AND_PLAY : LocalProfileManager.MODE_AI);
        String whitePlayer = localProfileManager.getDisplayName();
        String blackPlayer = game.isFreestyleMode()
                ? "Freestyle Black"
                : (game.isPassAndPlayMode()
                    ? "Player 2"
                    : EngineDownloader.findEngineById(settingsManager.getSelectedEngineId()).displayName);
        localProfileManager.recordBestWinStreak(settingsManager.getWinStreak());
        flushActivePlayTime(false);
        localProfileManager.recordOutcome(storageMode, pgnResult, true);
        localHistoryDb.insertGame(
                whitePlayer,
                blackPlayer,
                storageMode,
                pgnResult,
                extractUciMovesFromGame(game),
                game.toFEN(),
                System.currentTimeMillis()
        );
        refreshLocalProfileAndHistoryUi(true);
    }

    private void handlePlayerMoveCompleted(String fen, boolean isGameOver, String statusMsg, boolean from3DBoard) {
        localProfileManager.recordPlayerMove(uiController != null && uiController.is3DBoardMode());
        if (from3DBoard) {
            chessBoardView.refreshBoard();
        } else if (chessBoard3DView != null) {
            chessBoard3DView.setReviewPreviewActive(false);
            chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
            String lastUci = (lastRec != null && lastRec.playedMoveUci != null) ? lastRec.playedMoveUci : "";
            boolean wCheck = !game.isFreestyleMode() && game.isKingInCheck(true);
            boolean bCheck = !game.isFreestyleMode() && game.isKingInCheck(false);
            if (uiController != null && uiController.is3DBoardMode() && lastUci.length() >= 4) {
                chessBoard3DView.animateMove(lastUci, fen, wCheck, bCheck);
            } else {
                chessBoard3DView.syncFromGame(fen, lastUci, wCheck, bCheck);
            }
        }

        uiController.setTurnStatusText(chessBoardView.buildStatusText());
        uiController.bumpBoardMoveVersion();
        uiController.setHasCompletedGameAnalysis(false);
        syncReviewUiWithGame(true);

        if (settingsManager.isAutoSaveEnabled()) {
            if (isGameOver) {
                settingsManager.clearSavedGame();
            } else {
                settingsManager.saveGame(game);
            }
        }

        if (game.isOnlineMultiplayerMode()) {
            if (activeLichessGameId != null && !lichessMatchFinished) {
                chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
                if (lastRec != null && lastRec.playedMoveUci != null && !lastRec.playedMoveUci.isEmpty()) {
                    lichessBoardClient.sendMove(activeLichessGameId, lastRec.playedMoveUci, (success, message) -> {
                        if (!success && message != null && !message.isEmpty()) {
                            uiController.setLichessNonBlockingNotice(message);
                        } else {
                            uiController.setLichessNonBlockingNotice(null);
                        }
                    });
                }
            }
            return;
        }

        if (isGameOver) {
            recordCompletedGameResult();
            mainHandler.postDelayed(() -> uiController.setGameOverMessage(statusMsg), 350);
            return;
        } else {
            refreshLocalProfileAndHistoryUi(true);
        }

        if (game.isPassAndPlayMode()) {
            mainHandler.postDelayed(() -> {
                if (isPlayingGame && game.isPassAndPlayMode()) {
                    sync3DCameraForTurn(false);
                }
            }, 240);
        }

        if (!game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isOnlineMultiplayerMode() && !game.isWhiteTurn()) {
            triggerAiMove(fen);
        }
    }

    private void handleToggle3DBoard(boolean enable3D) {
        settingsManager.playClickSound();
        settingsManager.vibrate(12);
        chessBoardView.clearSelection();
        if (chessBoard3DView != null) {
            chessBoard3DView.clearSelection();
        }
        if (enable3D) {
            if (!Board3DDownloader.isInstalled(this)) {
                uiController.setBoard3DInstalled(false);
                uiController.setBoard3DDownloadError(null);
                uiController.setShowBoard3DDownloadSheet(true);
                return;
            }
            if (chessBoard3DView != null) {
                chessBoard3DView.ensureSceneLoaded();
                chessBoard3DView.setWoodenPieces(settingsManager.isWoodenPieces3D());
                chessBoard3DView.setCameraLocked(settingsManager.isBoard3DLockCamera());
            }
            uiController.set3DBoardMode(true);
            localProfileManager.setPreferredBoardMode(LocalProfileManager.BOARD_MODE_3D);
            uiController.setLocalProfileSnapshot(localProfileManager.getSnapshot());
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            sync3DCameraForTurn(true);
            List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
            if (reviewCursorPly == -1 && !logs.isEmpty()) {
                sync3DBoardForHistoricalReview(null, logs.get(0).beforeStateSerialized);
            } else if (reviewCursorPly >= 0 && reviewCursorPly < logs.size()) {
                sync3DBoardForHistoricalReview(logs.get(reviewCursorPly), logs.get(0).beforeStateSerialized);
            } else {
                sync3DBoardFromLiveGame();
            }
            if (chessBoard3DView != null) {
                chessBoard3DView.playIntroSwoop();
            }
        } else {
            uiController.set3DBoardMode(false);
            localProfileManager.setPreferredBoardMode(LocalProfileManager.BOARD_MODE_2D);
            uiController.setLocalProfileSnapshot(localProfileManager.getSnapshot());
            setRequestedOrientation(preferredBaseOrientation());
            chessBoardView.invalidate();
        }
    }

    private void handleDownloadBoard3D() {
        if (uiController.isDownloadingBoard3D()) return;
        if (Board3DDownloader.isInstalled(this)) {
            uiController.setBoard3DInstalled(true);
            uiController.setBoard3DVersion(uiController.getBoard3DVersion() + 1);
            if (uiController.getShowBoard3DDownloadSheet()) {
                uiController.setShowBoard3DDownloadSheet(false);
                handleToggle3DBoard(true);
            }
            return;
        }

        boolean resuming = uiController.isBoard3DDownloadPaused();
        float initialFrac = resuming ? uiController.getBoard3DPausedProgressFraction() : 0f;
        String initialText = resuming ? uiController.getBoard3DPausedProgressText() : "";

        uiController.setBoard3DDownloadPaused(false);
        uiController.setDownloadingBoard3D(true);
        uiController.setBoard3DConnecting(true);
        uiController.setBoard3DDownloadError(null);
        uiController.setBoard3DDownloadProgressText(initialText);
        uiController.setBoard3DDownloadProgressFraction(initialFrac);

        Board3DDownloader.downloadBoard3D(this, new Board3DDownloader.DownloadProgressListener() {
            @Override
            public void onProgress(long downloadedKb, float progressFraction) {
                if (!uiController.isDownloadingBoard3D()) return;
                uiController.setBoard3DConnecting(false);
                int pct = Math.max(1, Math.min(99, Math.round(progressFraction * 100f)));
                uiController.setBoard3DDownloadProgressText(pct + "% • " + downloadedKb + " KB");
                uiController.setBoard3DDownloadProgressFraction(progressFraction);
            }

            @Override
            public void onPaused(long downloadedKb, float progressFraction) {
                uiController.setDownloadingBoard3D(false);
                uiController.setBoard3DConnecting(false);
                if (downloadedKb > 0 && progressFraction > 0.01f) {
                    int pct = Math.max(1, Math.min(99, Math.round(progressFraction * 100f)));
                    uiController.setBoard3DDownloadPaused(true);
                    uiController.setBoard3DPausedProgressFraction(progressFraction);
                    uiController.setBoard3DPausedProgressText(pct + "% • " + downloadedKb + " KB");
                } else {
                    uiController.setBoard3DDownloadPaused(false);
                    uiController.setBoard3DPausedProgressFraction(0f);
                    uiController.setBoard3DPausedProgressText("");
                }
                uiController.setBoard3DDownloadProgressText("");
                uiController.setBoard3DDownloadProgressFraction(0f);
            }

            @Override
            public void onComplete(long totalKb) {
                uiController.setDownloadingBoard3D(false);
                uiController.setBoard3DConnecting(false);
                uiController.setBoard3DDownloadPaused(false);
                uiController.setBoard3DDownloadProgressText("");
                uiController.setBoard3DDownloadProgressFraction(0f);
                uiController.setBoard3DPausedProgressText("");
                uiController.setBoard3DPausedProgressFraction(0f);
                uiController.setBoard3DDownloadError(null);
                uiController.setBoard3DInstalled(true);
                uiController.setBoard3DVersion(uiController.getBoard3DVersion() + 1);

                if (uiController.getShowBoard3DDownloadSheet() && isPlayingGame) {
                    uiController.setShowBoard3DDownloadSheet(false);
                    handleToggle3DBoard(true);
                }
            }

            @Override
            public void onError(String message) {
                uiController.setDownloadingBoard3D(false);
                uiController.setBoard3DConnecting(false);
                uiController.setBoard3DDownloadProgressText("");
                uiController.setBoard3DDownloadProgressFraction(0f);
                uiController.setBoard3DDownloadError(message);
                uiController.setBoard3DVersion(uiController.getBoard3DVersion() + 1);
            }
        });
    }

    private void handlePauseBoard3D() {
        if (uiController.isDownloadingBoard3D()) {
            Board3DDownloader.pauseDownload();
        }
    }

    private void handleDeleteBoard3D() {
        Board3DDownloader.deleteBoard3D(this);
        if (chessBoard3DView != null) {
            chessBoard3DView.unloadScene();
        }
        uiController.set3DBoardMode(false);
        setRequestedOrientation(preferredBaseOrientation());
        uiController.setShowBoard3DDownloadSheet(false);
        uiController.setDownloadingBoard3D(false);
        uiController.setBoard3DConnecting(false);
        uiController.setBoard3DDownloadPaused(false);
        uiController.setBoard3DDownloadProgressText("");
        uiController.setBoard3DDownloadProgressFraction(0f);
        uiController.setBoard3DPausedProgressText("");
        uiController.setBoard3DPausedProgressFraction(0f);
        uiController.setBoard3DDownloadError(null);
        uiController.setBoard3DInstalled(false);
        uiController.setBoard3DVersion(uiController.getBoard3DVersion() + 1);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
    }

    private void sync3DCameraForTurn(boolean instant) {
        if (chessBoard3DView == null) return;
        boolean faceWhite;
        if (game.isOnlineMultiplayerMode()) {
            faceWhite = game.isOnlinePlayerWhite();
        } else {
            faceWhite = !game.isPassAndPlayMode()
                    || (settingsManager != null && !settingsManager.isPvp3DAutoRotate())
                    || game.isWhiteTurn();
        }
        int rotMode = (settingsManager != null)
                ? settingsManager.getBoard3DRotationMode()
                : SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE;
        chessBoard3DView.setCameraForTurn(faceWhite, instant, rotMode);
    }

    private void sync3DBoardFromLiveGame() {
        chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
        String lastUci = (lastRec != null && lastRec.playedMoveUci != null) ? lastRec.playedMoveUci : "";
        sync3DBoardFromLiveGameWithMove(lastUci);
    }

    private void sync3DBoardFromLiveGameWithMove(String lastUci) {
        if (chessBoard3DView == null) return;
        chessBoard3DView.setReviewPreviewActive(false);
        boolean wCheck = !game.isFreestyleMode() && game.isKingInCheck(true);
        boolean bCheck = !game.isFreestyleMode() && game.isKingInCheck(false);
        String moveActor = (lastUci != null && !lastUci.isEmpty())
                ? game.resolveMoveActorCode(game.getLastMoveRecord())
                : "";
        chessBoard3DView.syncFromGame(game.toFEN(), lastUci != null ? lastUci : "", wCheck, bCheck, moveActor);
    }

    private void animate3DBoardEngineMove(String uciMove) {
        if (chessBoard3DView == null) return;
        chessBoard3DView.setReviewPreviewActive(false);
        boolean wCheck = !game.isFreestyleMode() && game.isKingInCheck(true);
        boolean bCheck = !game.isFreestyleMode() && game.isKingInCheck(false);
        String moveActor = game.resolveMoveActorCode(game.getLastMoveRecord());
        chessBoard3DView.animateMove(uciMove, game.toFEN(), wCheck, bCheck, moveActor);
    }

    private void sync3DBoardForHistoricalReview(chessGame.MoveAnalysisRecord record, String startBoardSerialized) {
        if (chessBoard3DView == null) return;
        chessGame preview = new chessGame();
        String playedUci = "";
        String moveActor = "";
        if (record != null) {
            preview.deserializeState(record.afterStateSerialized);
            playedUci = record.playedMoveUci != null ? record.playedMoveUci : "";
            moveActor = game.resolveMoveActorCode(record);
        } else if (startBoardSerialized != null && !startBoardSerialized.isEmpty()) {
            preview.deserializeState(startBoardSerialized);
        } else {
            preview.resetBoard();
        }
        chessBoard3DView.setReviewPreviewActive(true);
        boolean wCheck = !preview.isFreestyleMode() && preview.isKingInCheck(true);
        boolean bCheck = !preview.isFreestyleMode() && preview.isKingInCheck(false);
        chessBoard3DView.syncFromGame(preview.toFEN(), playedUci, wCheck, bCheck, moveActor);
    }

    private void previewAnalysisStepOn3DBoard(String stateAfter, String playedUci, String bestUci) {
        if (!game.deserializeState(stateAfter)) {
            return;
        }
        isPlayingGame = true;
        aiRequestId++;
        chessBoardView.setAnalysisMoveHighlight(playedUci, bestUci);
        sync3DBoardFromLiveGameWithMove(playedUci);
        uiController.setGameOverMessage(null);
        uiController.setTurnStatusText("Played: " + playedUci + "  •  ★ Best: " + bestUci);
        uiController.setPlayingGame(true);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        applyGameplayOrientationForBoardMode();
        hideSystemStatusBarForGameplay();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLichessRedirectIfPresent(intent);
        handleRoomDeepLinkIfPresent(intent);
    }

    private void wireLocalAndLichessUiCallbacks() {
        uiController.setOnSaveLocalProfile((name, colorArgb, boardMode) -> {
            settingsManager.playClickSound();
            String savedName = localProfileManager.setDisplayName(name);
            localProfileManager.setAccentColorArgb(colorArgb);
            localProfileManager.setPreferredBoardMode(boardMode);
            settingsManager.setPlayerName(savedName);
            boolean wants3D = LocalProfileManager.BOARD_MODE_3D.equals(LocalProfileManager.normalizeBoardMode(boardMode));
            if (wants3D != uiController.is3DBoardMode() && (!wants3D || Board3DDownloader.isInstalled(this))) {
                handleToggle3DBoard(wants3D);
            }
            refreshLocalProfileAndHistoryUi();
            return Unit.INSTANCE;
        });

        uiController.setOnLaunchLichessLogin(() -> {
            settingsManager.playClickSound();
            uiController.setLichessAuthStatusMessage(null);
            uiController.setLichessAuthBusy(true);
            lichessAuthManager.launchLogin(this, new LichessAuthManager.AuthCallback() {
                @Override
                public void onSuccess(TokenVault.LichessAccountSummary summary) {
                    uiController.setLichessAuthBusy(false);
                }

                @Override
                public void onError(String message) {
                    uiController.setLichessAuthBusy(false);
                    uiController.setLichessAuthStatusMessage(message);
                    uiController.setLichessSearchStatus(message);
                }
            });
            return Unit.INSTANCE;
        });

        uiController.setOnRefreshLichessProfile(() -> {
            settingsManager.playClickSound();
            refreshLichessProfileInternal(true);
            return Unit.INSTANCE;
        });

        uiController.setOnDisconnectLichess(() -> {
            settingsManager.playClickSound();
            uiController.setLichessAuthBusy(true);
            lichessBoardClient.stopAll();
            lichessChallengeManager.stopEventStream();
            lichessChallengeManager.cancelOutgoingStreamOnly();
            LichessChallengeManager.dismissIncomingInviteNotification(this);
            lichessAuthManager.disconnect((revokedRemotely, message) -> {
                uiController.setLichessAuthBusy(false);
                uiController.setLichessLinked(false);
                uiController.setMissingLichessChallengeScope(false);
                uiController.setLichessAccountSummary(null);
                uiController.setLichessAuthStatusMessage(message);
                uiController.setLichessSearching(false);
                uiController.setLichessSearchStatus(null);
                uiController.setLichessFriendsList(new ArrayList<>());
                uiController.setIncomingLichessInvite(null);
                uiController.setWaitingChallengeId(null);
                uiController.setWaitingChallengeOpponent(null);
                uiController.setHostedRoomPayload(null);
                uiController.setOpenChallengeResult(null);
                uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
            });
            return Unit.INSTANCE;
        });

        uiController.setOnStartLichessSearch((timeMin, incSec, rated) -> {
            settingsManager.playClickSound();
            startLichessMatchmaking(timeMin, incSec, rated);
            return Unit.INSTANCE;
        });

        uiController.setOnCancelLichessSearch(() -> {
            lichessBoardClient.cancelSearch();
            uiController.setLichessSearching(false);
            uiController.setLichessSearchStatus(null);
            return Unit.INSTANCE;
        });

        uiController.setOnRefreshLichessFriends(() -> {
            refreshLichessFriendsList();
            return Unit.INSTANCE;
        });

        uiController.setOnFollowLichessFriend(username -> {
            String token = lichessAuthManager.getAccessToken();
            uiController.setLichessFriendsStatusMessage("Following " + username + "...");
            lichessFriendManager.followUser(token, username, (ok, msg) -> {
                uiController.setLichessFriendsStatusMessage(msg);
                if (ok) refreshLichessFriendsList();
            });
            return Unit.INSTANCE;
        });

        uiController.setOnUnfollowLichessFriend(username -> {
            String token = lichessAuthManager.getAccessToken();
            uiController.setLichessFriendsStatusMessage("Updating friends...");
            lichessFriendManager.unfollowUser(token, username, (ok, msg) -> {
                uiController.setLichessFriendsStatusMessage(msg);
                if (ok) refreshLichessFriendsList();
            });
            return Unit.INSTANCE;
        });

        uiController.setOnSendDirectLichessChallenge((targetUser, limitSec, incSec, color, rated) -> {
            sendDirectLichessChallenge(targetUser, limitSec, incSec, color, rated, false);
            return Unit.INSTANCE;
        });

        uiController.setOnCancelWaitingLichessChallenge(() -> {
            String cid = uiController.getWaitingChallengeId();
            uiController.setWaitingChallengeId(null);
            uiController.setWaitingChallengeOpponent(null);
            String token = lichessAuthManager.getAccessToken();
            lichessChallengeManager.cancelChallenge(token, cid, (ok, msg) -> {
                uiController.setLichessFriendsStatusMessage(msg);
                uiController.setRoomStatusMessage(msg);
            });
            return Unit.INSTANCE;
        });

        uiController.setOnAcceptIncomingLichessInvite(() -> {
            LichessChallengeManager.IncomingChallenge ch = uiController.getIncomingLichessInvite();
            if (ch == null) return Unit.INSTANCE;
            uiController.setIncomingLichessInvite(null);
            LichessChallengeManager.dismissIncomingInviteNotification(this);
            String token = lichessAuthManager.getAccessToken();
            lichessChallengeManager.acceptChallenge(token, ch.id, (ok, msg) -> {
                if (!ok) {
                    uiController.setLichessFriendsStatusMessage(msg);
                    uiController.setRoomStatusMessage(msg);
                }
            });
            return Unit.INSTANCE;
        });

        uiController.setOnDeclineIncomingLichessInvite(() -> {
            LichessChallengeManager.IncomingChallenge ch = uiController.getIncomingLichessInvite();
            if (ch == null) return Unit.INSTANCE;
            uiController.setIncomingLichessInvite(null);
            LichessChallengeManager.dismissIncomingInviteNotification(this);
            String token = lichessAuthManager.getAccessToken();
            lichessChallengeManager.declineChallenge(token, ch.id, (ok, msg) -> {});
            return Unit.INSTANCE;
        });

        uiController.setOnCreateHostedRoom((limitSec, incSec, hostColor, rated, autoAccept) -> {
            TokenVault.LichessAccountSummary summary = lichessAuthManager.getCachedSummary();
            String hostUser = summary != null ? summary.username : "";
            if (hostUser.isEmpty()) {
                uiController.setRoomStatusMessage("Sync your Lichess username first.");
                return Unit.INSTANCE;
            }
            try {
                LichessRoomManager.RoomPayload payload = LichessRoomManager.encodeRoomCode(
                        hostUser, limitSec, incSec, hostColor, rated
                );
                uiController.setHostedRoomAutoAccept(autoAccept);
                uiController.setHostedRoomPayload(payload);
                uiController.setRoomStatusMessage(null);
                ensurePersistentLichessEventStream();
            } catch (Exception e) {
                uiController.setRoomStatusMessage("Could not generate room code.");
            }
            return Unit.INSTANCE;
        });

        uiController.setOnHostedRoomAutoAcceptChanged(auto -> {
            uiController.setHostedRoomAutoAccept(auto);
            return Unit.INSTANCE;
        });

        uiController.setOnCloseHostedRoom(() -> {
            uiController.setHostedRoomPayload(null);
            uiController.setRoomStatusMessage(null);
            return Unit.INSTANCE;
        });

        uiController.setOnJoinRoomCode(rawCode -> {
            LichessRoomManager.RoomPayload payload = LichessRoomManager.decodeRoomCode(rawCode);
            if (payload == null) {
                uiController.setRoomStatusMessage("Invalid Chessera Room Code. Check the CH-... code.");
                return Unit.INSTANCE;
            }
            TokenVault.LichessAccountSummary summary = lichessAuthManager.getCachedSummary();
            String myUser = summary != null ? summary.username : "";
            if (!myUser.isEmpty() && payload.hostUsername.equalsIgnoreCase(myUser)) {
                uiController.setRoomStatusMessage("Cannot join your own Room Code.");
                return Unit.INSTANCE;
            }
            uiController.setRoomStatusMessage("Challenging host " + payload.hostUsername + "...");
            String guestColor = LichessRoomManager.invertColorForJoiner(payload.hostColor);
            sendDirectLichessChallenge(
                    payload.hostUsername,
                    payload.clockLimitSeconds,
                    payload.clockIncrementSeconds,
                    guestColor,
                    payload.rated,
                    true
            );
            return Unit.INSTANCE;
        });

        uiController.setOnCreateOpenWebLink((limitSec, incSec) -> {
            String token = lichessAuthManager.getAccessToken();
            uiController.setRoomStatusMessage("Creating open Lichess challenge...");
            ensurePersistentLichessEventStream();
            lichessRoomManager.createOpenChallenge(token, limitSec, incSec, new LichessRoomManager.OpenChallengeCallback() {
                @Override
                public void onCreated(LichessRoomManager.OpenChallengeResult result) {
                    uiController.setOpenChallengeResult(result);
                    uiController.setRoomStatusMessage("Open link ready — share with opponent and tap Join My Seat.");
                }

                @Override
                public void onError(String message) {
                    uiController.setRoomStatusMessage(message);
                }
            });
            return Unit.INSTANCE;
        });

        uiController.setOnClearOpenWebLink(() -> {
            uiController.setOpenChallengeResult(null);
            uiController.setRoomStatusMessage(null);
            return Unit.INSTANCE;
        });

        uiController.setOnOpenExternalWebUrl(url -> {
            ensurePersistentLichessEventStream();
            lichessAuthManager.openExternalWebUrl(this, url);
            return Unit.INSTANCE;
        });

        uiController.setOnLichessResign(() -> {
            if (activeLichessGameId != null && !lichessMatchFinished) {
                settingsManager.playClickSound();
                lichessBoardClient.resignGame(activeLichessGameId, (ok, msg) -> {
                    if (!ok && msg != null && !msg.isEmpty()) {
                        uiController.setLichessNonBlockingNotice(msg);
                    }
                });
            }
            return Unit.INSTANCE;
        });

        uiController.setOnLichessAbort(() -> {
            if (activeLichessGameId != null && !lichessMatchFinished) {
                settingsManager.playClickSound();
                lichessBoardClient.abortGame(activeLichessGameId, (ok, msg) -> {
                    if (!ok && msg != null && !msg.isEmpty()) {
                        uiController.setLichessNonBlockingNotice(msg);
                    }
                });
            }
            return Unit.INSTANCE;
        });

        uiController.setOnLichessDraw(() -> {
            if (activeLichessGameId != null && !lichessMatchFinished) {
                settingsManager.playClickSound();
                lichessBoardClient.offerOrAcceptDraw(activeLichessGameId, (ok, msg) -> {
                    if (ok) {
                        uiController.setLichessNonBlockingNotice(
                                uiController.getLichessOpponentOfferedDraw()
                                        ? "Draw accepted"
                                        : "Draw offer sent to opponent"
                        );
                        uiController.setLichessOpponentOfferedDraw(false);
                    } else if (msg != null && !msg.isEmpty()) {
                        uiController.setLichessNonBlockingNotice(msg);
                    }
                });
            }
            return Unit.INSTANCE;
        });

        uiController.setOnLoadLocalHistoryGame(gameId -> {
            loadLocalHistoryGame(gameId);
            return Unit.INSTANCE;
        });

        uiController.setOnDeleteLocalHistoryGame(gameId -> {
            settingsManager.playClickSound();
            localHistoryDb.deleteGame(gameId);
            refreshLocalProfileAndHistoryUi();
            return Unit.INSTANCE;
        });

        uiController.setOnClearLocalHistory(() -> {
            localHistoryDb.clearAll();
            refreshLocalProfileAndHistoryUi();
            return Unit.INSTANCE;
        });
    }

    private void refreshLocalProfileAndHistoryUi() {
        refreshLocalProfileAndHistoryUi(false);
    }

    private void refreshLocalProfileAndHistoryUi(boolean allowProgressionToast) {
        LocalProfileManager.ProfileSnapshot snapshot = localProfileManager.getSnapshot();
        uiController.setLocalProfileSnapshot(snapshot);
        uiController.setLocalHistoryGames(localHistoryDb.getAllGames());
        syncProgressionState(snapshot, allowProgressionToast);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
    }

    private void syncProgressionState(LocalProfileManager.ProfileSnapshot snapshot, boolean allowToast) {
        if (snapshot == null || settingsManager == null || localProfileManager == null) return;
        PlayerProgressionSnapshot progression = ChesseraProgressionEngine.evaluate(snapshot, settingsManager);
        boolean suppressBanner = (uiController == null) || !allowToast || uiController.isLichessFairPlayLocked();

        for (AchievementMedalProgress medal : progression.getMedals()) {
            if (medal.getUnlocked()) {
                boolean isNewMedal = localProfileManager.markAchievementNotifiedIfNew(medal.getId());
                if (isNewMedal && !suppressBanner && uiController.getActiveAchievementToast() == null) {
                    uiController.setActiveAchievementToast(new AchievementToastBanner(
                            "Medal Unlocked: " + medal.getName(),
                            medal.getTier().getLabel() + " • +" + medal.getXpReward() + " XP",
                            medal.getTier(),
                            medal.getIconKind(),
                            false
                    ));
                }
            }
        }

        boolean leveledUp = localProfileManager.markLevelNotifiedIfHigher(progression.getLevel());
        if (leveledUp && !suppressBanner) {
            uiController.setActiveAchievementToast(new AchievementToastBanner(
                    "Level Up! Level " + progression.getLevel(),
                    progression.getLevelTitle() + " • " + progression.getTotalXp() + " XP",
                    null,
                    null,
                    true
            ));
        }
    }

    private void startActivePlayTimeTicker() {
        mainHandler.removeCallbacks(playTimeTickerRunnable);
        if (!isPlayingGame || !isActivityInForeground || game == null || game.isGameOver()
                || (uiController != null && uiController.isPostGameReviewMode())) {
            lastPlayTimeTickMs = 0L;
            return;
        }
        lastPlayTimeTickMs = android.os.SystemClock.elapsedRealtime();
        mainHandler.postDelayed(playTimeTickerRunnable, PLAY_TIME_TICK_INTERVAL_MS);
    }

    private void flushActivePlayTime(boolean restartClock) {
        if (lastPlayTimeTickMs <= 0L) {
            if (restartClock) {
                lastPlayTimeTickMs = android.os.SystemClock.elapsedRealtime();
            }
            return;
        }
        long nowMs = android.os.SystemClock.elapsedRealtime();
        long elapsedSec = Math.max(0L, (nowMs - lastPlayTimeTickMs) / 1000L);
        if (restartClock) {
            lastPlayTimeTickMs = nowMs - ((nowMs - lastPlayTimeTickMs) % 1000L);
        } else {
            lastPlayTimeTickMs = 0L;
            mainHandler.removeCallbacks(playTimeTickerRunnable);
        }
        if (elapsedSec > 0L) {
            localProfileManager.addPlayTimeSeconds(elapsedSec);
            refreshLocalProfileAndHistoryUi(true);
        }
    }

    private void handleLichessRedirectIfPresent(Intent intent) {
        if (!LichessAuthManager.isLichessRedirectIntent(intent)) {
            return;
        }
        Uri redirectUri = intent.getData();
        intent.setData(null);
        uiController.setLichessAuthBusy(true);
        uiController.setLichessAuthStatusMessage("Completing Lichess sign-in...");
        uiController.setLichessSearchStatus("Completing Lichess sign-in...");

        lichessAuthManager.handleAuthRedirect(redirectUri, new LichessAuthManager.AuthCallback() {
            @Override
            public void onSuccess(TokenVault.LichessAccountSummary summary) {
                uiController.setLichessAuthBusy(false);
                uiController.setLichessLinked(true);
                uiController.setLichessAccountSummary(summary);
                uiController.setMissingLichessChallengeScope(!lichessAuthManager.hasFriendChallengeScope());
                uiController.setLichessAuthStatusMessage("Connected as " + summary.username);
                uiController.setLichessSearchStatus(null);
                ensurePersistentLichessEventStream();
                uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
            }

            @Override
            public void onError(String message) {
                uiController.setLichessAuthBusy(false);
                uiController.setLichessLinked(lichessAuthManager.isLinked());
                uiController.setLichessAuthStatusMessage(message);
                uiController.setLichessSearchStatus(message);
            }
        });
    }

    private void refreshLichessProfileInternal(boolean userInitiated) {
        if (userInitiated) {
            uiController.setLichessAuthBusy(true);
            uiController.setLichessAuthStatusMessage("Refreshing Lichess profile...");
        }
        lichessAuthManager.refreshAccountProfile(new LichessAuthManager.AuthCallback() {
            @Override
            public void onSuccess(TokenVault.LichessAccountSummary summary) {
                uiController.setLichessAuthBusy(false);
                uiController.setLichessLinked(true);
                uiController.setLichessAccountSummary(summary);
                uiController.setMissingLichessChallengeScope(!lichessAuthManager.hasFriendChallengeScope());
                ensurePersistentLichessEventStream();
                if (userInitiated) {
                    uiController.setLichessAuthStatusMessage("Ratings synced from Lichess.");
                }
                uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
            }

            @Override
            public void onError(String message) {
                uiController.setLichessAuthBusy(false);
                boolean stillLinked = lichessAuthManager.isLinked();
                uiController.setLichessLinked(stillLinked);
                if (!stillLinked) {
                    uiController.setLichessAccountSummary(null);
                }
                if (userInitiated || !stillLinked) {
                    uiController.setLichessAuthStatusMessage(message);
                }
            }
        });
    }

    private void handleRoomDeepLinkIfPresent(Intent intent) {
        String roomCode = LichessAuthManager.extractRoomCodeFromIntent(intent);
        if (roomCode == null || roomCode.isEmpty()) return;
        intent.setData(null);
        uiController.setPendingJoinRoomCodeInput(roomCode);
        uiController.setMultiplayerInitialTab(2);
        uiController.setShowOnlineMultiplayerModal(true);
        uiController.setRoomStatusMessage("Loaded Room Code from link. Tap Join Room to challenge host.");
    }

    private void refreshLichessFriendsList() {
        String token = lichessAuthManager.getAccessToken();
        if (token == null || token.trim().isEmpty()) {
            uiController.setLichessFriendsStatusMessage("Connect Lichess first.");
            return;
        }
        uiController.setLoadingLichessFriends(true);
        uiController.setLichessFriendsStatusMessage(null);
        lichessFriendManager.fetchFriendsWithLiveStatus(token, new LichessFriendManager.FriendsCallback() {
            @Override
            public void onLoaded(List<LichessFriendManager.FriendEntry> friends) {
                uiController.setLoadingLichessFriends(false);
                uiController.setLichessFriendsList(friends);
            }

            @Override
            public void onError(String message) {
                uiController.setLoadingLichessFriends(false);
                uiController.setLichessFriendsStatusMessage(message);
            }
        });
    }

    private void sendDirectLichessChallenge(
            String targetUsername,
            int clockLimitSec,
            int clockIncSec,
            String color,
            boolean rated,
            boolean fromRoomJoin
    ) {
        String token = lichessAuthManager.getAccessToken();
        TokenVault.LichessAccountSummary summary = lichessAuthManager.getCachedSummary();
        String selfUser = summary != null ? summary.username : "";
        ensurePersistentLichessEventStream();

        uiController.setWaitingChallengeOpponent(targetUsername);
        uiController.setWaitingChallengeId("");

        lichessChallengeManager.sendDirectChallenge(
                token,
                selfUser,
                targetUsername,
                clockLimitSec,
                clockIncSec,
                color,
                rated,
                new LichessChallengeManager.OutgoingChallengeListener() {
                    @Override
                    public void onChallengeWaiting(String challengeId, String opponentUsername) {
                        uiController.setWaitingChallengeId(challengeId);
                        uiController.setWaitingChallengeOpponent(opponentUsername);
                    }

                    @Override
                    public void onChallengeAcceptedOrStarted() {
                        uiController.setWaitingChallengeId(null);
                        uiController.setWaitingChallengeOpponent(null);
                    }

                    @Override
                    public void onChallengeFailedOrEnded(String message) {
                        uiController.setWaitingChallengeId(null);
                        uiController.setWaitingChallengeOpponent(null);
                        if (fromRoomJoin) {
                            uiController.setRoomStatusMessage(message);
                        } else {
                            uiController.setLichessFriendsStatusMessage(message);
                        }
                    }
                }
        );
    }

    private void ensurePersistentLichessEventStream() {
        String token = lichessAuthManager.getAccessToken();
        if (token == null || token.trim().isEmpty()) return;
        TokenVault.LichessAccountSummary summary = lichessAuthManager.getCachedSummary();
        String selfUser = summary != null ? summary.username : "";

        lichessChallengeManager.startEventStream(token, selfUser, new LichessChallengeManager.EventStreamListener() {
            @Override
            public void onIncomingChallenge(LichessChallengeManager.IncomingChallenge challenge) {
                LichessRoomManager.RoomPayload hosted = uiController.getHostedRoomPayload();
                if (hosted != null
                        && uiController.getHostedRoomAutoAccept()
                        && LichessRoomManager.matchesHostedRoom(hosted, challenge)) {
                    String currentTok = lichessAuthManager.getAccessToken();
                    uiController.setRoomStatusMessage("Friend " + challenge.challengerUsername + " joined — accepting...");
                    lichessChallengeManager.acceptChallenge(currentTok, challenge.id, (ok, msg) -> {
                        if (!ok) uiController.setRoomStatusMessage(msg);
                    });
                    return;
                }

                uiController.setIncomingLichessInvite(challenge);
                if (!isActivityInForeground) {
                    LichessChallengeManager.showIncomingInviteNotification(MainActivity.this, challenge);
                }
            }

            @Override
            public void onChallengeCanceled(String challengeId) {
                LichessChallengeManager.IncomingChallenge current = uiController.getIncomingLichessInvite();
                if (current != null && challengeId.equals(current.id)) {
                    uiController.setIncomingLichessInvite(null);
                    LichessChallengeManager.dismissIncomingInviteNotification(MainActivity.this);
                    uiController.setLichessFriendsStatusMessage("Challenge was canceled.");
                }
                if (challengeId.equals(uiController.getWaitingChallengeId())) {
                    uiController.setWaitingChallengeId(null);
                    uiController.setWaitingChallengeOpponent(null);
                }
            }

            @Override
            public void onChallengeDeclined(String challengeId, String reason) {
                if (challengeId.equals(uiController.getWaitingChallengeId())) {
                    String opp = uiController.getWaitingChallengeOpponent();
                    uiController.setWaitingChallengeId(null);
                    uiController.setWaitingChallengeOpponent(null);
                    String msg = (opp != null ? opp : "Opponent") + " declined (" + reason + ").";
                    uiController.setLichessFriendsStatusMessage(msg);
                    uiController.setRoomStatusMessage(msg);
                }
            }

            @Override
            public void onGameStart(String gameId) {
                handleUnifiedLichessGameStart(gameId);
            }

            @Override
            public void onStreamStatusNotice(String notice) {
                uiController.setLichessSearchStatus(notice);
                if (isPlayingGame && game.isOnlineMultiplayerMode()) {
                    uiController.setLichessNonBlockingNotice(notice);
                }
            }

            @Override
            public void onAuthExpired() {
                uiController.setLichessLinked(false);
                uiController.setLichessAccountSummary(null);
                uiController.setLichessAuthStatusMessage("Lichess token expired. Please reconnect.");
            }
        });
    }

    private void handleUnifiedLichessGameStart(String gameId) {
        if (gameId == null || gameId.trim().isEmpty()) return;
        if (gameId.equals(activeLichessGameId) && isPlayingGame && !lichessMatchFinished) {
            return;
        }
        String token = lichessAuthManager.getAccessToken();
        if (token == null || token.trim().isEmpty()) return;
        TokenVault.LichessAccountSummary summary = lichessAuthManager.getCachedSummary();
        String signedInUser = summary != null ? summary.username : "";

        lichessBoardClient.cancelSearch();
        lichessChallengeManager.cancelOutgoingStreamOnly();
        LichessChallengeManager.dismissIncomingInviteNotification(this);

        uiController.setLichessSearching(false);
        uiController.setLichessSearchStatus(null);
        uiController.setShowOnlineMultiplayerModal(false);
        uiController.setChallengeSetupTargetUsername(null);
        uiController.setWaitingChallengeId(null);
        uiController.setWaitingChallengeOpponent(null);
        uiController.setIncomingLichessInvite(null);
        uiController.setHostedRoomPayload(null);
        uiController.setOpenChallengeResult(null);

        lichessBoardClient.openGameStream(token, signedInUser, gameId, createLichessMatchListener());
    }

    private LichessBoardClient.MatchListener createLichessMatchListener() {
        return new LichessBoardClient.MatchListener() {
            @Override
            public void onSearchStatusChanged(String statusMessage) {
                uiController.setLichessSearching(true);
                uiController.setLichessSearchStatus(statusMessage);
            }

            @Override
            public void onSearchCanceledOrFailed(String reason, boolean rateLimited) {
                uiController.setLichessSearching(false);
                uiController.setLichessSearchStatus(reason);
            }

            @Override
            public void onGameStarted(
                    LichessBoardClient.GameMetadata metadata,
                    LichessBoardClient.GameStateUpdate initialState
            ) {
                startLichessLiveGame(metadata, initialState);
            }

            @Override
            public void onGameStateUpdated(LichessBoardClient.GameStateUpdate update) {
                handleLichessGameStateUpdate(update);
            }

            @Override
            public void onNonBlockingNotice(String message) {
                uiController.setLichessNonBlockingNotice(message);
            }

            @Override
            public void onGameStreamClosed(String reason) {
                if (isPlayingGame && game.isOnlineMultiplayerMode() && !lichessMatchFinished) {
                    uiController.setLichessNonBlockingNotice(reason);
                }
            }
        };
    }

    private void startLichessMatchmaking(int timeMinutes, int incrementSeconds, boolean rated) {
        String token = lichessAuthManager.getAccessToken();
        if (token == null || token.trim().isEmpty()) {
            uiController.setLichessLinked(false);
            uiController.setLichessSearching(false);
            uiController.setLichessSearchStatus("Please login with Lichess first.");
            return;
        }
        ensurePersistentLichessEventStream();

        uiController.setLichessSearching(true);
        uiController.setLichessSearchStatus(
                "Searching " + Math.max(10, timeMinutes) + "+" + Math.max(0, incrementSeconds)
                        + (rated ? " Rated" : " Casual") + " pool on Lichess..."
        );

        lichessBoardClient.startPoolSeekOnly(
                token,
                timeMinutes,
                incrementSeconds,
                rated,
                createLichessMatchListener()
        );
    }

    private void startLichessLiveGame(
            LichessBoardClient.GameMetadata metadata,
            LichessBoardClient.GameStateUpdate initialState
    ) {
        settingsManager.playClickSound();
        isPlayingGame = true;
        usedUndoInCurrentMatch = false;
        aiRequestId++;
        cancelSequentialStockfishAnalysis();
        if (chessEngine != null && stockfishReady) {
            chessEngine.sendCommand("stop");
        }

        activeLichessGameId = metadata.gameId;
        activeLichessWhiteName = metadata.whiteName;
        activeLichessBlackName = metadata.blackName;
        lichessMatchFinished = false;

        game.setGameMode("online_multiplayer");
        game.setOnlineRoomCode(metadata.gameId);
        game.setOnlinePlayerWhite(metadata.localPlaysWhite);
        game.setOnlineOpponentName(metadata.opponentName);
        game.resetBoard();
        if (initialState != null && initialState.newMovesUci != null) {
            for (String uci : initialState.newMovesUci) {
                game.makeMove(uci);
            }
        }

        // Lichess Fair-Play Safeguard: lock hints, Stockfish evaluations, and Undo while active
        uiController.setLichessFairPlayLocked(!initialState.isTerminal);
        uiController.setLichessSearching(false);
        uiController.setLichessSearchStatus(null);
        uiController.setShowOnlineMultiplayerModal(false);
        uiController.setLichessOpponentRating(metadata.opponentRating);
        uiController.setLichessMatchSpeed(metadata.speed);
        uiController.setLichessMatchRated(metadata.rated);
        uiController.setLichessWhiteTimeMs(initialState != null ? initialState.whiteTimeMs : 0L);
        uiController.setLichessBlackTimeMs(initialState != null ? initialState.blackTimeMs : 0L);
        uiController.setLichessOpponentOfferedDraw(false);
        uiController.setLichessNonBlockingNotice(null);

        chessBoardView.setPostGameReviewArrowsEnabled(false);
        chessBoardView.refreshBoard();
        sync3DCameraForTurn(true);
        sync3DBoardFromLiveGame();
        if (chessBoard3DView != null) {
            chessBoard3DView.resetCamera();
        }

        uiController.setPostGameReviewMode(false);
        uiController.setGameOverMessage(null);
        uiController.setUnlockNoticeMessage(null);
        uiController.setHasUsedUndoInCurrentMatch(false);
        uiController.setPendingPromotion(null);
        uiController.setHasCompletedGameAnalysis(false);
        uiController.setTurnStatusText(chessBoardView.buildStatusText());
        uiController.bumpBoardMoveVersion();
        syncReviewUiWithGame(true);
        uiController.setPlayingGame(true);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        applyGameplayOrientationForBoardMode();
        hideSystemStatusBarForGameplay();
        startActivePlayTimeTicker();

        if (initialState != null && initialState.isTerminal) {
            finishLichessMatch(initialState.status, initialState.winner);
        }
    }

    private void handleLichessGameStateUpdate(LichessBoardClient.GameStateUpdate update) {
        if (!isPlayingGame || !game.isOnlineMultiplayerMode() || update == null) {
            return;
        }
        uiController.setLichessWhiteTimeMs(update.whiteTimeMs);
        uiController.setLichessBlackTimeMs(update.blackTimeMs);

        boolean opponentOffered = game.isOnlinePlayerWhite() ? update.blackOfferedDraw : update.whiteOfferedDraw;
        uiController.setLichessOpponentOfferedDraw(opponentOffered);
        if (opponentOffered && !update.isTerminal) {
            uiController.setLichessNonBlockingNotice("Opponent offered a draw");
        }

        if (update.newMovesUci != null && !update.newMovesUci.isEmpty()) {
            for (String uci : update.newMovesUci) {
                if (uci != null && uci.length() >= 4) {
                    chessBoardView.playEngineMove(uci);
                    animate3DBoardEngineMove(uci);
                }
            }
            uiController.setTurnStatusText(chessBoardView.buildStatusText());
            uiController.bumpBoardMoveVersion();
            uiController.setHasCompletedGameAnalysis(false);
            syncReviewUiWithGame(true);
        }

        if (update.isTerminal && !lichessMatchFinished) {
            finishLichessMatch(update.status, update.winner);
        }
    }

    private void finishLichessMatch(String status, String winner) {
        if (lichessMatchFinished) return;
        lichessMatchFinished = true;
        uiController.setLichessFairPlayLocked(false);
        uiController.setLichessOpponentOfferedDraw(false);
        uiController.setLichessNonBlockingNotice(null);

        String pgnResult = LichessBoardClient.mapLichessOutcomeToResult(status, winner);
        String description = LichessBoardClient.describeLichessStatus(status, winner);
        if (!game.isGameOver()) {
            game.setGameOver(true);
        }

        localProfileManager.recordOutcome(
                LocalProfileManager.MODE_LICHESS,
                pgnResult,
                game.isOnlinePlayerWhite()
        );
        localHistoryDb.insertGame(
                activeLichessWhiteName,
                activeLichessBlackName,
                LocalProfileManager.MODE_LICHESS,
                pgnResult,
                extractUciMovesFromGame(game),
                game.toFEN(),
                System.currentTimeMillis()
        );
        boolean isDraw = "1/2-1/2".equals(pgnResult);
        boolean whiteWon = "1-0".equals(pgnResult);
        settingsManager.recordGameOutcome(whiteWon, isDraw);
        localProfileManager.recordBestWinStreak(settingsManager.getWinStreak());
        flushActivePlayTime(false);
        settingsManager.recordMatchToHistory(game, description);
        refreshLocalProfileAndHistoryUi(true);

        uiController.setTurnStatusText(description);
        mainHandler.postDelayed(() -> uiController.setGameOverMessage(description), 350);
    }

    private void loadLocalHistoryGame(long recordId) {
        LocalHistoryDb.GameRecord rec = localHistoryDb.getGameById(recordId);
        if (rec == null) return;
        settingsManager.playClickSound();
        isPlayingGame = true;
        aiRequestId++;
        cancelSequentialStockfishAnalysis();
        lichessBoardClient.stopAll();
        activeLichessGameId = null;
        lichessMatchFinished = false;
        uiController.setLichessFairPlayLocked(false);

        String replayMode = LocalProfileManager.MODE_FREESTYLE.equals(rec.mode)
                ? "freestyle"
                : "pass_and_play";
        game.setGameMode(replayMode);
        game.resetBoard();
        for (String uci : rec.getMoveList()) {
            game.makeMove(uci);
        }

        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        reviewCursorPly = logs.isEmpty() ? -2 : (logs.size() - 1);
        chessBoardView.setPostGameReviewArrowsEnabled(true);
        chessBoardView.refreshBoard();
        sync3DCameraForTurn(true);
        sync3DBoardFromLiveGame();

        uiController.setPostGameReviewMode(true);
        uiController.setGameOverMessage(null);
        uiController.setPendingPromotion(null);
        uiController.setHasCompletedGameAnalysis(false);
        uiController.setTurnStatusText(rec.whiteName + " vs " + rec.blackName + " (" + rec.result + ")");
        syncReviewUiWithGame(false);
        uiController.setPlayingGame(true);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        applyGameplayOrientationForBoardMode();
        hideSystemStatusBarForGameplay();
    }

    private String extractUciMovesFromGame(chessGame targetGame) {
        List<chessGame.MoveAnalysisRecord> logs = targetGame.getMoveAnalysisLog();
        if (logs == null || logs.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (chessGame.MoveAnalysisRecord rec : logs) {
            if (rec != null && rec.playedMoveUci != null && !rec.playedMoveUci.trim().isEmpty()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(rec.playedMoveUci.trim());
            }
        }
        return sb.toString();
    }

    private int preferredBaseOrientation() {
        Configuration cfg = getResources().getConfiguration();
        if (cfg != null && cfg.smallestScreenWidthDp >= 600) {
            return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
        }
        return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
    }

    private void applyGameplayOrientationForBoardMode() {
        if (uiController != null && uiController.is3DBoardMode() && Board3DDownloader.isInstalled(this)) {
            if (chessBoard3DView != null) {
                chessBoard3DView.ensureSceneLoaded();
            }
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } else {
            if (uiController != null && uiController.is3DBoardMode()) {
                uiController.set3DBoardMode(false);
            }
            setRequestedOrientation(preferredBaseOrientation());
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (isPlayingGame) {
            hideSystemStatusBarForGameplay();
        }
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        fallbackAiExecutor.shutdownNow();
        if (lichessBoardClient != null) {
            lichessBoardClient.stopAll();
        }
        if (lichessChallengeManager != null) {
            lichessChallengeManager.stopEventStream();
            lichessChallengeManager.cancelOutgoingStreamOnly();
        }
        if (chessEngine != null) {
            chessEngine.destroy();
            chessEngine = null;
        }
        if (chessBoard3DView != null) {
            chessBoard3DView.destroyWebView();
        }
        if (settingsManager != null) {
            settingsManager.release();
        }
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        isActivityInForeground = false;
        flushActivePlayTime(false);
        super.onPause();
        if (isPlayingGame && settingsManager.isAutoSaveEnabled() && !game.isGameOver()) {
            settingsManager.saveGame(game);
        }
    }

    @Override
    protected void onResume() {
        isActivityInForeground = true;
        super.onResume();
        LichessChallengeManager.dismissIncomingInviteNotification(this);
        if (uiController != null && !LichessAuthManager.isLichessRedirectIntent(getIntent())) {
            uiController.setLichessAuthBusy(false);
        }
        if (isPlayingGame) {
            hideSystemStatusBarForGameplay();
            startActivePlayTimeTicker();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && isPlayingGame) {
            hideSystemStatusBarForGameplay();
        }
    }

    // =========================================================================
    // FULLSCREEN / REMOVE STATUS BAR WHEN PLAYING & EDGE-TO-EDGE ON HOME
    // =========================================================================

    private void hideSystemStatusBarForGameplay() {
        Window window = getWindow();
        if (window == null) return;

        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(lp);
        }

        WindowCompat.setDecorFitsSystemWindows(window, false);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller != null) {
            controller.hide(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.navigationBars());
            controller.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            );
        }

        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
    }

    private void showSystemStatusBarForHome() {
        Window window = getWindow();
        if (window == null) return;

        boolean useLightSystemBars = settingsManager != null
                && settingsManager.isLowProcessorAmoledMode()
                && settingsManager.isNothingLightMode();

        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        WindowCompat.setDecorFitsSystemWindows(window, false);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller != null) {
            controller.show(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.navigationBars());
            controller.setAppearanceLightStatusBars(useLightSystemBars);
            controller.setAppearanceLightNavigationBars(useLightSystemBars);
        }
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
    }

    private void updateHomeSystemBarAppearance(boolean lightBackground) {
        if (isPlayingGame) return;
        Window window = getWindow();
        if (window == null) return;
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(lightBackground);
            controller.setAppearanceLightNavigationBars(lightBackground);
        }
    }

    // =========================================================================
    // SCREEN & GAMEPLAY ACTIONS
    // =========================================================================

    private void showHomeScreen() {
        isPlayingGame = false;
        flushActivePlayTime(false);
        aiRequestId++;
        if (lichessBoardClient != null) {
            lichessBoardClient.stopGameStreamOnly();
        }
        activeLichessGameId = null;
        lichessMatchFinished = false;
        uiController.setLichessFairPlayLocked(false);
        uiController.setLichessNonBlockingNotice(null);
        uiController.setLichessOpponentOfferedDraw(false);
        cancelSequentialStockfishAnalysis();
        settingsManager.consumeTemporaryLevelUnlock();
        chessBoardView.setPostGameReviewArrowsEnabled(false);
        uiController.setPostGameReviewMode(false);
        uiController.setPlayingGame(false);
        uiController.setShowBoard3DDownloadSheet(false);
        uiController.setGameOverMessage(null);
        uiController.setPendingPromotion(null);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        setRequestedOrientation(preferredBaseOrientation());
        showSystemStatusBarForHome();
    }

    private void startGameWithMode(String mode) {
        settingsManager.playClickSound();
        isPlayingGame = true;
        usedUndoInCurrentMatch = false;
        aiRequestId++;
        cancelSequentialStockfishAnalysis();

        game.setGameMode(mode);
        game.resetBoard();
        chessBoardView.setPostGameReviewArrowsEnabled(false);
        chessBoardView.refreshBoard();
        sync3DCameraForTurn(true);
        sync3DBoardFromLiveGame();
        if (chessBoard3DView != null) {
            chessBoard3DView.resetCamera();
        }
        if (chessEngine != null) {
            chessEngine.sendCommand("ucinewgame");
            chessEngine.sendCommand("setoption name MultiPV value 1");
            chessEngine.sendCommand("setoption name Skill Level value " + settingsManager.getStockfishSkillLevel());
        }

        settingsManager.setSavedGameUsedUndo(false);
        if (settingsManager.isAutoSaveEnabled()) {
            settingsManager.saveGame(game);
        }

        uiController.setPostGameReviewMode(false);
        uiController.setGameOverMessage(null);
        uiController.setUnlockNoticeMessage(null);
        uiController.setHasUsedUndoInCurrentMatch(false);
        uiController.setPendingPromotion(null);
        uiController.setHasCompletedGameAnalysis(false);
        uiController.setTurnStatusText(chessBoardView.buildStatusText());
        uiController.bumpBoardMoveVersion();
        syncReviewUiWithGame(true);
        uiController.setPlayingGame(true);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        applyGameplayOrientationForBoardMode();
        hideSystemStatusBarForGameplay();
        startActivePlayTimeTicker();
    }

    private void resumeSavedMatch() {
        if (!settingsManager.loadSavedGame(game)) {
            return;
        }
        usedUndoInCurrentMatch = settingsManager.getSavedGameUsedUndo();
        uiController.setHasUsedUndoInCurrentMatch(usedUndoInCurrentMatch);
        uiController.setUnlockNoticeMessage(null);
        launchLoadedGameSession();
    }

    private void loadHistoryMatch(String serializedState) {
        if (serializedState == null || serializedState.isEmpty()) {
            resumeSavedMatch();
            return;
        }
        if (!game.deserializeState(serializedState)) {
            return;
        }
        usedUndoInCurrentMatch = true;
        uiController.setHasUsedUndoInCurrentMatch(true);
        uiController.setUnlockNoticeMessage(null);
        launchLoadedGameSession();
    }

    private void launchLoadedGameSession() {
        settingsManager.playClickSound();
        isPlayingGame = true;
        aiRequestId++;
        cancelSequentialStockfishAnalysis();

        chessBoardView.setPostGameReviewArrowsEnabled(false);
        chessBoardView.refreshBoard();
        sync3DCameraForTurn(true);
        sync3DBoardFromLiveGame();
        if (chessEngine != null) {
            chessEngine.sendCommand("setoption name MultiPV value 1");
            chessEngine.sendCommand("setoption name Skill Level value " + settingsManager.getStockfishSkillLevel());
        }

        uiController.setPostGameReviewMode(false);
        uiController.setGameOverMessage(null);
        uiController.setPendingPromotion(null);
        uiController.setHasCompletedGameAnalysis(false);
        uiController.setTurnStatusText(chessBoardView.buildStatusText());
        uiController.bumpBoardMoveVersion();
        syncReviewUiWithGame(true);
        uiController.setPlayingGame(true);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        applyGameplayOrientationForBoardMode();
        hideSystemStatusBarForGameplay();
        startActivePlayTimeTicker();

        if (!game.isGameOver() && !game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isWhiteTurn()) {
            triggerAiMove(game.toFEN());
        }
    }

    private void handleUndoMove() {
        if (reviewCursorPly != -2 && !uiController.isPostGameReviewMode()) {
            return;
        }
        if (game.isOnlineMultiplayerMode() || uiController.isLichessFairPlayLocked()) {
            settingsManager.playClickSound();
            uiController.setTurnStatusText("Undo disabled during Lichess game");
            mainHandler.postDelayed(() -> uiController.setTurnStatusText(chessBoardView.buildStatusText()), 1400);
            return;
        }
        settingsManager.playClickSound();
        aiRequestId++;
        cancelSequentialStockfishAnalysis();
        boolean vsAi = !game.isFreestyleMode() && !game.isPassAndPlayMode();
        if (game.undoLastTurn(vsAi)) {
            if (vsAi) {
                usedUndoInCurrentMatch = true;
                uiController.setHasUsedUndoInCurrentMatch(true);
                settingsManager.setSavedGameUsedUndo(true);
            }
            chessBoardView.refreshBoard();
            sync3DBoardFromLiveGame();
            sync3DCameraForTurn(false);
            uiController.setHasCompletedGameAnalysis(false);
            uiController.setTurnStatusText(chessBoardView.buildStatusText());
            uiController.bumpBoardMoveVersion();
            syncReviewUiWithGame(true);
            if (settingsManager.isAutoSaveEnabled()) {
                settingsManager.saveGame(game);
            }
        }
    }

    private void handleSaveMatch() {
        settingsManager.playClickSound();
        settingsManager.saveGame(game);
        settingsManager.recordMatchToHistory(game, "Saved Snapshot");
        uiController.setTurnStatusText("Saved Match ✓");
        mainHandler.postDelayed(() -> uiController.setTurnStatusText(chessBoardView.buildStatusText()), 1300);
    }

    private void handleNewGame() {
        settingsManager.playClickSound();
        usedUndoInCurrentMatch = false;
        aiRequestId++;
        cancelSequentialStockfishAnalysis();
        settingsManager.consumeTemporaryLevelUnlock();
        game.resetBoard();
        chessBoardView.setPostGameReviewArrowsEnabled(false);
        chessBoardView.refreshBoard();
        sync3DCameraForTurn(true);
        sync3DBoardFromLiveGame();
        if (chessBoard3DView != null) {
            chessBoard3DView.resetCamera();
        }
        if (chessEngine != null) {
            chessEngine.sendCommand("ucinewgame");
            chessEngine.sendCommand("setoption name MultiPV value 1");
            chessEngine.sendCommand("setoption name Skill Level value " + settingsManager.getStockfishSkillLevel());
        }
        settingsManager.setSavedGameUsedUndo(false);
        uiController.setPostGameReviewMode(false);
        uiController.setGameOverMessage(null);
        uiController.setUnlockNoticeMessage(null);
        uiController.setHasUsedUndoInCurrentMatch(false);
        uiController.setPendingPromotion(null);
        uiController.setHasCompletedGameAnalysis(false);
        uiController.setTurnStatusText(chessBoardView.buildStatusText());
        uiController.bumpBoardMoveVersion();
        syncReviewUiWithGame(true);
        if (settingsManager.isAutoSaveEnabled()) {
            settingsManager.saveGame(game);
        }
        startActivePlayTimeTicker();
        hideSystemStatusBarForGameplay();
    }

    private void switchLiveModeFromFreestyle(String targetMode) {
        usedUndoInCurrentMatch = true;
        uiController.setHasUsedUndoInCurrentMatch(true);
        settingsManager.setSavedGameUsedUndo(true);
        game.setGameMode(targetMode);
        chessBoardView.clearSelection();
        sync3DBoardFromLiveGame();
        sync3DCameraForTurn(false);
        uiController.setTurnStatusText(chessBoardView.buildStatusText());
        syncReviewUiWithGame(true);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        if (settingsManager.isAutoSaveEnabled()) {
            settingsManager.saveGame(game);
        }
        startActivePlayTimeTicker();
        hideSystemStatusBarForGameplay();

        if ("standard".equals(targetMode) && !game.isWhiteTurn() && !game.isGameOver()) {
            triggerAiMove(game.toFEN());
        }
    }

    // =========================================================================
    // MOVE-BY-MOVE REVIEW NAVIGATION & EVALUATION BAR SYNC
    // =========================================================================

    private void handleReviewFirst() {
        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        if (logs.isEmpty()) return;
        settingsManager.playClickSound();
        reviewCursorPly = -1;
        chessBoardView.showHistoricalReviewPosition(null, logs.get(0).beforeStateSerialized);
        sync3DBoardForHistoricalReview(null, logs.get(0).beforeStateSerialized);
        syncReviewUiWithGame(false);
    }

    private void handleReviewPrev() {
        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        if (logs.isEmpty()) return;
        settingsManager.playClickSound();
        int currentEffective = (reviewCursorPly == -2) ? (logs.size() - 1) : reviewCursorPly;
        if (currentEffective <= 0) {
            reviewCursorPly = -1;
            chessBoardView.showHistoricalReviewPosition(null, logs.get(0).beforeStateSerialized);
            sync3DBoardForHistoricalReview(null, logs.get(0).beforeStateSerialized);
        } else {
            reviewCursorPly = currentEffective - 1;
            chessBoardView.showHistoricalReviewPosition(logs.get(reviewCursorPly), logs.get(0).beforeStateSerialized);
            sync3DBoardForHistoricalReview(logs.get(reviewCursorPly), logs.get(0).beforeStateSerialized);
        }
        syncReviewUiWithGame(false);
    }

    private void handleReviewNext() {
        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        if (logs.isEmpty()) return;
        settingsManager.playClickSound();
        if (reviewCursorPly == -2) return;

        int nextPly = reviewCursorPly + 1;
        if (nextPly >= logs.size() - 1) {
            reviewCursorPly = -2;
            chessBoardView.exitHistoricalReviewToLive();
            sync3DBoardFromLiveGame();
        } else {
            reviewCursorPly = nextPly;
            chessBoardView.showHistoricalReviewPosition(logs.get(reviewCursorPly), logs.get(0).beforeStateSerialized);
            sync3DBoardForHistoricalReview(logs.get(reviewCursorPly), logs.get(0).beforeStateSerialized);
        }
        syncReviewUiWithGame(false);
    }

    private void handleReviewLive() {
        settingsManager.playClickSound();
        reviewCursorPly = -2;
        chessBoardView.exitHistoricalReviewToLive();
        sync3DBoardFromLiveGame();
        syncReviewUiWithGame(false);
    }

    private void handleSelectReviewPly(int plyIndex) {
        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        if (logs.isEmpty() || plyIndex < 0 || plyIndex >= logs.size()) return;
        settingsManager.playClickSound();
        if (plyIndex == logs.size() - 1) {
            reviewCursorPly = -2;
            chessBoardView.exitHistoricalReviewToLive();
            sync3DBoardFromLiveGame();
        } else {
            reviewCursorPly = plyIndex;
            chessBoardView.showHistoricalReviewPosition(logs.get(plyIndex), logs.get(0).beforeStateSerialized);
            sync3DBoardForHistoricalReview(logs.get(plyIndex), logs.get(0).beforeStateSerialized);
        }
        syncReviewUiWithGame(false);
    }

    private void syncReviewUiWithGame(boolean jumpToLatestLive) {
        List<chessGame.MoveAnalysisRecord> logs = new ArrayList<>(game.getMoveAnalysisLog());
        if (jumpToLatestLive) {
            reviewCursorPly = -2;
            chessBoardView.exitHistoricalReviewToLive();
        }

        uiController.setReviewMoveRecords(logs);
        uiController.bumpBoardMoveVersion();

        if (logs.isEmpty()) {
            uiController.setCurrentReviewPlyIndex(-1);
            uiController.setViewingStartOfGame(true);
            uiController.setInHistoricalReview(false);
            uiController.setEvalScoreText("0.0");
            uiController.setEvalWhiteFraction(0.50f);
            uiController.setActiveMoveSummary("Starting Position");
            uiController.setActiveMoveBadgeSymbol("");
            uiController.setActiveMoveBadgeColorHex("#81B64C");
            uiController.setLastMoveActorTag("");
            uiController.setLastMoveDisplayText("");
            return;
        }

        if (reviewCursorPly == -1) {
            uiController.setCurrentReviewPlyIndex(-1);
            uiController.setViewingStartOfGame(true);
            uiController.setInHistoricalReview(true);
            uiController.setEvalScoreText("0.0");
            uiController.setEvalWhiteFraction(0.50f);
            uiController.setActiveMoveSummary("Start of Game (|<)");
            uiController.setActiveMoveBadgeSymbol("");
            uiController.setActiveMoveBadgeColorHex("#81B64C");
            uiController.setLastMoveActorTag("");
            uiController.setLastMoveDisplayText("");
            return;
        }

        int activeIdx = (reviewCursorPly == -2)
                ? (logs.size() - 1)
                : Math.max(0, Math.min(reviewCursorPly, logs.size() - 1));
        boolean inHistorical = (reviewCursorPly != -2);

        chessGame.MoveAnalysisRecord activeRec = logs.get(activeIdx);
        uiController.setCurrentReviewPlyIndex(activeIdx);
        uiController.setViewingStartOfGame(false);
        uiController.setInHistoricalReview(inHistorical);

        uiController.setEvalScoreText(activeRec.getFormattedEvalText());
        uiController.setEvalWhiteFraction(computeEvalBarWhiteFraction(activeRec.evalAfter, activeRec.mateAfter));

        String movePrefix = activeRec.isWhiteMove
                ? (activeRec.moveNumber + ". ")
                : (activeRec.moveNumber + "... ");
        String san = (activeRec.sanNotation != null && !activeRec.sanNotation.isEmpty())
                ? activeRec.sanNotation
                : activeRec.playedMoveUci;
        uiController.setLastMoveActorTag(game.resolveMoveActorCode(activeRec));
        uiController.setLastMoveDisplayText(movePrefix + san);

        boolean exposeAnalysisDetails = uiController.isPostGameReviewMode() && !uiController.isLichessFairPlayLocked();
        String summary = movePrefix + san;
        if (exposeAnalysisDetails) {
            summary += " • " + activeRec.classification;
            if (activeRec.shouldShowBestMoveArrow() && activeRec.bestMoveUci != null && !activeRec.bestMoveUci.isEmpty()) {
                summary += " (Best: " + activeRec.bestMoveUci + ")";
            }
        }
        uiController.setActiveMoveSummary(summary);
        uiController.setActiveMoveBadgeSymbol(activeRec.badgeSymbol != null ? activeRec.badgeSymbol : "");
        uiController.setActiveMoveBadgeColorHex(activeRec.badgeColorHex != null ? activeRec.badgeColorHex : "#81B64C");
    }

    private void handleResumeFromReviewPly() {
        if (reviewCursorPly == -2 || game.isOnlineMultiplayerMode()) return;
        settingsManager.playClickSound();
        aiRequestId++;
        cancelSequentialStockfishAnalysis();

        if (game.resumeFromHistoricalPly(reviewCursorPly)) {
            reviewCursorPly = -2;
            chessBoardView.setPostGameReviewArrowsEnabled(false);
            chessBoardView.exitHistoricalReviewToLive();
            sync3DBoardFromLiveGame();
            sync3DCameraForTurn(false);
            uiController.setPostGameReviewMode(false);
            uiController.setHasCompletedGameAnalysis(false);
            uiController.setTurnStatusText(chessBoardView.buildStatusText());
            uiController.bumpBoardMoveVersion();
            syncReviewUiWithGame(true);

            if (settingsManager.isAutoSaveEnabled() && !game.isGameOver()) {
                settingsManager.saveGame(game);
            }
            if (!game.isGameOver() && !game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isWhiteTurn()) {
                triggerAiMove(game.toFEN());
            }
        }
    }

    private void handleOpenPreviousGameReviewOnBoard() {
        List<chessGame.MoveAnalysisRecord> prevRecords = settingsManager.getLastGameAnalysisRecords();
        if (prevRecords == null || prevRecords.isEmpty()) return;

        settingsManager.playClickSound();
        aiRequestId++;
        cancelSequentialStockfishAnalysis();

        chessGame.MoveAnalysisRecord lastRec = prevRecords.get(prevRecords.size() - 1);
        if (!game.deserializeState(lastRec.afterStateSerialized)) {
            return;
        }
        game.replaceMoveAnalysisLog(prevRecords);
        isPlayingGame = true;
        reviewCursorPly = prevRecords.size() - 1;
        chessBoardView.setPostGameReviewArrowsEnabled(true);
        chessBoardView.showHistoricalReviewPosition(lastRec, prevRecords.get(0).beforeStateSerialized);
        sync3DBoardForHistoricalReview(lastRec, prevRecords.get(0).beforeStateSerialized);

        uiController.setPostGameReviewMode(true);
        uiController.setGameOverMessage(null);
        uiController.setPendingPromotion(null);
        uiController.setHasCompletedGameAnalysis(false);
        uiController.setTurnStatusText("Previous Game Review");
        syncReviewUiWithGame(false);
        uiController.setPlayingGame(true);
        uiController.setRefreshTrigger(uiController.getRefreshTrigger() + 1);
        applyGameplayOrientationForBoardMode();
        hideSystemStatusBarForGameplay();

        // Kick off sequential Stockfish depth-10 pass across the previous game's moves
        startSequentialStockfishGameAnalysis();
    }

    private float computeEvalBarWhiteFraction(int whiteCp, int whiteMate) {
        if (whiteMate != 0) {
            return whiteMate > 0 ? 0.95f : 0.05f;
        }
        if (whiteCp >= chessGame.MATE_CP_BASE) return 0.95f;
        if (whiteCp <= -chessGame.MATE_CP_BASE) return 0.05f;
        // Smooth sigmoid curve mapping centipawns (-800..+800) to (0.06..0.94)
        double scaled = whiteCp / 260.0;
        double tanh = Math.tanh(scaled);
        float fraction = (float) (0.5 + 0.44 * tanh);
        return Math.max(0.06f, Math.min(0.94f, fraction));
    }

    // =========================================================================
    // SEQUENTIAL BACKGROUND STOCKFISH GAME ANALYSIS PASS (MultiPV 2, go depth 10)
    // Evaluates all N+1 positions (pos[0]..pos[N]) so every move gets exact
    // before & after Stockfish evaluations, bestmove, and PV1-vs-PV2 spread.
    // =========================================================================

    private void cancelSequentialStockfishAnalysis() {
        boolean wasRunning = isRunningBatchAnalysis;
        isRunningBatchAnalysis = false;
        batchAnalysisTicket++;
        uiController.setAnalyzingGame(false);
        uiController.setAnalysisProgressText("");
        if (wasRunning && chessEngine != null) {
            chessEngine.sendCommand("stop");
            chessEngine.sendCommand("setoption name MultiPV value 1");
            chessEngine.sendCommand("setoption name Skill Level value " + settingsManager.getStockfishSkillLevel());
        }
    }

    private void startSequentialStockfishGameAnalysis() {
        if (uiController.isLichessFairPlayLocked()) {
            uiController.setLichessNonBlockingNotice("Fair Play: Analysis unlocks after the Lichess game ends.");
            return;
        }
        settingsManager.playClickSound();
        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        if (logs.isEmpty()) {
            uiController.setTurnStatusText("Play moves first to run Stockfish analysis");
            mainHandler.postDelayed(() -> uiController.setTurnStatusText(chessBoardView.buildStatusText()), 1400);
            return;
        }
        if (isRunningBatchAnalysis) {
            return;
        }

        uiController.setPostGameReviewMode(true);
        chessBoardView.setPostGameReviewArrowsEnabled(true);
        syncReviewUiWithGame(false);

        int totalPositions = logs.size() + 1;
        batchPosWhiteCp = new int[totalPositions];
        batchPosWhiteMate = new int[totalPositions];
        batchPosPv2WhiteCp = new int[totalPositions];
        batchPosPv2WhiteMate = new int[totalPositions];
        batchPosHasPv2 = new boolean[totalPositions];
        batchPosBestUci = new String[totalPositions];

        isRunningBatchAnalysis = true;
        batchPosIndex = 0;
        final int ticket = ++batchAnalysisTicket;
        uiController.setAnalyzingGame(true);
        uiController.setHasCompletedGameAnalysis(false);
        uiController.setAnalysisProgressText("Analyzing 0/" + logs.size() + "...");

        if (stockfishReady && chessEngine != null) {
            chessEngine.sendCommand("stop");
            chessEngine.sendCommand("setoption name Skill Level value 20");
            chessEngine.sendCommand("setoption name MultiPV value 2");
        }
        stepNextBatchPositionAnalysis(ticket);
    }

    private void stepNextBatchPositionAnalysis(final int ticket) {
        if (!isRunningBatchAnalysis || ticket != batchAnalysisTicket) return;

        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        int totalPositions = logs.size() + 1;

        if (batchPosIndex >= totalPositions) {
            // Completed full sequential Stockfish analysis pass across all N+1 positions!
            isRunningBatchAnalysis = false;
            if (chessEngine != null) {
                chessEngine.sendCommand("setoption name MultiPV value 1");
                chessEngine.sendCommand("setoption name Skill Level value " + settingsManager.getStockfishSkillLevel());
            }

            int whiteAcc = chessGame.computePlayerAccuracy(logs, true);
            int blackAcc = chessGame.computePlayerAccuracy(logs, false);
            uiController.setWhiteAccuracyPercent(whiteAcc);
            uiController.setBlackAccuracyPercent(blackAcc);
            uiController.setAnalyzingGame(false);
            uiController.setAnalysisProgressText("");
            uiController.setHasCompletedGameAnalysis(true);

            // Refresh active move badge & best-move hint arrow on the 3D board
            if (reviewCursorPly >= 0 && reviewCursorPly < logs.size()) {
                chessBoardView.syncVisualsWithMoveRecord(logs.get(reviewCursorPly));
            } else if (reviewCursorPly == -2 && !logs.isEmpty()) {
                chessBoardView.syncVisualsWithMoveRecord(logs.get(logs.size() - 1));
            }
            syncReviewUiWithGame(false);
            return;
        }

        final int posIdx = batchPosIndex;
        int completedMoves = Math.min(posIdx, logs.size());
        uiController.setAnalysisProgressText("Analyzing " + completedMoves + "/" + logs.size() + "...");

        final String fenToEval;
        final String stateToEval;
        final boolean isWhiteToMove;
        if (posIdx == 0) {
            chessGame.MoveAnalysisRecord firstRec = logs.get(0);
            fenToEval = firstRec.fenBefore;
            stateToEval = firstRec.beforeStateSerialized;
            isWhiteToMove = firstRec.isWhiteMove;
        } else {
            chessGame.MoveAnalysisRecord prevRec = logs.get(posIdx - 1);
            fenToEval = prevRec.fenAfter;
            stateToEval = prevRec.afterStateSerialized;
            isWhiteToMove = !prevRec.isWhiteMove;

            // Terminal checkmate position (after move ending in '#'): no need to search legal replies
            if (prevRec.sanNotation != null && prevRec.sanNotation.endsWith("#")) {
                int mateCp = prevRec.isWhiteMove ? chessGame.MATE_CP_BASE : -chessGame.MATE_CP_BASE;
                onBatchPositionEvaluated(ticket, posIdx, "", mateCp, 0, mateCp, 0, false);
                return;
            }
        }

        if (stockfishReady && chessEngine != null && fenToEval != null && !fenToEval.isEmpty()) {
            activeSearchIsWhiteTurn = isWhiteToMove;
            latestStockfishWhiteCp = 0;
            latestStockfishWhiteMate = 0;
            latestPv2WhiteCp = 0;
            latestPv2WhiteMate = 0;
            latestHasPv2 = false;

            chessEngine.sendCommand("position fen " + fenToEval);
            chessEngine.sendCommand("go depth 10");

            // Safety timeout per position: fall back to quick built-in alpha-beta if WebView worker stalls
            mainHandler.postDelayed(() -> {
                if (isRunningBatchAnalysis && ticket == batchAnalysisTicket && batchPosIndex == posIdx) {
                    chessEngine.sendCommand("stop");
                    fallbackAiExecutor.execute(() -> {
                        chessGame.QuickEval qe = chessGame.quickEvaluatePosition(stateToEval, 2);
                        mainHandler.post(() -> onBatchPositionEvaluated(
                                ticket, posIdx, qe.bestMoveUci, qe.cpWhite, 0, qe.cpWhite, 0, false
                        ));
                    });
                }
            }, 2400);
        } else {
            // Background fallback when Stockfish worker is not yet initialized
            fallbackAiExecutor.execute(() -> {
                chessGame.QuickEval qe = chessGame.quickEvaluatePosition(stateToEval, 2);
                mainHandler.post(() -> onBatchPositionEvaluated(
                        ticket, posIdx, qe.bestMoveUci, qe.cpWhite, 0, qe.cpWhite, 0, false
                ));
            });
        }
    }

    private void onBatchPositionEvaluated(
            int ticket,
            int posIdx,
            String bestMoveUci,
            int pv1WhiteCp,
            int pv1WhiteMate,
            int pv2WhiteCp,
            int pv2WhiteMate,
            boolean hasPv2
    ) {
        if (!isRunningBatchAnalysis || ticket != batchAnalysisTicket || posIdx != batchPosIndex) {
            return;
        }
        List<chessGame.MoveAnalysisRecord> logs = game.getMoveAnalysisLog();
        if (batchPosWhiteCp == null || posIdx >= batchPosWhiteCp.length) {
            cancelSequentialStockfishAnalysis();
            return;
        }

        batchPosBestUci[posIdx] = (bestMoveUci != null && bestMoveUci.length() >= 4 && !"(none)".equals(bestMoveUci))
                ? bestMoveUci
                : "";
        batchPosWhiteCp[posIdx] = pv1WhiteCp;
        batchPosWhiteMate[posIdx] = pv1WhiteMate;
        batchPosPv2WhiteCp[posIdx] = pv2WhiteCp;
        batchPosPv2WhiteMate[posIdx] = pv2WhiteMate;
        batchPosHasPv2[posIdx] = hasPv2;

        // Once pos[posIdx] finishes (posIdx >= 1), move (posIdx - 1) has exact before & after engine evaluations!
        if (posIdx >= 1 && (posIdx - 1) < logs.size()) {
            chessGame.MoveAnalysisRecord rec = logs.get(posIdx - 1);
            int bestBeforeWhiteCp = batchPosWhiteCp[posIdx - 1];
            int bestBeforeWhiteMate = batchPosWhiteMate[posIdx - 1];
            int actualAfterWhiteCp = batchPosWhiteCp[posIdx];
            int actualAfterWhiteMate = batchPosWhiteMate[posIdx];
            String engineBestBefore = batchPosBestUci[posIdx - 1];

            // Great Move (!): only good move in a critical position where 2nd-best PV drops significantly
            boolean isCriticalOnlyMove = false;
            if (batchPosHasPv2[posIdx - 1]) {
                int pv1ForMover = rec.isWhiteMove ? bestBeforeWhiteCp : -bestBeforeWhiteCp;
                int pv2ForMover = rec.isWhiteMove ? batchPosPv2WhiteCp[posIdx - 1] : -batchPosPv2WhiteCp[posIdx - 1];
                boolean pv1ForcedMateForMover = rec.isWhiteMove ? (bestBeforeWhiteMate > 0) : (bestBeforeWhiteMate < 0);
                boolean pv2ForcedMateForMover = rec.isWhiteMove
                        ? (batchPosPv2WhiteMate[posIdx - 1] > 0)
                        : (batchPosPv2WhiteMate[posIdx - 1] < 0);
                if ((pv1ForMover - pv2ForMover) >= 120 || (pv1ForcedMateForMover && !pv2ForcedMateForMover)) {
                    isCriticalOnlyMove = true;
                }
            }

            boolean isSacrifice = chessGame.detectMaterialSacrifice(rec);
            rec.mateBefore = bestBeforeWhiteMate;
            rec.applyChessComClassification(
                    bestBeforeWhiteCp,
                    actualAfterWhiteCp,
                    actualAfterWhiteMate,
                    engineBestBefore,
                    isSacrifice,
                    isCriticalOnlyMove
            );
            rec.stockfishAnalyzed = true;

            // Live-update UI progress, move strip badges, and current board visuals as moves finish
            if (reviewCursorPly == (posIdx - 1) || (reviewCursorPly == -2 && (posIdx - 1) == logs.size() - 1)) {
                chessBoardView.syncVisualsWithMoveRecord(rec);
            }
            syncReviewUiWithGame(false);
        }

        batchPosIndex++;
        stepNextBatchPositionAnalysis(ticket);
    }

    // =========================================================================
    // AI ENGINE MANAGEMENT (STOCKFISH + BUILT-IN MINIMAX FALLBACK)
    // =========================================================================

    private void triggerAiMove(String fen) {
        if (uiController.isLichessFairPlayLocked() || game.isOnlineMultiplayerMode()) {
            return;
        }
        final int currentReq = ++aiRequestId;
        aiMoveRequestedAtMs = android.os.SystemClock.uptimeMillis();
        EngineDownloader.EngineSpec activeSpec = EngineDownloader.findEngineById(settingsManager.getSelectedEngineId());

        // Built-in Easy & Varied Thinking-Style Engines (Novice Buddy, Casual Club AI, Tactician AI)
        if (activeSpec.isBuiltIn) {
            runBuiltInFallbackAi(currentReq, activeSpec.id);
            return;
        }

        // Downloadable UCI WebWorker Engines (Lozza UCI, Stockfish 10 Lite, Stockfish 19 ASM.JS)
        if (stockfishReady && chessEngine != null && EngineDownloader.isEngineInstalled(this, activeSpec)) {
            if (!activeSpec.fileName.equals(chessEngine.getLoadedEngineFileName())) {
                startStockfishEngine(activeSpec.fileName);
                runBuiltInFallbackAi(currentReq, EngineDownloader.ENGINE_ID_CASUAL);
                return;
            }
            activeSearchIsWhiteTurn = game.isWhiteTurn();
            latestStockfishWhiteCp = 0;
            latestStockfishWhiteMate = 0;
            latestHasPv2 = false;

            int level = settingsManager.getAiDifficulty();
            int depth = settingsManager.getStockfishDepth();
            int moveTimeCapMs = (level <= 2) ? 650 : (level <= 4 ? 1200 : 1800);

            chessEngine.sendCommand("position fen " + fen);
            chessEngine.sendCommand("go depth " + depth + " movetime " + moveTimeCapMs);

            mainHandler.postDelayed(() -> {
                if (currentReq == aiRequestId && isPlayingGame && !game.isWhiteTurn() && !game.isGameOver()) {
                    runBuiltInFallbackAi(currentReq, EngineDownloader.ENGINE_ID_CASUAL);
                }
            }, moveTimeCapMs + 2200);
        } else {
            runBuiltInFallbackAi(currentReq, EngineDownloader.ENGINE_ID_CASUAL);
        }
    }

    private void runBuiltInFallbackAi(final int requestTicket, final String engineId) {
        final chessGame snapshot = game.copy();
        final int thinkingLevel = settingsManager.getAiDifficulty();

        fallbackAiExecutor.execute(() -> {
            final long startMs = (aiMoveRequestedAtMs > 0L)
                    ? aiMoveRequestedAtMs
                    : android.os.SystemClock.uptimeMillis();
            final String bestMove = snapshot.findBestMoveForEngine(engineId, thinkingLevel);
            long elapsedMs = android.os.SystemClock.uptimeMillis() - startMs;
            long remainingPauseMs = Math.max(0L, AI_MIN_THINK_PAUSE_MS - elapsedMs);
            if (remainingPauseMs > 0L) {
                try {
                    Thread.sleep(remainingPauseMs);
                } catch (InterruptedException ignored) {
                }
            }
            mainHandler.post(() -> {
                if (requestTicket == aiRequestId && isPlayingGame && !game.isWhiteTurn() && bestMove != null) {
                    aiRequestId++;
                    chessBoardView.playEngineMove(bestMove);
                    animate3DBoardEngineMove(bestMove);
                    uiController.setTurnStatusText(chessBoardView.buildStatusText());
                    uiController.bumpBoardMoveVersion();
                    uiController.setHasCompletedGameAnalysis(false);
                    if (uiController.isPostGameReviewMode()) {
                        syncReviewUiWithGame(true);
                    }
                    if (settingsManager.isAutoSaveEnabled() && !game.isGameOver()) {
                        settingsManager.saveGame(game);
                    }
                    if (game.isGameOver()) {
                        settingsManager.clearSavedGame();
                        recordCompletedGameResult();
                        mainHandler.postDelayed(() -> uiController.setGameOverMessage(chessBoardView.buildStatusText()), 350);
                    }
                }
            });
        });
    }

    /**
     * Parses Stockfish UCI `info` lines silently into volatile fields (`multipv`, `score cp`, `score mate`),
     * normalized from White's perspective, with zero UI-thread overhead during live play.
     */
    private void parseStockfishUciInfoLine(String line) {
        if (line == null || !line.startsWith("info ") || !line.contains(" score ")) return;
        String[] tokens = line.split("\\s+");

        int multipv = 1;
        boolean hasScore = false;
        int parsedWhiteCp = 0;
        int parsedWhiteMate = 0;

        for (int i = 0; i < tokens.length; i++) {
            if ("multipv".equals(tokens[i]) && i + 1 < tokens.length) {
                try {
                    multipv = Integer.parseInt(tokens[i + 1]);
                } catch (NumberFormatException ignored) {
                }
            } else if ("score".equals(tokens[i]) && i + 2 < tokens.length) {
                String type = tokens[i + 1];
                try {
                    int rawVal = Integer.parseInt(tokens[i + 2]);
                    int whitePerspectiveVal = activeSearchIsWhiteTurn ? rawVal : -rawVal;
                    if ("cp".equals(type)) {
                        parsedWhiteCp = whitePerspectiveVal;
                        parsedWhiteMate = 0;
                        hasScore = true;
                    } else if ("mate".equals(type)) {
                        parsedWhiteMate = whitePerspectiveVal;
                        if (rawVal == 0) {
                            // Side to move is already checkmated
                            parsedWhiteCp = activeSearchIsWhiteTurn ? -chessGame.MATE_CP_BASE : chessGame.MATE_CP_BASE;
                        } else {
                            parsedWhiteCp = (whitePerspectiveVal > 0) ? (chessGame.MATE_CP_BASE - 100) : -(chessGame.MATE_CP_BASE - 100);
                        }
                        hasScore = true;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (!hasScore) return;

        if (multipv == 1) {
            latestStockfishWhiteCp = parsedWhiteCp;
            latestStockfishWhiteMate = parsedWhiteMate;
        } else if (multipv == 2) {
            latestPv2WhiteCp = parsedWhiteCp;
            latestPv2WhiteMate = parsedWhiteMate;
            latestHasPv2 = true;
        }
    }

    private void startStockfishEngine(String engineFileName) {
        if (engineFileName == null || engineFileName.isEmpty()) {
            engineFileName = EngineDownloader.FILE_NAME;
        }
        final String targetFileName = engineFileName;
        stockfishReady = false;

        if (chessEngine == null) {
            chessEngine = new EngineRunner(this, message -> {
                if (message != null && message.contains("uciok")) {
                    stockfishReady = true;
                }
                if (message != null && message.startsWith("info ")) {
                    parseStockfishUciInfoLine(message);
                }
                if (message != null && message.startsWith("bestmove ")) {
                    stockfishReady = true;
                    String[] parts = message.trim().split("\\s+");
                    if (parts.length >= 2) {
                        String bestMove = parts[1];
                        final int capturedWhiteCp = latestStockfishWhiteCp;
                        final int capturedWhiteMate = latestStockfishWhiteMate;
                        final int capturedPv2WhiteCp = latestPv2WhiteCp;
                        final int capturedPv2WhiteMate = latestPv2WhiteMate;
                        final boolean capturedHasPv2 = latestHasPv2;
                        mainHandler.post(() -> {
                            // Case 1: Sequential Background Stockfish Game Analysis Pass
                            if (isRunningBatchAnalysis) {
                                onBatchPositionEvaluated(
                                        batchAnalysisTicket,
                                        batchPosIndex,
                                        bestMove,
                                        capturedWhiteCp,
                                        capturedWhiteMate,
                                        capturedPv2WhiteCp,
                                        capturedPv2WhiteMate,
                                        capturedHasPv2
                                );
                                return;
                            }

                            // Case 2: Live AI Opponent Move (with a brief natural pause so the player sees their move land)
                            if (isPlayingGame && !game.isFreestyleMode() && !game.isPassAndPlayMode()
                                    && !game.isOnlineMultiplayerMode() && !game.isWhiteTurn()) {
                                final int expectedReq = aiRequestId;
                                long elapsedMs = android.os.SystemClock.uptimeMillis() - aiMoveRequestedAtMs;
                                long remainingPauseMs = Math.max(0L, AI_MIN_THINK_PAUSE_MS - elapsedMs);
                                Runnable applyAiMove = () -> {
                                    if (expectedReq != aiRequestId || !isPlayingGame || game.isFreestyleMode()
                                            || game.isPassAndPlayMode() || game.isOnlineMultiplayerMode()
                                            || game.isWhiteTurn()) {
                                        return;
                                    }
                                    aiRequestId++;
                                    chessBoardView.playEngineMove(bestMove);
                                    animate3DBoardEngineMove(bestMove);
                                    // Preserve engine search eval & badge on the newly recorded AI move
                                    chessGame.MoveAnalysisRecord aiRec = game.getLastMoveRecord();
                                    if (aiRec != null) {
                                        aiRec.evalBefore = capturedWhiteCp;
                                        aiRec.evalAfter = capturedWhiteCp;
                                        aiRec.mateBefore = capturedWhiteMate;
                                        aiRec.mateAfter = capturedWhiteMate;
                                        aiRec.bestMoveUci = bestMove;
                                        aiRec.applyChessComClassification(
                                                capturedWhiteCp,
                                                capturedWhiteCp,
                                                capturedWhiteMate,
                                                bestMove,
                                                false,
                                                false
                                        );
                                        chessBoardView.syncVisualsWithMoveRecord(aiRec);
                                    }
                                    uiController.setTurnStatusText(chessBoardView.buildStatusText());
                                    uiController.bumpBoardMoveVersion();
                                    uiController.setHasCompletedGameAnalysis(false);
                                    syncReviewUiWithGame(true);
                                    if (settingsManager.isAutoSaveEnabled() && !game.isGameOver()) {
                                        settingsManager.saveGame(game);
                                    }
                                    if (game.isGameOver()) {
                                        settingsManager.clearSavedGame();
                                        recordCompletedGameResult();
                                        mainHandler.postDelayed(() -> uiController.setGameOverMessage(chessBoardView.buildStatusText()), 350);
                                    }
                                };
                                if (remainingPauseMs > 0L) {
                                    mainHandler.postDelayed(applyAiMove, remainingPauseMs);
                                } else {
                                    applyAiMove.run();
                                }
                            }
                        });
                    }
                }
            });
        }

        chessEngine.startEngine(this, targetFileName);

        mainHandler.postDelayed(() -> {
            stockfishReady = true;
            chessEngine.sendCommand("uci");
            chessEngine.sendCommand("isready");
            EngineDownloader.EngineSpec spec = EngineDownloader.findEngineById(settingsManager.getSelectedEngineId());
            if (!spec.isBuiltIn && spec.supportsSkillLevel) {
                chessEngine.sendCommand("setoption name MultiPV value 1");
                chessEngine.sendCommand("setoption name Skill Level value " + settingsManager.getStockfishSkillLevel());
            }
            uiController.setEngineStatusText(spec.displayName + " Ready");
        }, 1200);
    }
}
