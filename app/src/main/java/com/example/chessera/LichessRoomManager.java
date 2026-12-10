package com.example.chessera;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Provides App-to-App Room Code multiplayer (CH-... deep links & Lichess challenge handshake)
 * as well as Open Web Link challenges (POST /api/challenge/open) so friends can play even
 * without Chessera installed.
 */
public class LichessRoomManager {

    private static final String TAG = "LichessRoomManager";
    private static final String BASE_URL = "https://lichess.org";
    public static final String ROOM_PREFIX = "CH-";

    public static final class RoomPayload {
        public final String hostUsername;
        public final int clockLimitSeconds;
        public final int clockIncrementSeconds;
        public final String hostColor;
        public final boolean rated;
        public final String roomCode;
        public final String deepLinkUri;

        public RoomPayload(
                String hostUsername,
                int clockLimitSeconds,
                int clockIncrementSeconds,
                String hostColor,
                boolean rated,
                String roomCode,
                String deepLinkUri
        ) {
            this.hostUsername = hostUsername;
            this.clockLimitSeconds = clockLimitSeconds;
            this.clockIncrementSeconds = clockIncrementSeconds;
            this.hostColor = hostColor;
            this.rated = rated;
            this.roomCode = roomCode;
            this.deepLinkUri = deepLinkUri;
        }

        public String timeControlLabel() {
            return (clockLimitSeconds / 60) + "+" + clockIncrementSeconds;
        }
    }

    public static final class OpenChallengeResult {
        public final String challengeId;
        public final String url;
        public final String urlWhite;
        public final String urlBlack;

        public OpenChallengeResult(String challengeId, String url, String urlWhite, String urlBlack) {
            this.challengeId = challengeId;
            this.url = url;
            this.urlWhite = urlWhite;
            this.urlBlack = urlBlack;
        }
    }

    public interface OpenChallengeCallback {
        void onCreated(OpenChallengeResult result);
        void onError(String message);
    }

