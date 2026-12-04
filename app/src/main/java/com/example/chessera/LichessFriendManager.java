package com.example.chessera;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSource;

/**
 * Manages Lichess followed players ("Friends") and live Online / Playing presence
 * via Lichess Relations and Users Status APIs using OkHttp.
 */
public class LichessFriendManager {

    private static final String TAG = "LichessFriendManager";
    private static final String BASE_URL = "https://lichess.org";
    private static final RequestBody EMPTY_BODY = RequestBody.create(new byte[0], null);

    public static final class FriendEntry {
        public final String id;
        public final String username;
        public final int blitzRating;
        public final int rapidRating;
        public final int classicalRating;
        public final boolean online;
        public final boolean playing;

        public FriendEntry(
                String id,
                String username,
                int blitzRating,
                int rapidRating,
                int classicalRating,
                boolean online,
                boolean playing
        ) {
            this.id = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
            this.username = username == null ? "" : username.trim();
            this.blitzRating = blitzRating;
            this.rapidRating = rapidRating;
            this.classicalRating = classicalRating;
            this.online = online;
            this.playing = playing;
        }

        public int presenceRank() {
            if (online && !playing) return 0; // Online
            if (playing) return 1;            // In Game
            return 2;                         // Offline
        }

        public String presenceLabel() {
            if (online && !playing) return "Online";
            if (playing) return "In Game";
            return "Offline";
        }
    }

    public interface FriendsCallback {
        void onLoaded(List<FriendEntry> friends);
        void onError(String message);
    }

    public interface ActionCallback {
        void onResult(boolean success, String message);
    }

