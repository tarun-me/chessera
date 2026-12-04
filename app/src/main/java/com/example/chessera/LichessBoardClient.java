package com.example.chessera;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.Call;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSource;

/**
 * Lichess Board API client over OkHttp persistent NDJSON HTTP streams (no WebSockets).
 * Handles event stream, Rapid/Classical seek lifecycle, live gameState diffs, move posting,
 * resign/abort/draw controls, and graceful HTTP 429 rate-limit backoff.
 */
public class LichessBoardClient {

    private static final String TAG = "LichessBoardClient";
    private static final String BASE_URL = "https://lichess.org";
    private static final RequestBody EMPTY_BODY = RequestBody.create(new byte[0], null);

    public static final class GameMetadata {
        public final String gameId;
        public final boolean localPlaysWhite;
        public final String whiteName;
        public final String blackName;
        public final int whiteRating;
        public final int blackRating;
        public final String opponentName;
        public final int opponentRating;
        public final boolean rated;
        public final String speed;
        public final String initialFen;

        public GameMetadata(
                String gameId,
                boolean localPlaysWhite,
                String whiteName,
                String blackName,
                int whiteRating,
                int blackRating,
                boolean rated,
                String speed,
                String initialFen
        ) {
            this.gameId = gameId;
            this.localPlaysWhite = localPlaysWhite;
            this.whiteName = whiteName;
            this.blackName = blackName;
            this.whiteRating = whiteRating;
            this.blackRating = blackRating;
            this.opponentName = localPlaysWhite ? blackName : whiteName;
            this.opponentRating = localPlaysWhite ? blackRating : whiteRating;
            this.rated = rated;
            this.speed = speed;
            this.initialFen = initialFen;
        }
    }

    public static final class GameStateUpdate {
        public final String gameId;
        public final String allMovesUci;
        public final List<String> newMovesUci;
        public final long whiteTimeMs;
        public final long blackTimeMs;
        public final String status;
        public final String winner;
        public final boolean whiteOfferedDraw;
        public final boolean blackOfferedDraw;
        public final boolean isTerminal;

        public GameStateUpdate(
                String gameId,
                String allMovesUci,
                List<String> newMovesUci,
                long whiteTimeMs,
                long blackTimeMs,
                String status,
                String winner,
                boolean whiteOfferedDraw,
                boolean blackOfferedDraw
        ) {
            this.gameId = gameId;
            this.allMovesUci = allMovesUci;
            this.newMovesUci = newMovesUci;
            this.whiteTimeMs = whiteTimeMs;
            this.blackTimeMs = blackTimeMs;
            this.status = status;
            this.winner = winner;
            this.whiteOfferedDraw = whiteOfferedDraw;
            this.blackOfferedDraw = blackOfferedDraw;
            this.isTerminal = isTerminalLichessStatus(status);
        }
    }

    public interface MatchListener {
        void onSearchStatusChanged(String statusMessage);
        void onSearchCanceledOrFailed(String reason, boolean rateLimited);
        void onGameStarted(GameMetadata metadata, GameStateUpdate initialState);
        void onGameStateUpdated(GameStateUpdate update);
        void onNonBlockingNotice(String message);
        void onGameStreamClosed(String reason);
    }

    public interface ActionCallback {
        void onResult(boolean success, String message);
    }

    private final OkHttpClient streamClient;
    private final OkHttpClient actionClient;
    private final ExecutorService searchExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService seekExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService gameStreamExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService actionExecutor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile Call activeEventCall;
    private volatile Call activeSeekCall;
    private volatile Call activeGameCall;

    private final AtomicBoolean searchCancelled = new AtomicBoolean(false);
    private final AtomicBoolean gameStreamStopped = new AtomicBoolean(false);
    private final AtomicInteger searchGeneration = new AtomicInteger(0);
    private final AtomicInteger gameGeneration = new AtomicInteger(0);

    private volatile String activeGameId = null;
    private volatile String activeToken = null;
    private volatile int appliedMoveCount = 0;

    public LichessBoardClient() {
        this.streamClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.SECONDS) // Required for persistent NDJSON streams & long seeks
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        this.actionClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    public String getActiveGameId() {
        return activeGameId;
    }

