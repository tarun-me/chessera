package com.example.chessera;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import androidx.webkit.WebViewAssetLoader;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Hardware-accelerated transparent WebView host for the realistic Three.js 3D Chessboard
 * (`assets/chess3d.html`). Bridges touch raycasts to the existing `chessGame` engine rules
 * without modifying any chess logic or existing 2D UI views.
 */
public class ChessBoard3DView extends FrameLayout {

    private final chessGame game;
    private final SoundAndSettingsManager settingsManager;
    private final ChessBoardView.OnMoveListener moveListener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final WebView webView;

    private ChessBoardView.OnPromotionRequestedListener promotionListener;

    private int selectedRow = -1;
    private int selectedCol = -1;

    private boolean sceneLoaded = false;
    private boolean sceneReady = false;
    private boolean touchLocked = false;
    private boolean reviewPreviewActive = false;

    // Buffered latest state applied immediately once the Three.js scene boots
    private String pendingFen = null;
    private String pendingLastMoveUci = "";
    private String pendingMoveActor = "";
    private boolean pendingWhiteInCheck = false;
    private boolean pendingBlackInCheck = false;
    private boolean pendingCameraWhiteSide = true;
    private int pendingRotationMode = SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE;
    private boolean pendingWoodenPieces = true;
    private boolean pendingCameraLocked = false;
    private boolean pendingIntroSwoop = false;
    private String pendingCaptureEffectMode = "knockoff";
    private volatile WebViewAssetLoader assetLoader;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    public ChessBoard3DView(
            Context context,
            chessGame game,
            SoundAndSettingsManager settingsManager,
            ChessBoardView.OnMoveListener moveListener
    ) {
        super(context);
        this.game = game;
        this.settingsManager = settingsManager;
        this.moveListener = moveListener;

        setBackgroundColor(Color.TRANSPARENT);
        setClipChildren(false);
        setClipToPadding(false);

        webView = new WebView(context);
        webView.setBackgroundColor(Color.TRANSPARENT);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setHapticFeedbackEnabled(false);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setGeolocationEnabled(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new Chess3DBridge(), "Chess3DBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                WebViewAssetLoader loader = assetLoader;
                if (loader != null && request != null) {
                    return loader.shouldInterceptRequest(request.getUrl());
                }
                return super.shouldInterceptRequest(view, request);
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                return true;
            }
        });

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.MATCH_PARENT,
                Gravity.CENTER
        );
        addView(webView, lp);

        // Seed pending initial FEN & visual preferences so the board boots cleanly
        if (settingsManager != null) {
            pendingWoodenPieces = settingsManager.isWoodenPieces3D();
            pendingRotationMode = settingsManager.getBoard3DRotationMode();
            pendingCameraLocked = settingsManager.isBoard3DLockCamera();
        }
        if (game != null) {
            chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
            pendingFen = game.toFEN();
            pendingLastMoveUci = (lastRec != null && lastRec.playedMoveUci != null) ? lastRec.playedMoveUci : "";
            pendingWhiteInCheck = !game.isFreestyleMode() && game.isKingInCheck(true);
            pendingBlackInCheck = !game.isFreestyleMode() && game.isKingInCheck(false);
        }
    }

    /**
     * Lazily loads the Three.js scene using the user-downloaded `filesDir/board3d/` runtime pack.
     * Returns false if the 3D pack is not currently installed.
     */
    public boolean ensureSceneLoaded() {
        if (!Board3DDownloader.isInstalled(getContext())) {
            return false;
        }
        if (sceneLoaded) {
            return true;
        }
        String html = readAssetHtml("chess3d.html");
        if (html == null || html.isEmpty()) {
            return false;
        }
        File boardDir = Board3DDownloader.getBoard3DDir(getContext());
        if (!boardDir.exists()) {
            boardDir.mkdirs();
        }
        assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(getContext()))
                .addPathHandler("/board3d/", new WebViewAssetLoader.InternalStoragePathHandler(getContext(), boardDir))
                .build();
        String baseUrl = "https://appassets.androidplatform.net/assets/";
        sceneLoaded = true;
        sceneReady = false;
        webView.loadDataWithBaseURL(baseUrl, html, "text/html", "UTF-8", null);
        return true;
    }

    /**
     * Frees WebGL memory immediately when the user deletes the downloaded 3D Chessboard pack.
     */
    public void unloadScene() {
        sceneLoaded = false;
        sceneReady = false;
        selectedRow = -1;
        selectedCol = -1;
        webView.stopLoading();
        webView.loadUrl("about:blank");
    }

    private String readAssetHtml(String assetName) {
        try (InputStream is = getContext().getAssets().open(assetName);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder(40960);
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public void setPromotionListener(ChessBoardView.OnPromotionRequestedListener listener) {
        this.promotionListener = listener;
    }

    public void setTouchLocked(boolean locked) {
        if (this.touchLocked == locked) return;
        this.touchLocked = locked;
        if (sceneReady) {
            evalJs("window.Chess3D && window.Chess3D.setTouchLocked(" + locked + ");");
        }
    }

    public void setReviewPreviewActive(boolean active) {
        this.reviewPreviewActive = active;
        if (active) {
            clearSelection();
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return touchLocked || super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (touchLocked) {
            return false;
        }
        return super.onTouchEvent(event);
    }

    // =========================================================================
    // PUBLIC SYNCHRONIZATION API
    // =========================================================================

    public void syncFromGame(String fen, String lastMoveUci, boolean whiteInCheck, boolean blackInCheck) {
        String actor = (game != null && lastMoveUci != null && !lastMoveUci.isEmpty())
                ? game.resolveMoveActorCode(game.getLastMoveRecord())
                : "";
        syncFromGame(fen, lastMoveUci, whiteInCheck, blackInCheck, actor);
    }

    public void syncFromGame(String fen, String lastMoveUci, boolean whiteInCheck, boolean blackInCheck, String moveActor) {
        selectedRow = -1;
        selectedCol = -1;
        pendingFen = fen != null ? fen : "";
        pendingLastMoveUci = lastMoveUci != null ? lastMoveUci : "";
        pendingWhiteInCheck = whiteInCheck;
        pendingBlackInCheck = blackInCheck;
        pendingMoveActor = moveActor != null ? moveActor : "";

        if (!sceneReady) return;
        String js = "window.Chess3D && window.Chess3D.syncFromGame("
                + JSONObject.quote(pendingFen) + ","
                + JSONObject.quote(pendingLastMoveUci) + ","
                + whiteInCheck + ","
                + blackInCheck + ","
                + JSONObject.quote(pendingMoveActor) + ");";
        evalJs(js);
    }

    public void animateMove(String uciMove, String newFen, boolean whiteInCheck, boolean blackInCheck) {
        String actor = (game != null && uciMove != null && !uciMove.isEmpty())
                ? game.resolveMoveActorCode(game.getLastMoveRecord())
                : "";
        animateMove(uciMove, newFen, whiteInCheck, blackInCheck, actor);
    }

    public void animateMove(String uciMove, String newFen, boolean whiteInCheck, boolean blackInCheck, String moveActor) {
        selectedRow = -1;
        selectedCol = -1;
        pendingFen = newFen != null ? newFen : "";
        pendingLastMoveUci = uciMove != null ? uciMove : "";
        pendingWhiteInCheck = whiteInCheck;
        pendingBlackInCheck = blackInCheck;
        pendingMoveActor = moveActor != null ? moveActor : "";

        if (!sceneReady) return;
        String js = "window.Chess3D && window.Chess3D.animateMove("
                + JSONObject.quote(pendingLastMoveUci) + ","
                + JSONObject.quote(pendingFen) + ","
                + whiteInCheck + ","
                + blackInCheck + ","
                + JSONObject.quote(pendingMoveActor) + ");";
        evalJs(js);
    }

    public void resetCamera() {
        if (!sceneReady) return;
        evalJs("window.Chess3D && window.Chess3D.resetCamera();");
    }

    public void setCameraForTurn(boolean isWhiteTurn, boolean instant) {
        setCameraForTurn(isWhiteTurn, instant, pendingRotationMode);
    }

    public void setCameraForTurn(boolean isWhiteTurn, boolean instant, int rotationMode) {
        pendingCameraWhiteSide = isWhiteTurn;
        pendingRotationMode = rotationMode;
        if (!sceneReady) return;
        evalJs("window.Chess3D && window.Chess3D.setCameraForTurn("
                + isWhiteTurn + ","
                + instant + ","
                + rotationMode + ");");
    }

    public void setWoodenPieces(boolean enabled) {
        pendingWoodenPieces = enabled;
        if (!sceneReady) return;
        evalJs("window.Chess3D && window.Chess3D.setWoodenPieces(" + enabled + ");");
    }

    public void setCameraLocked(boolean locked) {
        pendingCameraLocked = locked;
        if (!sceneReady) return;
        evalJs("window.Chess3D && window.Chess3D.setCameraLocked(" + locked + ");");
    }

    public void playIntroSwoop() {
        if (!sceneReady) {
            pendingIntroSwoop = true;
            return;
        }
        evalJs("window.Chess3D && window.Chess3D.playIntroSwoop();");
    }

    public void clearSelection() {
        selectedRow = -1;
        selectedCol = -1;
        if (sceneReady) {
            evalJs("window.Chess3D && window.Chess3D.clearSelection();");
        }
    }

    public void destroyWebView() {
        mainHandler.removeCallbacksAndMessages(null);
        webView.removeJavascriptInterface("Chess3DBridge");
        webView.stopLoading();
        webView.loadUrl("about:blank");
        removeAllViews();
        webView.destroy();
    }

    // =========================================================================
    // JAVASCRIPT BRIDGE (TOUCH RAYCAST -> EXISTING `chessGame` RULES)
    // =========================================================================

    private final class Chess3DBridge {
        @JavascriptInterface
        public void onSceneReady() {
            mainHandler.post(() -> {
                sceneReady = true;
                evalJs("window.Chess3D && window.Chess3D.setTouchLocked(" + touchLocked + ");");
                evalJs("window.Chess3D && window.Chess3D.setWoodenPieces(" + pendingWoodenPieces + ");");
                evalJs("window.Chess3D && window.Chess3D.setCaptureEffectMode("
                        + JSONObject.quote(pendingCaptureEffectMode) + ");");
                evalJs("window.Chess3D && window.Chess3D.setCameraLocked(" + pendingCameraLocked + ");");
                evalJs("window.Chess3D && window.Chess3D.setCameraForTurn("
                        + pendingCameraWhiteSide + ",true,"
                        + pendingRotationMode + ");");
                if (pendingFen != null && !pendingFen.isEmpty()) {
                    syncFromGame(pendingFen, pendingLastMoveUci, pendingWhiteInCheck, pendingBlackInCheck, pendingMoveActor);
                } else if (game != null) {
                    chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
                    String lastUci = (lastRec != null && lastRec.playedMoveUci != null) ? lastRec.playedMoveUci : "";
                    String actor = game.resolveMoveActorCode(lastRec);
                    boolean wCheck = !game.isFreestyleMode() && game.isKingInCheck(true);
                    boolean bCheck = !game.isFreestyleMode() && game.isKingInCheck(false);
                    syncFromGame(game.toFEN(), lastUci, wCheck, bCheck, actor);
                }
                if (pendingIntroSwoop) {
                    pendingIntroSwoop = false;
                    evalJs("window.Chess3D && window.Chess3D.playIntroSwoop();");
                }
            });
        }

        @JavascriptInterface
        public void onSquareTapped(final int row, final int col) {
            mainHandler.post(() -> handleSquareTap(row, col));
        }

        @JavascriptInterface
        public void onCaptureImpact() {
            mainHandler.post(() -> {
                if (settingsManager != null) {
                    settingsManager.vibrate(48);
                }
            });
        }
    }

    /**
     * Switches the 3D capture animation effect ("knockoff" default, or "shatter" burst).
     */
    public void setCaptureEffectMode(String mode) {
        String normalized = "shatter".equalsIgnoreCase(mode) ? "shatter" : "knockoff";
        this.pendingCaptureEffectMode = normalized;
        if (sceneReady) {
            evalJs("window.Chess3D && window.Chess3D.setCaptureEffectMode("
                    + JSONObject.quote(normalized) + ");");
        }
    }

    private void handleSquareTap(int row, int col) {
        if (game == null || touchLocked || reviewPreviewActive || game.isGameOver()) {
            return;
        }
        if (row < 0 || row > 7 || col < 0 || col > 7) {
            return;
        }
        if (game.isOnlineMultiplayerMode()) {
            if (!game.isLocalOnlinePlayerTurn()) {
                return;
            }
        } else if (!game.isFreestyleMode() && !game.isPassAndPlayMode() && !game.isWhiteTurn()) {
            return;
        }

        char clickedPiece = game.getPieceAt(row, col);

        if (selectedRow == -1) {
            if (clickedPiece != '.' && canSelectPiece(clickedPiece)) {
                selectSquare(row, col);
            }
            return;
        }

        if (row == selectedRow && col == selectedCol) {
            clearSelection();
            return;
        }

        if (!game.isFreestyleMode() && clickedPiece != '.' && canSelectPiece(clickedPiece)) {
            selectSquare(row, col);
            return;
        }

        if (promotionListener != null && game.isPawnPromotionMove(selectedRow, selectedCol, row, col)) {
            int fromR = selectedRow;
            int fromC = selectedCol;
            boolean isWhitePawn = Character.isUpperCase(game.getPieceAt(fromR, fromC));
            clearSelection();
            if (settingsManager != null) {
                settingsManager.vibrate(14);
                settingsManager.playClickSound();
            }
            promotionListener.onPromotionRequested(fromR, fromC, row, col, isWhitePawn);
            return;
        }

        int fromR = selectedRow;
        int fromC = selectedCol;
        boolean moved = game.makeMove(fromR, fromC, row, col);
        if (moved) {
            String uciMove = buildUci(fromR, fromC, row, col);
            chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
            if (lastRec != null && lastRec.playedMoveUci != null && lastRec.playedMoveUci.length() >= 4) {
                uciMove = lastRec.playedMoveUci;
            }
            boolean wCheck = !game.isFreestyleMode() && game.isKingInCheck(true);
            boolean bCheck = !game.isFreestyleMode() && game.isKingInCheck(false);

            animateMove(uciMove, game.toFEN(), wCheck, bCheck);
            if (settingsManager != null) {
                settingsManager.vibrate(game.didLastMoveCapture() ? 24 : 16);
            }
            playAppropriateMoveSound();

            if (moveListener != null) {
                moveListener.onBoardUpdated(game.toFEN(), game.isGameOver(), buildStatusText());
            }
        } else if (game.isFreestyleMode() && clickedPiece != '.') {
            selectSquare(row, col);
        } else {
            clearSelection();
        }
    }

    private void selectSquare(int row, int col) {
        selectedRow = row;
        selectedCol = col;

        if (settingsManager != null) {
            settingsManager.vibrate(12);
            settingsManager.playClickSound();
        }

        JSONArray legalArr = new JSONArray();
        if (!game.isFreestyleMode()) {
            String prefix = "" + (char) ('a' + col) + (8 - row);
            List<String> allLegal = game.getAllLegalMoves(game.isWhiteTurn());
            Set<Integer> seen = new HashSet<>();
            for (String mv : allLegal) {
                if (mv != null && mv.startsWith(prefix) && mv.length() >= 4) {
                    int tCol = mv.charAt(2) - 'a';
                    int tRow = 8 - Character.getNumericValue(mv.charAt(3));
                    if (tRow >= 0 && tRow <= 7 && tCol >= 0 && tCol <= 7) {
                        int key = (tRow << 3) | tCol;
                        if (seen.add(key)) {
                            JSONArray pair = new JSONArray();
                            pair.put(tRow);
                            pair.put(tCol);
                            legalArr.put(pair);
                        }
                    }
                }
            }
        }

        if (sceneReady) {
            String js = "window.Chess3D && window.Chess3D.setSelection("
                    + row + ","
                    + col + ","
                    + JSONObject.quote(legalArr.toString()) + ");";
            evalJs(js);
        }
    }

    private boolean canSelectPiece(char piece) {
        if (game.isFreestyleMode()) {
            return true;
        }
        if (game.isOnlineMultiplayerMode()) {
            return game.isOnlinePlayerWhite() ? Character.isUpperCase(piece) : Character.isLowerCase(piece);
        }
        if (game.isPassAndPlayMode()) {
            return game.isWhiteTurn() ? Character.isUpperCase(piece) : Character.isLowerCase(piece);
        }
        return Character.isUpperCase(piece);
    }

    private void playAppropriateMoveSound() {
        if (settingsManager == null) return;
        chessGame.MoveAnalysisRecord lastRec = game.getLastMoveRecord();
        String san = (lastRec != null && lastRec.sanNotation != null) ? lastRec.sanNotation : "";
        if (game.isGameOver()) {
            settingsManager.playGameOverSound();
        } else if (!game.isFreestyleMode() && game.isKingInCheck(game.isWhiteTurn())) {
            settingsManager.playCheckSound();
        } else if (san.contains("=")) {
            settingsManager.playPromotionSound();
        } else if (san.startsWith("O-O")) {
            settingsManager.playCastleSound();
        } else if (game.didLastMoveCapture()) {
            settingsManager.playCaptureSound();
        } else {
            settingsManager.playMoveSound();
        }
    }

    private String buildStatusText() {
        String aiName = (settingsManager != null) ? settingsManager.getSelectedEngineName() : "Chess Bot";
        if (game.isFreestyleMode()) {
            return "Freestyle Sandbox • Move Any Piece";
        }
        if (game.isOnlineMultiplayerMode()) {
            String opp = game.getOnlineOpponentName();
            String codeTag = (game.getOnlineRoomCode() != null && !game.getOnlineRoomCode().isEmpty())
                    ? (" • #" + game.getOnlineRoomCode())
                    : "";
            if (game.isGameOver()) {
                if (game.isKingInCheck(game.isWhiteTurn())) {
                    boolean localLost = (game.isWhiteTurn() == game.isOnlinePlayerWhite());
                    String winner = localLost ? opp : "You";
                    return "Checkmate! " + winner + " Wins 🏆";
                }
                String reason = game.getGameOverReason();
                if (reason != null && !reason.isEmpty() && !reason.equals("Stalemate")) {
                    return reason;
                }
                return "Stalemate — Draw";
            }
            if (game.isKingInCheck(game.isWhiteTurn())) {
                return game.isLocalOnlinePlayerTurn()
                        ? "Check — Protect Your King"
                        : opp + " is in Check";
            }
            return game.isLocalOnlinePlayerTurn()
                    ? ("Your Turn vs " + opp + codeTag)
                    : ("Waiting for " + opp + "..." + codeTag);
        }
        if (game.isGameOver()) {
            if (game.isKingInCheck(game.isWhiteTurn())) {
                if (game.isPassAndPlayMode()) {
                    String winner = game.isWhiteTurn() ? "Black (Player 2)" : "White (Player 1)";
                    return "Checkmate — " + winner + " Wins";
                }
                String winner = game.isWhiteTurn() ? aiName + " (Black)" : "You (White)";
                return "Checkmate — " + winner + " Wins";
            }
            String reason = game.getGameOverReason();
            if (reason != null && !reason.isEmpty() && !reason.equals("Stalemate")) {
                return reason;
            }
            return "Stalemate — Draw";
        }
        if (game.isKingInCheck(game.isWhiteTurn())) {
            if (game.isPassAndPlayMode()) {
                return game.isWhiteTurn() ? "White is in Check" : "Black is in Check";
            }
            return game.isWhiteTurn() ? "Check — Protect Your King" : aiName + " is in Check";
        }
        if (game.isPassAndPlayMode()) {
            return game.isWhiteTurn() ? "White's Turn (Player 1)" : "Black's Turn (Player 2)";
        }
        return game.isWhiteTurn() ? "Your Turn vs " + aiName : aiName + " is thinking...";
    }

    private static String buildUci(int fromR, int fromC, int toR, int toC) {
        return ""
                + (char) ('a' + fromC)
                + (8 - fromR)
                + (char) ('a' + toC)
                + (8 - toR);
    }

    private void evalJs(final String script) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            webView.evaluateJavascript(script, null);
        } else {
            mainHandler.post(() -> webView.evaluateJavascript(script, null));
        }
    }
}
