package com.example.chessera;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.browser.customtabs.CustomTabsClient;
import androidx.browser.customtabs.CustomTabsIntent;

import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Public-client OAuth2 Authorization Code Flow with PKCE (S256) for Lichess.org.
 * Uses Custom Tabs with an Intent.ACTION_VIEW fallback for FOSS browsers, and stores
 * the returned bearer token encrypted in TokenVault.
 */
public class LichessAuthManager {

    private static final String TAG = "LichessAuthManager";

    public static final String LICHESS_BASE_URL = "https://lichess.org";
    public static final String CLIENT_ID = "io.github.tarunme.chessera";
    public static final String REDIRECT_SCHEME = "io.github.tarunme.chessera";
    public static final String REDIRECT_HOST = "lichess-auth";
    public static final String REDIRECT_URI = REDIRECT_SCHEME + "://" + REDIRECT_HOST + "/callback";
    public static final String ROOM_HOST = "room";
    public static final String SCOPE = "board:play challenge:write follow:read follow:write";

    private static final String PENDING_PREFS = "ChesseraLichessOAuthPending";
    private static final String KEY_PENDING_VERIFIER = "pending_code_verifier";
    private static final String KEY_PENDING_STATE = "pending_oauth_state";
    private static final String KEY_PENDING_TIMESTAMP = "pending_timestamp_ms";
    private static final long PENDING_MAX_AGE_MS = 15L * 60L * 1000L;

    private static final String PKCE_CHARSET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~";
    private static final String BASE64_URL_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

    public interface AuthCallback {
        void onSuccess(TokenVault.LichessAccountSummary summary);
        void onError(String message);
    }

    public interface DisconnectCallback {
        void onComplete(boolean revokedRemotely, String message);
    }

