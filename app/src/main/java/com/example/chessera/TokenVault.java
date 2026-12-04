package com.example.chessera;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypts and persists the Lichess OAuth access token locally using AndroidKeyStore
 * (AES/GCM/NoPadding) backed by MODE_PRIVATE SharedPreferences.
 */
public class TokenVault {

    private static final String TAG = "TokenVault";
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "chessera_lichess_aes_gcm_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;

    private static final String PREFS_NAME = "ChesseraLichessVault";
    private static final String KEY_CIPHERTEXT = "token_ciphertext";
    private static final String KEY_IV = "token_iv";
    private static final String KEY_USERNAME = "lichess_username";
    private static final String KEY_RAPID_RATING = "lichess_rapid_rating";
    public static final String KEY_CLASSICAL_RATING = "lichess_classical_rating";
    private static final String KEY_GRANTED_SCOPES = "lichess_granted_scopes";

    private final SharedPreferences prefs;

    public static final class LichessAccountSummary {
        public final String username;
        public final int rapidRating;
        public final int classicalRating;

        public LichessAccountSummary(String username, int rapidRating, int classicalRating) {
            this.username = username == null ? "" : username;
            this.rapidRating = rapidRating;
            this.classicalRating = classicalRating;
        }
    }

    public TokenVault(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public synchronized boolean saveAccessToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            clearTokenOnly();
            return false;
        }
        try {
            SecretKey key = getOrCreateSecretKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(token.trim().getBytes(StandardCharsets.UTF_8));
            prefs.edit()
                    .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .putString(KEY_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .apply();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to encrypt Lichess access token", e);
            return false;
        }
    }

    public synchronized String getAccessToken() {
        String ivB64 = prefs.getString(KEY_IV, null);
        String cipherB64 = prefs.getString(KEY_CIPHERTEXT, null);
        if (ivB64 == null || cipherB64 == null) {
            return null;
        }
        try {
            SecretKey key = getExistingSecretKey();
            if (key == null) {
                clearAll();
                return null;
            }
            byte[] iv = Base64.decode(ivB64, Base64.NO_WRAP);
            byte[] encrypted = Base64.decode(cipherB64, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] decrypted = cipher.doFinal(encrypted);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.w(TAG, "Failed to decrypt stored Lichess token; clearing vault", e);
            clearAll();
            return null;
        }
    }

    public boolean hasToken() {
        String cipherB64 = prefs.getString(KEY_CIPHERTEXT, null);
        String ivB64 = prefs.getString(KEY_IV, null);
        return cipherB64 != null && !cipherB64.isEmpty() && ivB64 != null && !ivB64.isEmpty();
    }

    public synchronized void saveAccountSummary(String username, int rapidRating, int classicalRating) {
        prefs.edit()
                .putString(KEY_USERNAME, username == null ? "" : username.trim())
                .putInt(KEY_RAPID_RATING, rapidRating)
                .putInt(KEY_CLASSICAL_RATING, classicalRating)
                .apply();
    }

    public LichessAccountSummary getCachedAccountSummary() {
        String username = prefs.getString(KEY_USERNAME, "");
        if (username == null || username.trim().isEmpty()) {
            return null;
        }
        return new LichessAccountSummary(
                username,
                prefs.getInt(KEY_RAPID_RATING, 0),
                prefs.getInt(KEY_CLASSICAL_RATING, 0)
        );
    }

    public synchronized void saveGrantedScopes(String scopes) {
        prefs.edit()
                .putString(KEY_GRANTED_SCOPES, scopes == null ? "" : scopes.trim())
                .apply();
    }

    public String getGrantedScopes() {
        return prefs.getString(KEY_GRANTED_SCOPES, "");
    }

    public boolean hasScope(String requiredScope) {
        if (requiredScope == null || requiredScope.trim().isEmpty()) return true;
        String stored = getGrantedScopes();
        if (stored == null || stored.trim().isEmpty()) return false;
        String[] parts = stored.trim().split("[\\s,]+");
        String target = requiredScope.trim();
        for (String p : parts) {
            if (target.equals(p)) return true;
        }
        return false;
    }

    public synchronized void clearTokenOnly() {
        prefs.edit()
                .remove(KEY_CIPHERTEXT)
                .remove(KEY_IV)
                .remove(KEY_GRANTED_SCOPES)
                .apply();
    }

    public synchronized void clearAll() {
        prefs.edit()
                .remove(KEY_CIPHERTEXT)
                .remove(KEY_IV)
                .remove(KEY_USERNAME)
                .remove(KEY_RAPID_RATING)
                .remove(KEY_CLASSICAL_RATING)
                .remove(KEY_GRANTED_SCOPES)
                .apply();
    }

    private SecretKey getExistingSecretKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            return null;
        }
        return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
    }

    private SecretKey getOrCreateSecretKey() throws Exception {
        SecretKey existing = getExistingSecretKey();
        if (existing != null) {
            return existing;
        }
        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
        );
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        keyGenerator.init(spec);
        return keyGenerator.generateKey();
    }
}
