package com.example.chessera;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONObject;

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
 * Handles Lichess direct challenges (keepAliveStream=true), persistent NDJSON
 * /api/stream/event notifications (challenge, challengeCanceled, challengeDeclined, gameStart),
 * accept/decline/cancel calls, HTTP 429 cooldowns, and local Android notifications.
 */
public class LichessChallengeManager {

    private static final String TAG = "LichessChallengeManager";
    private static final String BASE_URL = "https://lichess.org";
    private static final String CHANNEL_ID = "lichess_invites";
    private static final int NOTIFICATION_ID = 4107;
    private static final long RATE_LIMIT_COOLDOWN_MS = 60_000L;
    private static final RequestBody EMPTY_BODY = RequestBody.create(new byte[0], null);

    public static final class TimeControlPreset {
        public final String label;
        public final int clockLimitSeconds;
        public final int clockIncrementSeconds;

        public TimeControlPreset(String label, int clockLimitSeconds, int clockIncrementSeconds) {
            this.label = label;
            this.clockLimitSeconds = clockLimitSeconds;
            this.clockIncrementSeconds = clockIncrementSeconds;
        }
    }

    public static final TimeControlPreset[] DIRECT_TIME_CONTROLS = new TimeControlPreset[] {
            new TimeControlPreset("3+2", 180, 2),
            new TimeControlPreset("5+0", 300, 0),
            new TimeControlPreset("5+3", 300, 3),
            new TimeControlPreset("10+0", 600, 0),
            new TimeControlPreset("10+5", 600, 5),
            new TimeControlPreset("15+10", 900, 10),
            new TimeControlPreset("30+0", 1800, 0)
    };

    public static final class IncomingChallenge {
        public final String id;
        public final String challengerUsername;
        public final int challengerRating;
        public final int clockLimitSeconds;
        public final int clockIncrementSeconds;
        public final String timeControlLabel;
        public final boolean rated;
        public final String color;
        public final String speed;
        public final String variant;

        public IncomingChallenge(
                String id,
                String challengerUsername,
                int challengerRating,
                int clockLimitSeconds,
                int clockIncrementSeconds,
                String timeControlLabel,
                boolean rated,
                String color,
                String speed,
                String variant
        ) {
            this.id = id;
            this.challengerUsername = challengerUsername;
            this.challengerRating = challengerRating;
            this.clockLimitSeconds = clockLimitSeconds;
            this.clockIncrementSeconds = clockIncrementSeconds;
            this.timeControlLabel = timeControlLabel;
            this.rated = rated;
            this.color = color;
            this.speed = speed;
            this.variant = variant;
        }
    }

    public interface EventStreamListener {
        void onIncomingChallenge(IncomingChallenge challenge);
        void onChallengeCanceled(String challengeId);
        void onChallengeDeclined(String challengeId, String reason);
        void onGameStart(String gameId);
        void onStreamStatusNotice(String notice);
        void onAuthExpired();
    }

    public interface OutgoingChallengeListener {
        void onChallengeWaiting(String challengeId, String opponentUsername);
        void onChallengeAcceptedOrStarted();
        void onChallengeFailedOrEnded(String message);
    }

    public interface ActionCallback {
        void onResult(boolean success, String message);
    }

    private final OkHttpClient streamClient;
    private final OkHttpClient actionClient;
    private final ExecutorService eventExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService outgoingExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService actionExecutor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final AtomicBoolean eventStopped = new AtomicBoolean(true);
    private final AtomicInteger eventGeneration = new AtomicInteger(0);
    private volatile Call activeEventCall;

    private final AtomicInteger outgoingGeneration = new AtomicInteger(0);
    private volatile Call activeOutgoingCall;