    private final Context appContext;
    private final TokenVault tokenVault;
    private final SharedPreferences pendingPrefs;
    private final OkHttpClient httpClient;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public LichessAuthManager(Context context, TokenVault tokenVault) {
        this.appContext = context.getApplicationContext();
        this.tokenVault = tokenVault;
        this.pendingPrefs = appContext.getSharedPreferences(PENDING_PREFS, Context.MODE_PRIVATE);
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    public boolean isLinked() {
        return tokenVault.hasToken() && tokenVault.getAccessToken() != null;
    }

    public boolean hasFriendChallengeScope() {
        return tokenVault.hasScope("challenge:write");
    }

    public String getGrantedScopes() {
        return tokenVault.getGrantedScopes();
    }

    public TokenVault.LichessAccountSummary getCachedSummary() {
        return tokenVault.getCachedAccountSummary();
    }

    public String getAccessToken() {
        return tokenVault.getAccessToken();
    }

    public void launchLogin(Activity activity, AuthCallback onLaunchErrorOnly) {
        try {
            String codeVerifier = generateCodeVerifier();
            String codeChallenge = computeCodeChallenge(codeVerifier);
            String state = generateStateNonce();

            pendingPrefs.edit()
                    .putString(KEY_PENDING_VERIFIER, codeVerifier)
                    .putString(KEY_PENDING_STATE, state)
                    .putLong(KEY_PENDING_TIMESTAMP, System.currentTimeMillis())
                    .commit();

            Uri authUri = Uri.parse(LICHESS_BASE_URL + "/oauth").buildUpon()
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("client_id", CLIENT_ID)
                    .appendQueryParameter("redirect_uri", REDIRECT_URI)
                    .appendQueryParameter("code_challenge_method", "S256")
                    .appendQueryParameter("code_challenge", codeChallenge)
                    .appendQueryParameter("state", state)
                    .appendQueryParameter("scope", SCOPE)
                    .build();

            openExternalAuthUri(activity, authUri);
        } catch (Exception e) {
            Log.e(TAG, "Failed to launch Lichess OAuth", e);
            if (onLaunchErrorOnly != null) {
                mainHandler.post(() -> onLaunchErrorOnly.onError("Could not open browser for Lichess login."));
            }
        }
    }

    public void openExternalWebUrl(Activity activity, String url) {
        if (activity == null || url == null || url.trim().isEmpty()) return;
        openExternalAuthUri(activity, Uri.parse(url.trim()));
    }

    public static boolean isRoomDeepLinkIntent(Intent intent) {
        if (intent == null) return false;
        Uri data = intent.getData();
        return data != null
                && REDIRECT_SCHEME.equals(data.getScheme())
                && ROOM_HOST.equals(data.getHost());
    }

    public static String extractRoomCodeFromIntent(Intent intent) {
        if (!isRoomDeepLinkIntent(intent)) return null;
        Uri data = intent.getData();
        if (data == null) return null;
        String code = data.getQueryParameter("code");
        return (code != null && !code.trim().isEmpty()) ? code.trim() : null;
    }

    private void openExternalAuthUri(Activity activity, Uri authUri) {
        String customTabsPkg = CustomTabsClient.getPackageName(activity, null);
        if (customTabsPkg != null) {
            try {
                CustomTabsIntent customTabsIntent = new CustomTabsIntent.Builder()
                        .setShowTitle(true)
                        .build();
                customTabsIntent.intent.setPackage(customTabsPkg);
                customTabsIntent.launchUrl(activity, authUri);
                return;
            } catch (ActivityNotFoundException ignored) {
                // Fall back to standard VIEW intent below for FOSS browsers.
            }
        }
        Intent fallback = new Intent(Intent.ACTION_VIEW, authUri);
        fallback.addCategory(Intent.CATEGORY_BROWSABLE);
        activity.startActivity(fallback);
    }

    public static boolean isLichessRedirectIntent(Intent intent) {
        if (intent == null) return false;
        Uri data = intent.getData();
        if (data == null || !REDIRECT_HOST.equals(data.getHost())) return false;
        String scheme = data.getScheme();
        return REDIRECT_SCHEME.equals(scheme) || "chessera".equals(scheme);
    }

    public void handleAuthRedirect(Uri uri, AuthCallback callback) {
        if (uri == null) {
            postError(callback, "Invalid Lichess redirect response.");
            return;
        }

        String oauthError = uri.getQueryParameter("error");
        if (oauthError != null && !oauthError.trim().isEmpty()) {
            clearPendingAuth();
            String desc = uri.getQueryParameter("error_description");
            String msg = (desc != null && !desc.trim().isEmpty())
                    ? desc.trim()
                    : ("Lichess login canceled (" + oauthError + ").");
            postError(callback, msg);
            return;
        }

        String code = uri.getQueryParameter("code");
        String returnedState = uri.getQueryParameter("state");
        String expectedState = pendingPrefs.getString(KEY_PENDING_STATE, null);
        String codeVerifier = pendingPrefs.getString(KEY_PENDING_VERIFIER, null);
        long pendingTs = pendingPrefs.getLong(KEY_PENDING_TIMESTAMP, 0L);

        clearPendingAuth();

        if (code == null || code.trim().isEmpty() || returnedState == null || codeVerifier == null) {
            postError(callback, "Missing OAuth authorization code or verifier.");
            return;
        }
        if (System.currentTimeMillis() - pendingTs > PENDING_MAX_AGE_MS) {
            postError(callback, "Lichess login session expired. Please try again.");
            return;
        }
        if (!expectedState.equals(returnedState)) {
            postError(callback, "Security state mismatch during Lichess login. Please try again.");
            return;
        }

        final String authCode = code.trim();
        final String verifier = codeVerifier;
        executor.execute(() -> exchangeCodeAndFetchProfile(authCode, verifier, callback));
    }

    private void exchangeCodeAndFetchProfile(String code, String codeVerifier, AuthCallback callback) {
        FormBody formBody = new FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("code_verifier", codeVerifier)
                .add("redirect_uri", REDIRECT_URI)
                .add("client_id", CLIENT_ID)
                .build();

        Request tokenRequest = new Request.Builder()
                .url(LICHESS_BASE_URL + "/api/token")
                .post(formBody)
                .header("Accept", "application/json")
                .build();

        try (Response response = httpClient.newCall(tokenRequest).execute()) {
            String bodyStr = response.body() != null ? response.body().string() : "";
            if (!response.isSuccessful()) {
                String msg = parseErrorMessage(bodyStr, "Lichess token exchange failed (" + response.code() + ").");
                postError(callback, msg);
                return;
            }
            String headerScopes = response.header("X-OAuth-Scopes");
            if (headerScopes != null && !headerScopes.trim().isEmpty()) {
                tokenVault.saveGrantedScopes(headerScopes.trim());
            } else if (tokenVault.getGrantedScopes().isEmpty()) {
                // Legacy token without header info: mark unknown/legacy unless upgraded via login
                tokenVault.saveGrantedScopes("board:play");
            }
            JSONObject json = new JSONObject(bodyStr);
            String accessToken = json.optString("access_token", "").trim();
            if (accessToken.isEmpty()) {
                postError(callback, "Lichess did not return an access token.");
                return;
            }
            if (!tokenVault.saveAccessToken(accessToken)) {
                postError(callback, "Failed to encrypt Lichess token in AndroidKeyStore.");
                return;
            }
            String grantedScopes = json.optString("scope", SCOPE).trim();
            tokenVault.saveGrantedScopes(grantedScopes.isEmpty() ? SCOPE : grantedScopes);

            fetchAccountInternal(accessToken, callback);
        } catch (Exception e) {
            Log.e(TAG, "Token exchange error", e);
            postError(callback, "Network error while signing in to Lichess.");
        }
    }

    public void refreshAccountProfile(AuthCallback callback) {
        String token = tokenVault.getAccessToken();
        if (token == null || token.trim().isEmpty()) {
            postError(callback, "Not connected to Lichess.");
            return;
        }
        executor.execute(() -> fetchAccountInternal(token, callback));
    }

    private void fetchAccountInternal(String accessToken, AuthCallback callback) {
        Request req = new Request.Builder()
                .url(LICHESS_BASE_URL + "/api/account")
                .get()
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .build();

        try (Response response = httpClient.newCall(req).execute()) {
            String bodyStr = response.body() != null ? response.body().string() : "";
            if (response.code() == 401) {
                tokenVault.clearAll();
                postError(callback, "Lichess session expired. Please sign in again.");
                return;
            }
            if (!response.isSuccessful()) {
                postError(callback, parseErrorMessage(bodyStr, "Could not load Lichess profile (" + response.code() + ")."));
                return;
            }
            String headerScopes = response.header("X-OAuth-Scopes");
            if (headerScopes != null && !headerScopes.trim().isEmpty()) {
                tokenVault.saveGrantedScopes(headerScopes.trim());
            } else if (tokenVault.getGrantedScopes().isEmpty()) {
                // Legacy token without header info: mark unknown/legacy unless upgraded via login
                tokenVault.saveGrantedScopes("board:play");
            }
            JSONObject json = new JSONObject(bodyStr);
            String username = json.optString("username", json.optString("id", "")).trim();
            JSONObject perfs = json.optJSONObject("perfs");
            int rapid = extractPerfRating(perfs, "rapid");
            int classical = extractPerfRating(perfs, "classical");
            tokenVault.saveAccountSummary(username, rapid, classical);
            TokenVault.LichessAccountSummary summary = new TokenVault.LichessAccountSummary(username, rapid, classical);
            mainHandler.post(() -> {
                if (callback != null) callback.onSuccess(summary);
            });
        } catch (IOException e) {
            Log.w(TAG, "Account fetch failed offline/network", e);
            TokenVault.LichessAccountSummary cached = tokenVault.getCachedAccountSummary();
            if (cached != null) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess(cached);
                });
            } else {
                postError(callback, "Unable to reach Lichess right now.");
            }
        } catch (Exception e) {
            Log.e(TAG, "Account JSON parse error", e);
            postError(callback, "Unexpected Lichess profile response.");
        }
    }

    public void disconnect(DisconnectCallback callback) {
        String token = tokenVault.getAccessToken();
        tokenVault.clearAll();
        clearPendingAuth();
        if (token == null || token.trim().isEmpty()) {
            mainHandler.post(() -> {
                if (callback != null) callback.onComplete(true, "Disconnected from Lichess.");
            });
            return;
        }
        executor.execute(() -> {
            boolean revoked = false;
            Request req = new Request.Builder()
                    .url(LICHESS_BASE_URL + "/api/token")
                    .delete()
                    .header("Authorization", "Bearer " + token)
                    .build();
            try (Response response = httpClient.newCall(req).execute()) {
                revoked = response.isSuccessful() || response.code() == 401;
            } catch (Exception e) {
                Log.w(TAG, "Failed remote token revocation; local vault cleared.", e);
            }
            final boolean finalRevoked = revoked;
            String message = finalRevoked
                    ? "Disconnected from Lichess and revoked token."
                    : "Disconnected locally (Lichess token will expire remotely).";
            mainHandler.post(() -> {
                if (callback != null) callback.onComplete(finalRevoked, message);
            });
        });
    }

    private void clearPendingAuth() {
        pendingPrefs.edit()
                .remove(KEY_PENDING_VERIFIER)
                .remove(KEY_PENDING_STATE)
                .remove(KEY_PENDING_TIMESTAMP)
                .apply();
    }

    private void postError(AuthCallback callback, String message) {
        if (callback == null) return;
        mainHandler.post(() -> callback.onError(message));
    }

    private static int extractPerfRating(JSONObject perfs, String key) {
        if (perfs == null) return 0;
        JSONObject perf = perfs.optJSONObject(key);
        return perf != null ? perf.optInt("rating", 0) : 0;
    }

    private static String parseErrorMessage(String body, String fallback) {
        try {
            if (body != null && !body.trim().isEmpty()) {
                JSONObject obj = new JSONObject(body);
                String errDesc = obj.optString("error_description", "").trim();
                if (!errDesc.isEmpty()) return errDesc;
                String err = obj.optString("error", "").trim();
                if (!err.isEmpty()) return err;
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    /**
     * Generates a 64-character PKCE code_verifier using cryptographically random bytes.
     */
    public static String generateCodeVerifier() {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(64);
        for (int i = 0; i < 64; i++) {
            sb.append(PKCE_CHARSET.charAt(random.nextInt(PKCE_CHARSET.length())));
        }
        return sb.toString();
    }

    /**
     * Computes code_challenge = Base64URL(SHA256(codeVerifier)) with no '=' padding.
     */
    public static String computeCodeChallenge(String codeVerifier) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return encodeBase64UrlNoPadding(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String generateStateNonce() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        return encodeBase64UrlNoPadding(bytes);
    }

    /**
     * Pure-Java RFC 4648 Base64URL encoder without '=' padding, safe across Android API 24+ and JVM tests.
     */
    public static String encodeBase64UrlNoPadding(byte[] input) {
        if (input == null || input.length == 0) return "";
        StringBuilder out = new StringBuilder(((input.length + 2) / 3) * 4);
        int i = 0;
        while (i < input.length) {
            int b0 = input[i++] & 0xFF;
            boolean hasB1 = i < input.length;
            int b1 = hasB1 ? (input[i++] & 0xFF) : 0;
            boolean hasB2 = i < input.length;
            int b2 = hasB2 ? (input[i++] & 0xFF) : 0;

            out.append(BASE64_URL_ALPHABET.charAt(b0 >>> 2));
            out.append(BASE64_URL_ALPHABET.charAt(((b0 & 0x03) << 4) | (b1 >>> 4)));
            if (hasB1) {
                out.append(BASE64_URL_ALPHABET.charAt(((b1 & 0x0F) << 2) | (b2 >>> 6)));
            }
            if (hasB2) {
                out.append(BASE64_URL_ALPHABET.charAt(b2 & 0x3F));
            }
        }
        return out.toString();
    }
}