    private final OkHttpClient client;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public LichessRoomManager() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    public void createOpenChallenge(
            String accessToken,
            int clockLimitSeconds,
            int clockIncrementSeconds,
            OpenChallengeCallback callback
    ) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            post(() -> {
                if (callback != null) callback.onError("Connect Lichess first.");
            });
            return;
        }
        final String token = accessToken.trim();
        final int clampedLimit = Math.max(60, clockLimitSeconds);
        final int clampedInc = Math.max(0, clockIncrementSeconds);

        executor.execute(() -> {
            FormBody body = new FormBody.Builder()
                    .add("clock.limit", String.valueOf(clampedLimit))
                    .add("clock.increment", String.valueOf(clampedInc))
                    .add("rated", "false")
                    .add("variant", "standard")
                    .build();

            Request req = new Request.Builder()
                    .url(BASE_URL + "/api/challenge/open")
                    .post(body)
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/json")
                    .build();

            try (Response resp = client.newCall(req).execute()) {
                String respStr = resp.body() != null ? resp.body().string() : "";
                if (!resp.isSuccessful()) {
                    String err = resp.code() == 429
                            ? "Rate limited by Lichess (429). Try again shortly."
                            : parseError(respStr, "Failed to create open challenge (" + resp.code() + ").");
                    post(() -> {
                        if (callback != null) callback.onError(err);
                    });
                    return;
                }

                JSONObject json = new JSONObject(respStr);
                JSONObject challengeObj = json.optJSONObject("challenge");
                String id = challengeObj != null
                        ? challengeObj.optString("id", json.optString("id", ""))
                        : json.optString("id", "");
                String baseUrl = challengeObj != null
                        ? challengeObj.optString("url", json.optString("url", ""))
                        : json.optString("url", "");
                if (baseUrl.isEmpty() && !id.isEmpty()) {
                    baseUrl = BASE_URL + "/" + id;
                }
                String urlWhite = json.optString("urlWhite", baseUrl);
                String urlBlack = json.optString("urlBlack", baseUrl);

                OpenChallengeResult result = new OpenChallengeResult(id, baseUrl, urlWhite, urlBlack);
                post(() -> {
                    if (callback != null) callback.onCreated(result);
                });
            } catch (Exception e) {
                Log.w(TAG, "Failed creating /api/challenge/open", e);
                post(() -> {
                    if (callback != null) callback.onError("Network error creating open challenge.");
                });
            }
        });
    }

    public static RoomPayload encodeRoomCode(
            String hostUsername,
            int clockLimitSeconds,
            int clockIncrementSeconds,
            String hostColor,
            boolean rated
    ) {
        String cleanHost = LichessFriendManager.cleanUsername(hostUsername);
        if (cleanHost.isEmpty()) {
            throw new IllegalArgumentException("Host Lichess username is required.");
        }
        int clampedLimit = Math.max(60, clockLimitSeconds);
        int clampedInc = Math.max(0, clockIncrementSeconds);
        String normalizedColor = LichessChallengeManager.normalizeChallengeColor(hostColor);

        String rawPayload = cleanHost + "|"
                + clampedLimit + "|"
                + clampedInc + "|"
                + normalizedColor + "|"
                + (rated ? "1" : "0");
        String code = ROOM_PREFIX + LichessAuthManager.encodeBase64UrlNoPadding(
                rawPayload.getBytes(StandardCharsets.UTF_8)
        );
        String deepLink = buildDeepLink(code);
        return new RoomPayload(cleanHost, clampedLimit, clampedInc, normalizedColor, rated, code, deepLink);
    }

    public static RoomPayload decodeRoomCode(String rawInput) {
        if (rawInput == null) return null;
        String candidate = rawInput.trim();
        if (candidate.isEmpty()) return null;

        // Support pasting full share text or io.github.tarunme.chessera://room?code=CH-...
        int codeQueryIdx = candidate.indexOf("code=");
        if (codeQueryIdx >= 0) {
            String after = candidate.substring(codeQueryIdx + 5);
            int ampIdx = after.indexOf('&');
            if (ampIdx >= 0) after = after.substring(0, ampIdx);
            int spaceIdx = after.indexOf(' ');
            if (spaceIdx >= 0) after = after.substring(0, spaceIdx);
            candidate = after.trim();
        }
        int prefixIdx = candidate.indexOf(ROOM_PREFIX);
        if (prefixIdx > 0) {
            candidate = candidate.substring(prefixIdx).trim();
        }
        int spaceAfter = candidate.indexOf(' ');
        if (spaceAfter > 0) {
            candidate = candidate.substring(0, spaceAfter).trim();
        }
        int newlineAfter = candidate.indexOf('\n');
        if (newlineAfter > 0) {
            candidate = candidate.substring(0, newlineAfter).trim();
        }

        if (!candidate.startsWith(ROOM_PREFIX)) {
            return null;
        }
        String encodedPart = candidate.substring(ROOM_PREFIX.length()).trim();
        if (encodedPart.isEmpty()) return null;

        try {
            byte[] decodedBytes = decodeBase64Url(encodedPart);
            if (decodedBytes == null) return null;
            String decoded = new String(decodedBytes, StandardCharsets.UTF_8);
            String[] parts = decoded.split("\\|");
            if (parts.length != 5) return null;

            String host = LichessFriendManager.cleanUsername(parts[0]);
            int limit = Integer.parseInt(parts[1]);
            int inc = Integer.parseInt(parts[2]);
            String hostColor = LichessChallengeManager.normalizeChallengeColor(parts[3]);
            boolean rated = "1".equals(parts[4]) || "true".equalsIgnoreCase(parts[4]);

            if (host.isEmpty() || limit < 60 || inc < 0) return null;
            return new RoomPayload(host, limit, inc, hostColor, rated, candidate, buildDeepLink(candidate));
        } catch (Exception e) {
            return null;
        }
    }

    public static String buildDeepLink(String roomCode) {
        return LichessAuthManager.REDIRECT_SCHEME + "://" + LichessAuthManager.ROOM_HOST + "?code=" + roomCode;
    }

    /**
     * Inverts host color so the joining friend's challenge assigns the requested side to the host.
     */
    public static String invertColorForJoiner(String hostColor) {
        String normalized = LichessChallengeManager.normalizeChallengeColor(hostColor);
        if ("white".equals(normalized)) return "black";
        if ("black".equals(normalized)) return "white";
        return "random";
    }

    public static boolean matchesHostedRoom(
            RoomPayload hostedRoom,
            LichessChallengeManager.IncomingChallenge challenge
    ) {
        if (hostedRoom == null || challenge == null) return false;
        if (challenge.challengerUsername.equalsIgnoreCase(hostedRoom.hostUsername)) return false;
        return challenge.clockLimitSeconds == hostedRoom.clockLimitSeconds
                && challenge.clockIncrementSeconds == hostedRoom.clockIncrementSeconds
                && challenge.rated == hostedRoom.rated;
    }

    /**
     * Pure-Java RFC 4648 Base64URL decoder without padding, safe for Android API 24+ and JVM tests.
     */
    public static byte[] decodeBase64Url(String str) {
        if (str == null || str.isEmpty()) return null;
        int len = str.length();
        while (len > 0 && str.charAt(len - 1) == '=') {
            len--;
        }
        int outLen = (len * 3) / 4;
        byte[] out = new byte[outLen];
        int outIdx = 0;
        int buffer = 0;
        int bitsLeft = 0;
        for (int i = 0; i < len; i++) {
            int val = base64UrlCharValue(str.charAt(i));
            if (val < 0) return null;
            buffer = (buffer << 6) | val;
            bitsLeft += 6;
            if (bitsLeft >= 8) {
                bitsLeft -= 8;
                if (outIdx < outLen) {
                    out[outIdx++] = (byte) ((buffer >> bitsLeft) & 0xFF);
                }
            }
        }
        return out;
    }

    private static int base64UrlCharValue(char c) {
        if (c >= 'A' && c <= 'Z') return c - 'A';
        if (c >= 'a' && c <= 'z') return c - 'a' + 26;
        if (c >= '0' && c <= '9') return c - '0' + 52;
        if (c == '-' || c == '+') return 62;
        if (c == '_' || c == '/') return 63;
        return -1;
    }

    private static String parseError(String body, String fallback) {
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
