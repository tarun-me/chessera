package com.example.chessera;

import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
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
    private ChessBoardView chessBoardView;
    private ChessBoard3DView chessBoard3DView;
    private ComposeUiController uiController;

    private boolean isPlayingGame = false;
    private int aiRequestId = 0;
    private static final long AI_MIN_THINK_PAUSE_MS = 420L;
    private volatile long aiMoveRequestedAtMs = 0L;
    private final ExecutorService fallbackAiExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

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
        uiController.setOnStartOnlineMultiplayer((roomCode, isLocalWhite, opponentName, initialSerializedState) -> {
            startOnlineMultiplayerMatch(roomCode, isLocalWhite, opponentName, initialSerializedState);
            return Unit.INSTANCE;
        });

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
        uiController.setUnlockNoticeMessage(null);
        boolean inCheck = game.isKingInCheck(game.isWhiteTurn());
        String reason = game.getGameOverReason();
        if (!inCheck || (reason != null && reason.startsWith("Draw"))) {
            settingsManager.recordGameOutcome(false, true);
            String badge = (reason != null && !reason.isEmpty()) ? reason + " 🤝" : "Draw 🤝";
            settingsManager.recordMatchToHistory(game, badge);
        } else {
            boolean whiteWon = !game.isWhiteTurn();
            settingsManager.recordGameOutcome(whiteWon, false);
            settingsManager.recordMatchToHistory(game, whiteWon ? "Victory 🏆" : "Checkmate");

            // Unlock next difficulty level for the active chess engine if won WITHOUT Undo
            boolean isVsBotMatch = !game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isOnlineMultiplayerMode();
            if (whiteWon && isVsBotMatch) {
                String engineId = settingsManager.getSelectedEngineId();
                int currentLevel = settingsManager.getAiDifficulty();
                int maxBefore = settingsManager.getMaxUnlockedLevel(engineId);
                if (!usedUndoInCurrentMatch) {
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
        ChesseraAuthManager.syncCareerProgressToAccountAsync(this);
    }

    private void handlePlayerMoveCompleted(String fen, boolean isGameOver, String statusMsg, boolean from3DBoard) {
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
        if (uiController.isPostGameReviewMode()) {
            syncReviewUiWithGame(true);
        }

        if (settingsManager.isAutoSaveEnabled()) {
            if (isGameOver) {
                settingsManager.clearSavedGame();
            } else {
                settingsManager.saveGame(game);
            }
        }

        if (game.isOnlineMultiplayerMode()) {
            ChesseraAuthUser curUser = ChesseraAuthManager.INSTANCE.currentAuthUserSnapshot(this);
            String moverUid = (curUser != null) ? curUser.getUid() : "local";
            ChesseraMultiplayerManager.INSTANCE.publishLocalMove(game, moverUid, statusMsg);
        }

        if (isGameOver) {
            recordCompletedGameResult();
            mainHandler.postDelayed(() -> uiController.setGameOverMessage(statusMsg), 350);
            return;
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
                : SoundAndSettingsManager.ROTATION_MODE_BACK_AND_FORTH;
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
        chessBoard3DView.syncFromGame(game.toFEN(), lastUci != null ? lastUci : "", wCheck, bCheck);
    }

    private void animate3DBoardEngineMove(String uciMove) {
        if (chessBoard3DView == null) return;
        chessBoard3DView.setReviewPreviewActive(false);
        boolean wCheck = !game.isFreestyleMode() && game.isKingInCheck(true);
        boolean bCheck = !game.isFreestyleMode() && game.isKingInCheck(false);
        chessBoard3DView.animateMove(uciMove, game.toFEN(), wCheck, bCheck);
    }

    private void sync3DBoardForHistoricalReview(chessGame.MoveAnalysisRecord record, String startBoardSerialized) {
        if (chessBoard3DView == null) return;
        chessGame preview = new chessGame();
        String playedUci = "";
        if (record != null) {
            preview.deserializeState(record.afterStateSerialized);
            playedUci = record.playedMoveUci != null ? record.playedMoveUci : "";
        } else if (startBoardSerialized != null && !startBoardSerialized.isEmpty()) {
            preview.deserializeState(startBoardSerialized);
        } else {
            preview.resetBoard();
        }
        chessBoard3DView.setReviewPreviewActive(true);
        boolean wCheck = !preview.isFreestyleMode() && preview.isKingInCheck(true);
        boolean bCheck = !preview.isFreestyleMode() && preview.isKingInCheck(false);
        chessBoard3DView.syncFromGame(preview.toFEN(), playedUci, wCheck, bCheck);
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

    private void startOnlineMultiplayerMatch(
            String roomCode,
            boolean isLocalWhite,
            String opponentName,
            String initialSerializedState
    ) {
        settingsManager.playClickSound();
        isPlayingGame = true;
        usedUndoInCurrentMatch = false;
        aiRequestId++;
        cancelSequentialStockfishAnalysis();

        game.setGameMode("online_multiplayer");
        game.setOnlineRoomCode(roomCode);
        game.setOnlinePlayerWhite(isLocalWhite);
        game.setOnlineOpponentName(opponentName);
        game.resetBoard();
        if (initialSerializedState != null && !initialSerializedState.isEmpty()) {
            game.deserializeState(initialSerializedState);
            game.setGameMode("online_multiplayer");
            game.setOnlineRoomCode(roomCode);
            game.setOnlinePlayerWhite(isLocalWhite);
            game.setOnlineOpponentName(opponentName);
        }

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

        ChesseraMultiplayerManager.INSTANCE.observeRoom(roomCode, snapshot -> {
            mainHandler.post(() -> handleRemoteMultiplayerSnapshot(snapshot));
            return Unit.INSTANCE;
        });
    }

    private void handleRemoteMultiplayerSnapshot(MultiplayerRoomSnapshot snapshot) {
        if (!isPlayingGame || !game.isOnlineMultiplayerMode()) return;
        String oppName = game.isOnlinePlayerWhite()
                ? (snapshot.getGuestUsername().isEmpty() ? snapshot.getGuestName() : ("@" + snapshot.getGuestUsername()))
                : (snapshot.getHostUsername().isEmpty() ? snapshot.getHostName() : ("@" + snapshot.getHostUsername()));
        if (oppName != null && !oppName.isEmpty() && !oppName.equals("@")) {
            game.setOnlineOpponentName(oppName);
        }

        int localMoves = game.getMoveAnalysisLog().size();
        int remoteMoves = snapshot.getMoveCount();
        if (remoteMoves > localMoves) {
            String remoteUci = snapshot.getLastMoveUci();
            if (remoteMoves == localMoves + 1 && remoteUci != null && remoteUci.length() >= 4) {
                chessBoardView.playEngineMove(remoteUci);
                animate3DBoardEngineMove(remoteUci);
            } else if (!snapshot.getSerializedGameState().isEmpty()) {
                boolean wasWhite = game.isOnlinePlayerWhite();
                String code = game.getOnlineRoomCode();
                String opponent = game.getOnlineOpponentName();
                if (game.deserializeState(snapshot.getSerializedGameState())) {
                    game.setGameMode("online_multiplayer");
                    game.setOnlineRoomCode(code);
                    game.setOnlinePlayerWhite(wasWhite);
                    game.setOnlineOpponentName(opponent);
                    chessBoardView.refreshBoard();
                    sync3DBoardFromLiveGameWithMove(remoteUci);
                }
            }
            uiController.setTurnStatusText(chessBoardView.buildStatusText());
            uiController.bumpBoardMoveVersion();
            uiController.setHasCompletedGameAnalysis(false);
            if (uiController.isPostGameReviewMode()) {
                syncReviewUiWithGame(true);
            }
            if (game.isGameOver()) {
                recordCompletedGameResult();
                String overStatus = chessBoardView.buildStatusText();
                mainHandler.postDelayed(() -> uiController.setGameOverMessage(overStatus), 350);
            }
        } else {
            uiController.setTurnStatusText(chessBoardView.buildStatusText());
        }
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
        ChesseraMultiplayerManager.INSTANCE.stopObservingRoom();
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
        super.onPause();
        if (isPlayingGame && settingsManager.isAutoSaveEnabled() && !game.isGameOver()) {
            settingsManager.saveGame(game);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isPlayingGame) {
            hideSystemStatusBarForGameplay();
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
        aiRequestId++;
        ChesseraMultiplayerManager.INSTANCE.stopObservingRoom();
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

        if (!game.isGameOver() && !game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isWhiteTurn()) {
            triggerAiMove(game.toFEN());
        }
    }

    private void handleUndoMove() {
        if (game.isOnlineMultiplayerMode()) {
            settingsManager.playClickSound();
            uiController.setTurnStatusText("Undo disabled in live Online Multiplayer");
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
            if (uiController.isPostGameReviewMode()) {
                syncReviewUiWithGame(true);
            }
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
        String summary = movePrefix + san + " • " + activeRec.classification;
        if (activeRec.shouldShowBestMoveArrow() && activeRec.bestMoveUci != null && !activeRec.bestMoveUci.isEmpty()) {
            summary += " (Best: " + activeRec.bestMoveUci + ")";
        }
        uiController.setActiveMoveSummary(summary);
        uiController.setActiveMoveBadgeSymbol(activeRec.badgeSymbol != null ? activeRec.badgeSymbol : "");
        uiController.setActiveMoveBadgeColorHex(activeRec.badgeColorHex != null ? activeRec.badgeColorHex : "#81B64C");
    }

    private void handleResumeFromReviewPly() {
        if (reviewCursorPly == -2) return;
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