    public void startSearch(
            String accessToken,
            String signedInUsername,
            int timeMinutes,
            int incrementSeconds,
            boolean rated,
            MatchListener listener
    ) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            post(() -> {
                if (listener != null) listener.onSearchCanceledOrFailed("Sign in with Lichess first.", false);
            });
            return;
        }
        // Lichess Board API only permits Rapid / Classical time controls.
        int clampedMinutes = Math.max(10, timeMinutes);
        int clampedInc = Math.max(0, incrementSeconds);

        cancelSearchInternal(false);
        stopGameStreamOnly();

        final int gen = searchGeneration.incrementAndGet();
        searchCancelled.set(false);
        activeToken = accessToken.trim();

        post(() -> {
            if (listener != null) {
                listener.onSearchStatusChanged(
                        "Connecting to Lichess (" + clampedMinutes + "+" + clampedInc
                                + (rated ? " Rated" : " Casual") + ")..."
                );
            }
        });

        searchExecutor.execute(() -> runEventAndSeekLifecycle(
                gen,
                activeToken,
                signedInUsername == null ? "" : signedInUsername.trim(),
                clampedMinutes,
                clampedInc,
                rated,
                listener
        ));
    }

    /**
     * Runs only POST /api/board/seek without opening a duplicate /api/stream/event stream
     * when LichessChallengeManager already maintains the persistent event stream.
     */
    public void startPoolSeekOnly(
            String accessToken,
            int timeMinutes,
            int incrementSeconds,
            boolean rated,
            MatchListener listener
    ) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            post(() -> {
                if (listener != null) listener.onSearchCanceledOrFailed("Sign in with Lichess first.", false);
            });
            return;
        }
        int clampedMinutes = Math.max(10, timeMinutes);
        int clampedInc = Math.max(0, incrementSeconds);

        cancelSearchInternal(false);
        stopGameStreamOnly();

        final int gen = searchGeneration.incrementAndGet();
        searchCancelled.set(false);
        activeToken = accessToken.trim();

        startSeekRequest(gen, activeToken, clampedMinutes, clampedInc, rated, listener);
    }

    private void runEventAndSeekLifecycle(
            int gen,
            String token,
            String signedInUsername,
            int timeMinutes,
            int incrementSeconds,
            boolean rated,
            MatchListener listener
    ) {
        int backoffAttempt = 0;
        while (!searchCancelled.get() && searchGeneration.get() == gen) {
            Request eventReq = new Request.Builder()
                    .url(BASE_URL + "/api/stream/event")
                    .get()
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/x-ndjson")
                    .build();

            Call eventCall = streamClient.newCall(eventReq);
            activeEventCall = eventCall;

            try (Response response = eventCall.execute()) {
                if (searchCancelled.get() || searchGeneration.get() != gen) return;

                if (response.code() == 429) {
                    long delayMs = computeBackoffMs(backoffAttempt++);
                    post(() -> {
                        if (listener != null) {
                            listener.onSearchStatusChanged(
                                    "Lichess rate limit (429). Retrying in " + (delayMs / 1000L) + "s..."
                            );
                        }
                    });
                    if (!sleepInterruptibly(delayMs, gen)) return;
                    continue;
                }

                if (response.code() == 401) {
                    post(() -> {
                        if (listener != null) {
                            listener.onSearchCanceledOrFailed("Lichess token expired. Please reconnect.", false);
                        }
                    });
                    return;
                }

                if (!response.isSuccessful() || response.body() == null) {
                    String msg = "Lichess event stream failed (" + response.code() + ").";
                    post(() -> {
                        if (listener != null) listener.onSearchCanceledOrFailed(msg, false);
                    });
                    return;
                }

                // Event stream is open: start the blocking Board Seek POST in parallel.
                backoffAttempt = 0;
                startSeekRequest(gen, token, timeMinutes, incrementSeconds, rated, listener);

                BufferedSource source = response.body().source();
                while (!searchCancelled.get() && searchGeneration.get() == gen) {
                    String line = source.readUtf8Line();
                    if (line == null) {
                        break; // Stream closed cleanly or canceled
                    }
                    String trimmed = line.trim();
                    if (trimmed.isEmpty()) {
                        continue; // Skip blank keep-alive lines cleanly
                    }
                    JSONObject event = new JSONObject(trimmed);
                    String type = event.optString("type", "");
                    if ("gameStart".equals(type)) {
                        JSONObject gameObj = event.optJSONObject("game");
                        if (gameObj != null) {
                            String gameId = gameObj.optString("gameId", gameObj.optString("id", "")).trim();
                            if (!gameId.isEmpty()) {
                                cancelSeekCallOnly();
                                searchCancelled.set(true);
                                openGameStream(token, signedInUsername, gameId, listener);
                                return;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                if (searchCancelled.get() || searchGeneration.get() != gen) {
                    return;
                }
                Log.w(TAG, "Event stream error during Lichess search", e);
                long delayMs = computeBackoffMs(backoffAttempt++);
                post(() -> {
                    if (listener != null) {
                        listener.onSearchStatusChanged(
                                "Connection interrupted. Reconnecting in " + (delayMs / 1000L) + "s..."
                        );
                    }
                });
                if (!sleepInterruptibly(delayMs, gen)) return;
            }
        }
    }

    private void startSeekRequest(
            int gen,
            String token,
            int timeMinutes,
            int incrementSeconds,
            boolean rated,
            MatchListener listener
    ) {
        cancelSeekCallOnly();
        seekExecutor.execute(() -> {
            int seekAttempt = 0;
            while (!searchCancelled.get() && searchGeneration.get() == gen) {
                post(() -> {
                    if (listener != null) {
                        listener.onSearchStatusChanged(
                                "Searching " + timeMinutes + "+" + incrementSeconds
                                        + (rated ? " Rated" : " Casual") + " pool on Lichess..."
                        );
                    }
                });

                FormBody seekBody = new FormBody.Builder()
                        .add("rated", rated ? "true" : "false")
                        .add("time", String.valueOf(timeMinutes))
                        .add("increment", String.valueOf(incrementSeconds))
                        .build();

                Request seekReq = new Request.Builder()
                        .url(BASE_URL + "/api/board/seek")
                        .post(seekBody)
                        .header("Authorization", "Bearer " + token)
                        .build();

                Call call = streamClient.newCall(seekReq);
                activeSeekCall = call;

                try (Response response = call.execute()) {
                    if (searchCancelled.get() || searchGeneration.get() != gen) return;

                    if (response.code() == 429) {
                        long delayMs = computeBackoffMs(seekAttempt++);
                        post(() -> {
                            if (listener != null) {
                                listener.onSearchStatusChanged(
                                        "Lichess seek rate-limited (429). Retrying in " + (delayMs / 1000L) + "s..."
                                );
                            }
                        });
                        if (!sleepInterruptibly(delayMs, gen)) return;
                        continue;
                    }

                    if (!response.isSuccessful()) {
                        String bodyStr = response.body() != null ? response.body().string() : "";
                        String errMsg = parseLichessError(
                                bodyStr,
                                "Lichess seek rejected (" + response.code() + "). Try 10+5, 15+10, or 20+0."
                        );
                        searchCancelled.set(true);
                        cancelEventCallOnly();
                        post(() -> {
                            if (listener != null) listener.onSearchCanceledOrFailed(errMsg, false);
                        });
                        return;
                    }

                    // Keep the seek stream open until Lichess matches or cancels it.
                    if (response.body() != null) {
                        BufferedSource source = response.body().source();
                        while (!searchCancelled.get() && searchGeneration.get() == gen) {
                            String line = source.readUtf8Line();
                            if (line == null) break;
                        }
                    }
                    return;
                } catch (Exception e) {
                    if (searchCancelled.get() || searchGeneration.get() != gen) return;
                    Log.w(TAG, "Seek request interrupted", e);
                    long delayMs = computeBackoffMs(seekAttempt++);
                    if (!sleepInterruptibly(delayMs, gen)) return;
                }
            }
        });
    }

    public void openGameStream(
            String token,
            String signedInUsername,
            String gameId,
            MatchListener listener
    ) {
        stopGameStreamOnly();
        final int gen = gameGeneration.incrementAndGet();
        gameStreamStopped.set(false);
        activeGameId = gameId;
        activeToken = token;
        appliedMoveCount = 0;

        gameStreamExecutor.execute(() -> runGameStreamLoop(gen, token, signedInUsername, gameId, listener));
    }

    private void runGameStreamLoop(
            int gen,
            String token,
            String signedInUsername,
            String gameId,
            MatchListener listener
    ) {
        int backoffAttempt = 0;
        boolean emittedGameFull = false;

        while (!gameStreamStopped.get() && gameGeneration.get() == gen) {
            Request req = new Request.Builder()
                    .url(BASE_URL + "/api/board/game/stream/" + gameId)
                    .get()
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/x-ndjson")
                    .build();

            Call call = streamClient.newCall(req);
            activeGameCall = call;

            try (Response response = call.execute()) {
                if (gameStreamStopped.get() || gameGeneration.get() != gen) return;

                if (response.code() == 429) {
                    long delayMs = computeBackoffMs(backoffAttempt++);
                    post(() -> {
                        if (listener != null) {
                            listener.onNonBlockingNotice(
                                    "Lichess rate limit (429). Reconnecting in " + (delayMs / 1000L) + "s..."
                            );
                        }
                    });
                    if (!sleepGameInterruptibly(delayMs, gen)) return;
                    continue;
                }

                if (!response.isSuccessful() || response.body() == null) {
                    String msg = "Could not open Lichess game stream (" + response.code() + ").";
                    post(() -> {
                        if (listener != null) listener.onGameStreamClosed(msg);
                    });
                    return;
                }

                backoffAttempt = 0;
                BufferedSource source = response.body().source();
                while (!gameStreamStopped.get() && gameGeneration.get() == gen) {
                    String line = source.readUtf8Line();
                    if (line == null) {
                        break;
                    }
                    String trimmed = line.trim();
                    if (trimmed.isEmpty()) {
                        continue; // Skip blank keep-alive lines cleanly
                    }

                    JSONObject obj = new JSONObject(trimmed);
                    String type = obj.optString("type", "");
                    if ("gameFull".equals(type)) {
                        GameMetadata meta = parseGameFullMetadata(obj, signedInUsername);
                        JSONObject initialStateJson = obj.optJSONObject("state");
                        GameStateUpdate initialUpdate = parseGameStateUpdate(gameId, initialStateJson, appliedMoveCount);
                        appliedMoveCount += initialUpdate.newMovesUci.size();
                        emittedGameFull = true;
                        post(() -> {
                            if (listener != null) listener.onGameStarted(meta, initialUpdate);
                        });
                        if (initialUpdate.isTerminal) {
                            return;
                        }
                    } else if ("gameState".equals(type)) {
                        GameStateUpdate update = parseGameStateUpdate(gameId, obj, appliedMoveCount);
                        appliedMoveCount += update.newMovesUci.size();
                        post(() -> {
                            if (listener != null) listener.onGameStateUpdated(update);
                        });
                        if (update.isTerminal) {
                            return;
                        }
                    }
                }

                if (gameStreamStopped.get() || gameGeneration.get() != gen) {
                    return;
                }
                if (!emittedGameFull) {
                    post(() -> {
                        if (listener != null) listener.onGameStreamClosed("Lichess game stream ended before start.");
                    });
                    return;
                }
                // Transient EOF during active game: reconnect gently
                long delayMs = computeBackoffMs(backoffAttempt++);
                if (!sleepGameInterruptibly(delayMs, gen)) return;
            } catch (Exception e) {
                if (gameStreamStopped.get() || gameGeneration.get() != gen) return;
                Log.w(TAG, "Game stream error", e);
                long delayMs = computeBackoffMs(backoffAttempt++);
                post(() -> {
                    if (listener != null) {
                        listener.onNonBlockingNotice(
                                "Lichess connection interrupted. Reconnecting in " + (delayMs / 1000L) + "s..."
                        );
                    }
                });
                if (!sleepGameInterruptibly(delayMs, gen)) return;
            }
        }
    }

    public void sendMove(String gameId, String uci, ActionCallback callback) {
        postBoardAction(BASE_URL + "/api/board/game/" + gameId + "/move/" + uci, callback);
    }

    public void resignGame(String gameId, ActionCallback callback) {
        postBoardAction(BASE_URL + "/api/board/game/" + gameId + "/resign", callback);
    }

    public void abortGame(String gameId, ActionCallback callback) {
        postBoardAction(BASE_URL + "/api/board/game/" + gameId + "/abort", callback);
    }

    public void offerOrAcceptDraw(String gameId, ActionCallback callback) {
        postBoardAction(BASE_URL + "/api/board/game/" + gameId + "/draw/yes", callback);
    }

    private void postBoardAction(String url, ActionCallback callback) {
        String token = activeToken;
        if (token == null || token.isEmpty()) {
            post(() -> {
                if (callback != null) callback.onResult(false, "Missing Lichess session token.");
            });
            return;
        }
        actionExecutor.execute(() -> {
            int attempts = 0;
            while (attempts < 3) {
                Request req = new Request.Builder()
                        .url(url)
                        .post(EMPTY_BODY)
                        .header("Authorization", "Bearer " + token)
                        .build();
                try (Response resp = actionClient.newCall(req).execute()) {
                    if (resp.code() == 429) {
                        long waitMs = computeBackoffMs(attempts++);
                        try {
                            Thread.sleep(waitMs);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                        continue;
                    }
                    String body = resp.body() != null ? resp.body().string() : "";
                    if (resp.isSuccessful()) {
                        post(() -> {
                            if (callback != null) callback.onResult(true, "");
                        });
                        return;
                    }
                    String err = parseLichessError(body, "Lichess rejected action (" + resp.code() + ").");
                    post(() -> {
                        if (callback != null) callback.onResult(false, err);
                    });
                    return;
                } catch (Exception e) {
                    Log.w(TAG, "Lichess board action failed: " + url, e);
                    post(() -> {
                        if (callback != null) callback.onResult(false, "Network error sending Lichess action.");
                    });
                    return;
                }
            }
            post(() -> {
                if (callback != null) callback.onResult(false, "Rate limited by Lichess (429). Please retry.");
            });
        });
    }

    public void cancelSearch() {
        cancelSearchInternal(true);
    }

    private void cancelSearchInternal(boolean bumpGeneration) {
        searchCancelled.set(true);
        if (bumpGeneration) {
            searchGeneration.incrementAndGet();
        }
        cancelSeekCallOnly();
        cancelEventCallOnly();
    }

    public void stopGameStreamOnly() {
        gameStreamStopped.set(true);
        gameGeneration.incrementAndGet();
        activeGameId = null;
        appliedMoveCount = 0;
        Call call = activeGameCall;
        activeGameCall = null;
        if (call != null) {
            call.cancel();
        }
    }

    public void stopAll() {
        cancelSearchInternal(true);
        stopGameStreamOnly();
    }

    private void cancelEventCallOnly() {
        Call call = activeEventCall;
        activeEventCall = null;
        if (call != null) {
            call.cancel();
        }
    }

    private void cancelSeekCallOnly() {
        Call call = activeSeekCall;
        activeSeekCall = null;
        if (call != null) {
            call.cancel();
        }
    }

    private boolean sleepInterruptibly(long ms, int expectedGen) {
        try {
            long end = System.currentTimeMillis() + ms;
            while (System.currentTimeMillis() < end) {
                if (searchCancelled.get() || searchGeneration.get() != expectedGen) return false;
                Thread.sleep(Math.min(200L, Math.max(20L, end - System.currentTimeMillis())));
            }
            return !searchCancelled.get() && searchGeneration.get() == expectedGen;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private boolean sleepGameInterruptibly(long ms, int expectedGen) {
        try {
            long end = System.currentTimeMillis() + ms;
            while (System.currentTimeMillis() < end) {
                if (gameStreamStopped.get() || gameGeneration.get() != expectedGen) return false;
                Thread.sleep(Math.min(200L, Math.max(20L, end - System.currentTimeMillis())));
            }
            return !gameStreamStopped.get() && gameGeneration.get() == expectedGen;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void post(Runnable runnable) {
        mainHandler.post(runnable);
    }

    public static long computeBackoffMs(int attempt) {
        int clamped = Math.max(0, Math.min(attempt, 4));
        return Math.min(60_000L, 5_000L * (1L << clamped));
    }

    private static GameMetadata parseGameFullMetadata(JSONObject gameFull, String signedInUsername) {
        String id = gameFull.optString("id", "").trim();
        JSONObject whiteObj = gameFull.optJSONObject("white");
        JSONObject blackObj = gameFull.optJSONObject("black");

        String whiteId = whiteObj != null ? whiteObj.optString("id", "").trim() : "";
        String blackId = blackObj != null ? blackObj.optString("id", "").trim() : "";
        String whiteName = whiteObj != null
                ? whiteObj.optString("name", whiteId.isEmpty() ? "White" : whiteId)
                : "White";
        String blackName = blackObj != null
                ? blackObj.optString("name", blackId.isEmpty() ? "Black" : blackId)
                : "Black";
        int whiteRating = whiteObj != null ? whiteObj.optInt("rating", 0) : 0;
        int blackRating = blackObj != null ? blackObj.optInt("rating", 0) : 0;

        boolean localWhite = true;
        if (signedInUsername != null && !signedInUsername.isEmpty()) {
            if (blackId.equalsIgnoreCase(signedInUsername) || blackName.equalsIgnoreCase(signedInUsername)) {
                localWhite = false;
            } else if (whiteId.equalsIgnoreCase(signedInUsername) || whiteName.equalsIgnoreCase(signedInUsername)) {
                localWhite = true;
            }
        }

        boolean rated = gameFull.optBoolean("rated", false);
        String speed = gameFull.optString("speed", "rapid");
        String initialFen = gameFull.optString("initialFen", "startpos");

        return new GameMetadata(
                id,
                localWhite,
                whiteName,
                blackName,
                whiteRating,
                blackRating,
                rated,
                speed,
                initialFen
        );
    }

    private static GameStateUpdate parseGameStateUpdate(
            String gameId,
            JSONObject stateObj,
            int alreadyAppliedMoves
    ) {
        if (stateObj == null) {
            return new GameStateUpdate(gameId, "", Collections.emptyList(), 0L, 0L, "started", "", false, false);
        }
        String moves = stateObj.optString("moves", "");
        List<String> newMoves = extractNewUciMoves(moves, alreadyAppliedMoves);
        long wtime = stateObj.optLong("wtime", 0L);
        long btime = stateObj.optLong("btime", 0L);
        String status = stateObj.optString("status", "started");
        String winner = stateObj.optString("winner", "");
        boolean wdraw = stateObj.optBoolean("wdraw", false);
        boolean bdraw = stateObj.optBoolean("bdraw", false);
        return new GameStateUpdate(gameId, moves, newMoves, wtime, btime, status, winner, wdraw, bdraw);
    }

    /**
     * Given the full cumulative UCI move string from Lichess and the count of moves already
     * applied to the local board, returns only the new UCI moves strictly beyond that count.
     */
    public static List<String> extractNewUciMoves(String cumulativeMoves, int alreadyAppliedCount) {
        List<String> allMoves = LocalHistoryDb.parseUciMoves(cumulativeMoves);
        int start = Math.max(0, alreadyAppliedCount);
        if (start >= allMoves.size()) {
            return Collections.emptyList();
        }
        return new ArrayList<>(allMoves.subList(start, allMoves.size()));
    }

    public static boolean isTerminalLichessStatus(String status) {
        if (status == null) return false;
        String s = status.trim().toLowerCase(Locale.ROOT);
        return !s.isEmpty() && !"created".equals(s) && !"started".equals(s);
    }

    public static String mapLichessOutcomeToResult(String status, String winner) {
        String w = winner == null ? "" : winner.trim().toLowerCase(Locale.ROOT);
        if ("white".equals(w)) return "1-0";
        if ("black".equals(w)) return "0-1";
        return "1/2-1/2";
    }

    public static String describeLichessStatus(String status, String winner) {
        String s = status == null ? "" : status.trim().toLowerCase(Locale.ROOT);
        String w = winner == null ? "" : winner.trim().toLowerCase(Locale.ROOT);
        String winLabel = "white".equals(w) ? "White" : ("black".equals(w) ? "Black" : "");
        switch (s) {
            case "mate":
                return winLabel.isEmpty() ? "Checkmate" : ("Checkmate! " + winLabel + " wins");
            case "resign":
                return winLabel.isEmpty() ? "Game resigned" : (winLabel + " wins by resignation");
            case "outoftime":
            case "timeout":
                return winLabel.isEmpty() ? "Time out" : (winLabel + " wins on time");
            case "stalemate":
                return "Draw by stalemate";
            case "draw":
                return "Game drawn";
            case "abort":
                return "Game aborted";
            case "nostart":
                return "Game aborted (no moves played)";
            case "cheat":
                return winLabel.isEmpty() ? "Game terminated" : (winLabel + " wins");
            default:
                return winLabel.isEmpty() ? "Game ended (" + s + ")" : (winLabel + " wins (" + s + ")");
        }
    }

    private static String parseLichessError(String body, String fallback) {
        try {
            if (body != null && !body.trim().isEmpty()) {
                JSONObject obj = new JSONObject(body);
                String err = obj.optString("error", "").trim();
                if (!err.isEmpty()) return err;
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}