    public LichessChallengeManager() {
        this.streamClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.SECONDS) // Required for persistent NDJSON streams & keepAliveStream
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
        this.actionClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    public void startEventStream(String accessToken, String signedInUsername, EventStreamListener listener) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            return;
        }
        stopEventStream();
        final int gen = eventGeneration.incrementAndGet();
        eventStopped.set(false);
        final String token = accessToken.trim();
        final String selfUser = signedInUsername == null ? "" : signedInUsername.trim();

        eventExecutor.execute(() -> runEventLoop(gen, token, selfUser, listener));
    }

    public void stopEventStream() {
        eventStopped.set(true);
        eventGeneration.incrementAndGet();
        Call call = activeEventCall;
        activeEventCall = null;
        if (call != null) {
            call.cancel();
        }
    }

    private void runEventLoop(int gen, String token, String selfUser, EventStreamListener listener) {
        int backoffAttempt = 0;
        while (!eventStopped.get() && eventGeneration.get() == gen) {
            Request req = new Request.Builder()
                    .url(BASE_URL + "/api/stream/event")
                    .get()
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/x-ndjson")
                    .build();

            Call call = streamClient.newCall(req);
            activeEventCall = call;

            try (Response resp = call.execute()) {
                if (eventStopped.get() || eventGeneration.get() != gen) return;

                if (resp.code() == 429) {
                    post(() -> {
                        if (listener != null) {
                            listener.onStreamStatusNotice("Lichess rate limit (429). Cooling down 60s...");
                        }
                    });
                    if (!sleepInterruptibly(RATE_LIMIT_COOLDOWN_MS, gen)) return;
                    continue;
                }

                if (resp.code() == 401) {
                    eventStopped.set(true);
                    post(() -> {
                        if (listener != null) listener.onAuthExpired();
                    });
                    return;
                }

                if (!resp.isSuccessful() || resp.body() == null) {
                    long delayMs = computeBackoffMs(backoffAttempt++);
                    if (!sleepInterruptibly(delayMs, gen)) return;
                    continue;
                }

                backoffAttempt = 0;
                BufferedSource source = resp.body().source();
                while (!eventStopped.get() && eventGeneration.get() == gen) {
                    String line = source.readUtf8Line();
                    if (line == null) break;
                    String trimmed = line.trim();
                    if (trimmed.isEmpty()) continue; // Skip blank keep-alive lines

                    JSONObject event = new JSONObject(trimmed);
                    String type = event.optString("type", "");
                    switch (type) {
                        case "challenge": {
                            IncomingChallenge challenge = parseIncomingChallenge(event, selfUser);
                            if (challenge != null) {
                                post(() -> {
                                    if (listener != null) listener.onIncomingChallenge(challenge);
                                });
                            }
                            break;
                        }
                        case "challengeCanceled": {
                            JSONObject ch = event.optJSONObject("challenge");
                            String cid = ch != null ? ch.optString("id", "").trim() : "";
                            if (!cid.isEmpty()) {
                                post(() -> {
                                    if (listener != null) listener.onChallengeCanceled(cid);
                                });
                            }
                            break;
                        }
                        case "challengeDeclined": {
                            JSONObject ch = event.optJSONObject("challenge");
                            String cid = ch != null ? ch.optString("id", "").trim() : "";
                            String reason = ch != null ? ch.optString("declineReason", "Declined") : "Declined";
                            if (!cid.isEmpty()) {
                                post(() -> {
                                    if (listener != null) listener.onChallengeDeclined(cid, reason);
                                });
                            }
                            break;
                        }
                        case "gameStart": {
                            JSONObject gameObj = event.optJSONObject("game");
                            if (gameObj != null) {
                                String gameId = gameObj.optString("gameId", gameObj.optString("id", "")).trim();
                                if (!gameId.isEmpty()) {
                                    post(() -> {
                                        if (listener != null) listener.onGameStart(gameId);
                                    });
                                }
                            }
                            break;
                        }
                        default:
                            break;
                    }
                }
            } catch (Exception e) {
                if (eventStopped.get() || eventGeneration.get() != gen) return;
                Log.w(TAG, "Persistent event stream interrupted, backing off", e);
                long delayMs = computeBackoffMs(backoffAttempt++);
                if (!sleepInterruptibly(delayMs, gen)) return;
            }
        }
    }

    public void sendDirectChallenge(
            String accessToken,
            String myUsername,
            String targetUsername,
            int clockLimitSeconds,
            int clockIncrementSeconds,
            String color,
            boolean rated,
            OutgoingChallengeListener listener
    ) {
        String cleanTarget = LichessFriendManager.cleanUsername(targetUsername);
        String cleanSelf = LichessFriendManager.cleanUsername(myUsername);
        if (accessToken == null || accessToken.trim().isEmpty()) {
            post(() -> {
                if (listener != null) listener.onChallengeFailedOrEnded("Connect Lichess first.");
            });
            return;
        }
        if (cleanTarget.isEmpty()) {
            post(() -> {
                if (listener != null) listener.onChallengeFailedOrEnded("Enter a valid Lichess username.");
            });
            return;
        }
        if (!cleanSelf.isEmpty() && cleanTarget.equalsIgnoreCase(cleanSelf)) {
            post(() -> {
                if (listener != null) listener.onChallengeFailedOrEnded("Cannot challenge your own Lichess account.");
            });
            return;
        }

        cancelOutgoingStreamOnly();
        final int gen = outgoingGeneration.incrementAndGet();
        final String token = accessToken.trim();
        final String normalizedColor = normalizeChallengeColor(color);
        final int clampedLimit = Math.max(60, clockLimitSeconds);
        final int clampedInc = Math.max(0, clockIncrementSeconds);

        outgoingExecutor.execute(() -> {
            FormBody body = new FormBody.Builder()
                    .add("rated", rated ? "true" : "false")
                    .add("clock.limit", String.valueOf(clampedLimit))
                    .add("clock.increment", String.valueOf(clampedInc))
                    .add("color", normalizedColor)
                    .add("variant", "standard")
                    .add("keepAliveStream", "true")
                    .build();

            Request req = new Request.Builder()
                    .url(BASE_URL + "/api/challenge/" + cleanTarget)
                    .post(body)
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/x-ndjson")
                    .build();

            Call call = streamClient.newCall(req);
            activeOutgoingCall = call;

            String waitingChallengeId = "";
            boolean sawWaiting = false;
            try (Response resp = call.execute()) {
                if (outgoingGeneration.get() != gen) return;

                if (!resp.isSuccessful() || resp.body() == null) {
                    String bodyStr = resp.body() != null ? resp.body().string() : "";
                    String errMsg;
                    if (resp.code() == 404) {
                        errMsg = "User '" + cleanTarget + "' was not found on Lichess.";
                    } else if (resp.code() == 403) {
                        errMsg = "Missing challenge:write permission. Tap Reconnect Lichess.";
                    } else if (resp.code() == 429) {
                        errMsg = "Rate limited by Lichess (429). Wait a moment and retry.";
                    } else {
                        errMsg = parseErrorMessage(bodyStr, "Challenge rejected (" + resp.code() + ").");
                    }
                    post(() -> {
                        if (listener != null) listener.onChallengeFailedOrEnded(errMsg);
                    });
                    return;
                }

                BufferedSource source = resp.body().source();
                while (outgoingGeneration.get() == gen) {
                    String line = source.readUtf8Line();
                    if (line == null) break;
                    String trimmed = line.trim();
                    if (trimmed.isEmpty()) continue;

                    JSONObject obj = new JSONObject(trimmed);
                    JSONObject chObj = obj.optJSONObject("challenge");
                    if (waitingChallengeId.isEmpty()) {
                        waitingChallengeId = (chObj != null ? chObj.optString("id", "") : obj.optString("id", "")).trim();
                        if (!waitingChallengeId.isEmpty() && !sawWaiting) {
                            sawWaiting = true;
                            final String cidFinal = waitingChallengeId;
                            post(() -> {
                                if (listener != null) listener.onChallengeWaiting(cidFinal, cleanTarget);
                            });
                        }
                    }

                    String doneState = obj.optString("done", "").trim().toLowerCase(Locale.ROOT);
                    if ("accepted".equals(doneState)) {
                        post(() -> {
                            if (listener != null) listener.onChallengeAcceptedOrStarted();
                        });
                        return;
                    } else if ("declined".equals(doneState)) {
                        post(() -> {
                            if (listener != null) listener.onChallengeFailedOrEnded(cleanTarget + " declined the challenge.");
                        });
                        return;
                    } else if ("canceled".equals(doneState)) {
                        post(() -> {
                            if (listener != null) listener.onChallengeFailedOrEnded("Challenge canceled.");
                        });
                        return;
                    }
                }
            } catch (Exception e) {
                if (outgoingGeneration.get() != gen) return;
                Log.w(TAG, "Outgoing keepAlive challenge stream ended", e);
                post(() -> {
                    if (listener != null) listener.onChallengeFailedOrEnded("Challenge connection interrupted.");
                });
            }
        });
    }

    public void acceptChallenge(String accessToken, String challengeId, ActionCallback callback) {
        postChallengeAction(
                accessToken,
                BASE_URL + "/api/challenge/" + challengeId + "/accept",
                EMPTY_BODY,
                "Accepted challenge",
                callback
        );
    }

    public void declineChallenge(String accessToken, String challengeId, ActionCallback callback) {
        FormBody body = new FormBody.Builder()
                .add("reason", "generic")
                .build();
        postChallengeAction(
                accessToken,
                BASE_URL + "/api/challenge/" + challengeId + "/decline",
                body,
                "Challenge declined",
                callback
        );
    }

    public void cancelChallenge(String accessToken, String challengeId, ActionCallback callback) {
        cancelOutgoingStreamOnly();
        if (challengeId == null || challengeId.trim().isEmpty()) {
            post(() -> {
                if (callback != null) callback.onResult(true, "Canceled.");
            });
            return;
        }
        postChallengeAction(
                accessToken,
                BASE_URL + "/api/challenge/" + challengeId.trim() + "/cancel",
                EMPTY_BODY,
                "Challenge canceled",
                callback
        );
    }

    public void cancelOutgoingStreamOnly() {
        outgoingGeneration.incrementAndGet();
        Call call = activeOutgoingCall;
        activeOutgoingCall = null;
        if (call != null) {
            call.cancel();
        }
    }

    private void postChallengeAction(
            String accessToken,
            String url,
            RequestBody body,
            String successMsg,
            ActionCallback callback
    ) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            post(() -> {
                if (callback != null) callback.onResult(false, "Connect Lichess first.");
            });
            return;
        }
        final String token = accessToken.trim();
        actionExecutor.execute(() -> {
            Request req = new Request.Builder()
                    .url(url)
                    .post(body)
                    .header("Authorization", "Bearer " + token)
                    .build();
            try (Response resp = actionClient.newCall(req).execute()) {
                if (resp.isSuccessful()) {
                    post(() -> {
                        if (callback != null) callback.onResult(true, successMsg);
                    });
                    return;
                }
                String bodyStr = resp.body() != null ? resp.body().string() : "";
                String err = resp.code() == 403
                        ? "Missing challenge:write permission. Tap Reconnect Lichess."
                        : parseErrorMessage(bodyStr, "Action failed (" + resp.code() + ").");
                post(() -> {
                    if (callback != null) callback.onResult(false, err);
                });
            } catch (Exception e) {
                Log.w(TAG, "Challenge action failed: " + url, e);
                post(() -> {
                    if (callback != null) callback.onResult(false, "Network error reaching Lichess.");
                });
            }
        });
    }

    public static void showIncomingInviteNotification(Context context, IncomingChallenge invite) {
        if (context == null || invite == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Lichess Game Invites",
                    NotificationManager.IMPORTANCE_HIGH
            );
            ch.setDescription("Live incoming chess challenges from Lichess friends");
            nm.createNotificationChannel(ch);
        }

        Intent launchIntent = new Intent(context, MainActivity.class);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String title = "Chess Challenge from " + invite.challengerUsername;
        String text = invite.timeControlLabel
                + (invite.rated ? " Rated" : " Casual")
                + (invite.challengerRating > 0 ? (" • " + invite.challengerRating) : "");

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setAutoCancel(true)
                .setContentIntent(pi);

        nm.notify(NOTIFICATION_ID, builder.build());
    }

    public static void dismissIncomingInviteNotification(Context context) {
        if (context == null) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIFICATION_ID);
        }
    }

    public static IncomingChallenge parseIncomingChallenge(JSONObject eventJson, String signedInUsername) {
        if (eventJson == null) return null;
        JSONObject ch = eventJson.optJSONObject("challenge");
        if (ch == null) return null;

        String direction = ch.optString("direction", "").trim().toLowerCase(Locale.ROOT);
        if ("out".equals(direction)) {
            return null;
        }

        JSONObject challenger = ch.optJSONObject("challenger");
        String challengerId = challenger != null ? challenger.optString("id", "").trim() : "";
        String challengerName = challenger != null
                ? challenger.optString("name", challengerId)
                : "";
        if (challengerName.isEmpty()) return null;

        if (signedInUsername != null && !signedInUsername.trim().isEmpty()) {
            String selfClean = LichessFriendManager.cleanUsername(signedInUsername);
            if (challengerId.equalsIgnoreCase(selfClean) || challengerName.equalsIgnoreCase(selfClean)) {
                return null; // Ignore our own outgoing challenge echoed on /api/stream/event
            }
        }

        String id = ch.optString("id", "").trim();
        if (id.isEmpty()) return null;

        int rating = challenger != null ? challenger.optInt("rating", 0) : 0;
        JSONObject timeCtrl = ch.optJSONObject("timeControl");
        int limitSec = timeCtrl != null ? timeCtrl.optInt("limit", 600) : 600;
        int incSec = timeCtrl != null ? timeCtrl.optInt("increment", 0) : 0;
        String showLabel = timeCtrl != null ? timeCtrl.optString("show", "").trim() : "";
        if (showLabel.isEmpty()) {
            showLabel = (limitSec / 60) + "+" + incSec;
        }

        boolean rated = ch.optBoolean("rated", false);
        String color = ch.optString("color", "random");
        String speed = ch.optString("speed", "rapid");
        JSONObject variantObj = ch.optJSONObject("variant");
        String variant = variantObj != null ? variantObj.optString("key", "standard") : "standard";

        return new IncomingChallenge(
                id,
                challengerName,
                rating,
                limitSec,
                incSec,
                showLabel,
                rated,
                color,
                speed,
                variant
        );
    }

    public static String normalizeChallengeColor(String color) {
        if (color == null) return "random";
        String lower = color.trim().toLowerCase(Locale.ROOT);
        if ("white".equals(lower)) return "white";
        if ("black".equals(lower)) return "black";
        return "random";
    }

    public static long computeBackoffMs(int attempt) {
        int clamped = Math.max(0, Math.min(attempt, 4));
        return Math.min(RATE_LIMIT_COOLDOWN_MS, 4_000L * (1L << clamped));
    }

    private boolean sleepInterruptibly(long ms, int expectedGen) {
        try {
            long end = System.currentTimeMillis() + ms;
            while (System.currentTimeMillis() < end) {
                if (eventStopped.get() || eventGeneration.get() != expectedGen) return false;
                Thread.sleep(Math.min(250L, Math.max(25L, end - System.currentTimeMillis())));
            }
            return !eventStopped.get() && eventGeneration.get() == expectedGen;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static String parseErrorMessage(String body, String fallback) {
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

    private void post(Runnable r) {
        mainHandler.post(r);
    }
}