    private final OkHttpClient client;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public LichessFriendManager() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    public void fetchFriendsWithLiveStatus(String accessToken, FriendsCallback callback) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            post(() -> {
                if (callback != null) callback.onError("Connect Lichess first to view friends.");
            });
            return;
        }
        final String token = accessToken.trim();
        executor.execute(() -> {
            Request followingReq = new Request.Builder()
                    .url(BASE_URL + "/api/rel/following")
                    .get()
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/x-ndjson")
                    .build();

            List<FriendEntry> baseFriends = new ArrayList<>();
            try (Response resp = client.newCall(followingReq).execute()) {
                if (resp.code() == 429) {
                    post(() -> {
                        if (callback != null) callback.onError("Rate limited by Lichess (429). Wait a moment and refresh.");
                    });
                    return;
                }
                if (resp.code() == 401) {
                    post(() -> {
                        if (callback != null) callback.onError("Lichess session expired. Please reconnect.");
                    });
                    return;
                }
                if (!resp.isSuccessful() || resp.body() == null) {
                    post(() -> {
                        if (callback != null) callback.onError("Could not load friends (" + resp.code() + ").");
                    });
                    return;
                }

                BufferedSource source = resp.body().source();
                while (true) {
                    String line = source.readUtf8Line();
                    if (line == null) break;
                    String trimmed = line.trim();
                    if (trimmed.isEmpty()) continue;

                    JSONObject obj = new JSONObject(trimmed);
                    String id = obj.optString("id", "").trim();
                    String uname = obj.optString("username", id).trim();
                    if (id.isEmpty() && !uname.isEmpty()) {
                        id = uname.toLowerCase(Locale.ROOT);
                    }
                    if (uname.isEmpty()) continue;

                    JSONObject perfs = obj.optJSONObject("perfs");
                    int blitz = extractPerf(perfs, "blitz");
                    int rapid = extractPerf(perfs, "rapid");
                    int classical = extractPerf(perfs, "classical");
                    baseFriends.add(new FriendEntry(id, uname, blitz, rapid, classical, false, false));
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed fetching /api/rel/following", e);
                post(() -> {
                    if (callback != null) callback.onError("Unable to reach Lichess friends list.");
                });
                return;
            }

            if (baseFriends.isEmpty()) {
                post(() -> {
                    if (callback != null) callback.onLoaded(Collections.emptyList());
                });
                return;
            }

            // Batch-fetch live online & playing status in chunks of up to 100 IDs
            Map<String, Boolean> onlineMap = new HashMap<>();
            Map<String, Boolean> playingMap = new HashMap<>();

            for (int start = 0; start < baseFriends.size(); start += 100) {
                int end = Math.min(baseFriends.size(), start + 100);
                StringBuilder idsBuilder = new StringBuilder();
                for (int i = start; i < end; i++) {
                    if (i > start) idsBuilder.append(',');
                    idsBuilder.append(baseFriends.get(i).id);
                }

                Request statusReq = new Request.Builder()
                        .url(BASE_URL + "/api/users/status?ids=" + idsBuilder)
                        .get()
                        .header("Authorization", "Bearer " + token)
                        .header("Accept", "application/json")
                        .build();

                try (Response statusResp = client.newCall(statusReq).execute()) {
                    if (statusResp.isSuccessful() && statusResp.body() != null) {
                        String jsonStr = statusResp.body().string();
                        JSONArray arr = new JSONArray(jsonStr);
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject sObj = arr.optJSONObject(i);
                            if (sObj == null) continue;
                            String sid = sObj.optString("id", "").trim().toLowerCase(Locale.ROOT);
                            if (sid.isEmpty()) continue;
                            boolean isOnline = sObj.optBoolean("online", false);
                            boolean isPlaying = sObj.optBoolean("playing", false);
                            onlineMap.put(sid, isOnline);
                            playingMap.put(sid, isPlaying);
                        }
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Failed fetching batch users/status", e);
                }
            }

            List<FriendEntry> enriched = new ArrayList<>(baseFriends.size());
            for (FriendEntry f : baseFriends) {
                boolean isOnline = Boolean.TRUE.equals(onlineMap.get(f.id));
                boolean isPlaying = Boolean.TRUE.equals(playingMap.get(f.id));
                enriched.add(new FriendEntry(
                        f.id,
                        f.username,
                        f.blitzRating,
                        f.rapidRating,
                        f.classicalRating,
                        isOnline,
                        isPlaying
                ));
            }
            sortFriendsByPresence(enriched);

            post(() -> {
                if (callback != null) callback.onLoaded(enriched);
            });
        });
    }

    public void followUser(String accessToken, String rawUsername, ActionCallback callback) {
        performRelationAction(accessToken, rawUsername, true, callback);
    }

    public void unfollowUser(String accessToken, String rawUsername, ActionCallback callback) {
        performRelationAction(accessToken, rawUsername, false, callback);
    }

    private void performRelationAction(
            String accessToken,
            String rawUsername,
            boolean follow,
            ActionCallback callback
    ) {
        String cleanUser = cleanUsername(rawUsername);
        if (accessToken == null || accessToken.trim().isEmpty()) {
            post(() -> {
                if (callback != null) callback.onResult(false, "Connect Lichess first.");
            });
            return;
        }
        if (cleanUser.isEmpty()) {
            post(() -> {
                if (callback != null) callback.onResult(false, "Enter a valid Lichess username.");
            });
            return;
        }

        final String token = accessToken.trim();
        final String actionPath = follow ? "/api/rel/follow/" : "/api/rel/unfollow/";
        executor.execute(() -> {
            Request req = new Request.Builder()
                    .url(BASE_URL + actionPath + cleanUser)
                    .post(EMPTY_BODY)
                    .header("Authorization", "Bearer " + token)
                    .build();
            try (Response resp = client.newCall(req).execute()) {
                if (resp.isSuccessful()) {
                    post(() -> {
                        if (callback != null) {
                            callback.onResult(
                                    true,
                                    follow ? ("Following " + cleanUser + " on Lichess.") : ("Unfollowed " + cleanUser + ".")
                            );
                        }
                    });
                    return;
                }
                if (resp.code() == 404) {
                    post(() -> {
                        if (callback != null) callback.onResult(false, "Player '" + cleanUser + "' not found on Lichess.");
                    });
                    return;
                }
                if (resp.code() == 403 || resp.code() == 401) {
                    post(() -> {
                        if (callback != null) callback.onResult(false, "Missing follow permission. Tap Reconnect Lichess.");
                    });
                    return;
                }
                if (resp.code() == 429) {
                    post(() -> {
                        if (callback != null) callback.onResult(false, "Rate limited by Lichess (429). Try again shortly.");
                    });
                    return;
                }
                post(() -> {
                    if (callback != null) callback.onResult(false, "Lichess rejected request (" + resp.code() + ").");
                });
            } catch (Exception e) {
                Log.w(TAG, "Relation API failed", e);
                post(() -> {
                    if (callback != null) callback.onResult(false, "Network error updating Lichess friend.");
                });
            }
        });
    }

    /**
     * Sorts friends strictly by presence: Online -> In Game -> Offline, then alphabetically.
     */
    public static void sortFriendsByPresence(List<FriendEntry> friends) {
        if (friends == null || friends.size() <= 1) return;
        Collections.sort(friends, (a, b) -> {
            int rankCmp = Integer.compare(a.presenceRank(), b.presenceRank());
            if (rankCmp != 0) return rankCmp;
            return a.username.compareToIgnoreCase(b.username);
        });
    }

    public static String cleanUsername(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("^@+", "");
    }

    private static int extractPerf(JSONObject perfs, String key) {
        if (perfs == null) return 0;
        JSONObject p = perfs.optJSONObject(key);
        return p != null ? p.optInt("rating", 0) : 0;
    }

    private void post(Runnable r) {
        mainHandler.post(r);
    }
}
