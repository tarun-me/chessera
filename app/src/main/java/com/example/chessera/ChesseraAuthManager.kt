package com.example.chessera

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Snapshot of the currently authenticated Chessera player on the free Firebase Spark plan.
 */
data class ChesseraAuthUser(
    val uid: String,
    val displayName: String,
    val username: String? = null,
    val usernameChangeCount: Int = 0,
    val needsInitialUsername: Boolean = false,
    val email: String? = null,
    val photoUrl: String? = null,
    val isAnonymous: Boolean = false,
    val providerLabel: String = "Account"
) {
    val remainingUsernameChanges: Int
        get() = (ChesseraAuthManager.MAX_USERNAME_CHANGES - usernameChangeCount).coerceAtLeast(0)

    val canChangeUsername: Boolean
        get() = username.isNullOrBlank() || remainingUsernameChanges > 0
}

sealed class AuthActionResult {
    data class Success(val user: ChesseraAuthUser, val message: String) : AuthActionResult()
    data class Info(val message: String) : AuthActionResult()
    data class Error(val message: String, val isCancellation: Boolean = false) : AuthActionResult()
}

/**
 * Handles 100% free Firebase Spark plan authentication & profile management:
 * - Google Sign-In via Jetpack Credential Manager + Google ID (no deprecated play-services-auth)
 * - Email or @username + Password sign-in & sign-up (username-to-email lookup via Cloud Firestore)
 * - Compulsory @username creation when signing up for the first time
 * - Manage Profile: edit Name (unlimited) and @username (strictly limited to 3 changes after creation)
 * - Anonymous Guest sign-in (with seamless upgrade/linking when signing in later)
 * - Complete Sign Out clearing both Firebase Auth and Jetpack Credential Manager state
 */
object ChesseraAuthManager {

    const val MAX_USERNAME_CHANGES = 3

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val usernameRegex = Regex("^[a-zA-Z0-9_]{3,20}$")
    private const val PREFS_AUTH = "chessera_auth_prefs"
    private const val KEY_OFFLINE_GUEST = "offline_guest_active"
    private const val KEY_PREFIX_USERNAME = "cached_username_"
    private const val KEY_PREFIX_DISPLAY_NAME = "cached_display_name_"
    private const val KEY_PREFIX_CHANGE_COUNT = "cached_username_changes_"
    private const val KEY_PREFIX_UNAME_OWNER = "cached_uname_owner_"

    fun isValidUsernameFormat(usernameRaw: String): Boolean {
        val clean = usernameRaw.trim().removePrefix("@")
        return usernameRegex.matches(clean)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_AUTH, Context.MODE_PRIVATE)

    private fun isOfflineGuestActive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OFFLINE_GUEST, false)

    private fun setOfflineGuestActive(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_OFFLINE_GUEST, active).apply()
    }

    private fun getCachedUsername(context: Context, uid: String): String? =
        prefs(context).getString(KEY_PREFIX_USERNAME + uid, null)?.takeIf { it.isNotBlank() }

    private fun getCachedDisplayName(context: Context, uid: String): String? =
        prefs(context).getString(KEY_PREFIX_DISPLAY_NAME + uid, null)?.takeIf { it.isNotBlank() }

    private fun getCachedUsernameChangeCount(context: Context, uid: String): Int =
        prefs(context).getInt(KEY_PREFIX_CHANGE_COUNT + uid, 0).coerceIn(0, MAX_USERNAME_CHANGES)

    private fun getLocalUsernameOwner(context: Context, usernameLower: String): String? =
        prefs(context).getString(KEY_PREFIX_UNAME_OWNER + usernameLower, null)?.takeIf { it.isNotBlank() }

    private fun saveCachedProfile(
        context: Context,
        uid: String,
        displayName: String?,
        username: String?,
        changeCount: Int,
        previousUsername: String? = null
    ) {
        val editor = prefs(context).edit()
        if (!displayName.isNullOrBlank()) {
            editor.putString(KEY_PREFIX_DISPLAY_NAME + uid, displayName.trim())
        }
        if (!previousUsername.isNullOrBlank() &&
            !previousUsername.equals(username, ignoreCase = true)
        ) {
            val prevLower = previousUsername.trim().removePrefix("@").lowercase()
            val prevOwner = getLocalUsernameOwner(context, prevLower)
            if (prevOwner == null || prevOwner == uid) {
                editor.remove(KEY_PREFIX_UNAME_OWNER + prevLower)
            }
        }
        if (!username.isNullOrBlank()) {
            val clean = username.trim().removePrefix("@")
            editor.putString(KEY_PREFIX_USERNAME + uid, clean)
            editor.putString(KEY_PREFIX_UNAME_OWNER + clean.lowercase(), uid)
        }
        editor.putInt(KEY_PREFIX_CHANGE_COUNT + uid, changeCount.coerceIn(0, MAX_USERNAME_CHANGES))
        editor.apply()
    }

    private fun offlineGuestUser(context: Context): ChesseraAuthUser {
        val uid = "offline-guest"
        val cachedName = getCachedDisplayName(context, uid) ?: "Guest Player"
        return ChesseraAuthUser(
            uid = uid,
            displayName = cachedName,
            username = null,
            usernameChangeCount = 0,
            needsInitialUsername = false,
            email = null,
            photoUrl = null,
            isAnonymous = true,
            providerLabel = "Guest"
        )
    }

    fun clearOfflineGuestFlag(context: Context) {
        setOfflineGuestActive(context, false)
    }

    fun currentAuthUserSnapshot(context: Context): ChesseraAuthUser? {
        val fbUser = auth.currentUser
        if (fbUser != null) {
            val cachedUsername = if (fbUser.isAnonymous) null else getCachedUsername(context, fbUser.uid)
            val cachedName = getCachedDisplayName(context, fbUser.uid)
            val cachedCount = if (fbUser.isAnonymous) 0 else getCachedUsernameChangeCount(context, fbUser.uid)
            return fbUser.toAuthUser(
                username = cachedUsername,
                customDisplayName = cachedName,
                usernameChangeCount = cachedCount,
                needsInitialUsername = false
            )
        }
        return if (isOfflineGuestActive(context)) offlineGuestUser(context) else null
    }

    /**
     * Emits real-time auth state changes whenever a user signs in, updates profile, or signs out.
     */
    fun observeAuthState(context: Context): Flow<ChesseraAuthUser?> = callbackFlow {
        val appCtx = context.applicationContext
        val buildSnapshot: (FirebaseUser?) -> ChesseraAuthUser? = { fbUser ->
            if (fbUser != null) {
                val cachedUsername = if (fbUser.isAnonymous) null else getCachedUsername(appCtx, fbUser.uid)
                val cachedName = getCachedDisplayName(appCtx, fbUser.uid)
                val cachedCount = if (fbUser.isAnonymous) 0 else getCachedUsernameChangeCount(appCtx, fbUser.uid)
                fbUser.toAuthUser(
                    username = cachedUsername,
                    customDisplayName = cachedName,
                    usernameChangeCount = cachedCount,
                    needsInitialUsername = false
                )
            } else if (isOfflineGuestActive(appCtx)) {
                offlineGuestUser(appCtx)
            } else {
                null
            }
        }
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(buildSnapshot(firebaseAuth.currentUser))
        }
        auth.addAuthStateListener(listener)
        trySend(buildSnapshot(auth.currentUser))
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * Loads the stored profile (`displayName`, `username`, `usernameChangeCount`) from Cloud Firestore
     * `users/{uid}` and merges it with local preferences. If a signed-in (non-anonymous) user has no
     * username yet, marks `needsInitialUsername = true` so compulsory first-time username creation triggers.
     */
    suspend fun fetchAndSyncUserProfile(context: Context, baseUser: ChesseraAuthUser): ChesseraAuthUser {
        if (baseUser.uid == "offline-guest") {
            return offlineGuestUser(context)
        }
        if (baseUser.isAnonymous) {
            val cachedName = getCachedDisplayName(context, baseUser.uid) ?: baseUser.displayName
            return baseUser.copy(
                displayName = cachedName,
                username = null,
                usernameChangeCount = 0,
                needsInitialUsername = false
            )
        }
        val uid = baseUser.uid
        var remoteUsername: String? = null
        var remoteDisplayName: String? = null
        var remoteChangeCount = 0

        try {
            val doc = firestore.collection("users").document(uid).get().await()
            if (doc.exists()) {
                remoteUsername = doc.getString("username")?.takeIf { it.isNotBlank() }
                remoteDisplayName = doc.getString("displayName")?.takeIf { it.isNotBlank() }
                remoteChangeCount = (doc.getLong("usernameChangeCount")?.toInt() ?: 0)
                    .coerceIn(0, MAX_USERNAME_CHANGES)
            }
        } catch (_: Exception) {
            // Fall back to local cache if offline
        }

        val cachedUsername = getCachedUsername(context, uid)
        val cachedDisplayName = getCachedDisplayName(context, uid)
        val cachedChangeCount = getCachedUsernameChangeCount(context, uid)

        val resolvedUsername = remoteUsername ?: cachedUsername ?: baseUser.username
        val resolvedChangeCount = maxOf(remoteChangeCount, cachedChangeCount, baseUser.usernameChangeCount)
            .coerceIn(0, MAX_USERNAME_CHANGES)
        val resolvedDisplayName = remoteDisplayName
            ?: cachedDisplayName
            ?: baseUser.displayName.takeIf { it.isNotBlank() }
            ?: resolvedUsername
            ?: "Chessera Player"

        saveCachedProfile(
            context = context,
            uid = uid,
            displayName = resolvedDisplayName,
            username = resolvedUsername,
            changeCount = resolvedChangeCount
        )

        mergeAndSyncCareerWithFirestore(
            context = context,
            uid = uid,
            email = baseUser.email,
            allowMergeFromGuest = false,
            strictlyRestoreRemoteOnly = false
        )

        val needsUsername = !baseUser.isAnonymous && resolvedUsername.isNullOrBlank()
        return baseUser.copy(
            displayName = resolvedDisplayName,
            username = resolvedUsername,
            usernameChangeCount = resolvedChangeCount,
            needsInitialUsername = needsUsername
        )
    }

    /**
     * Loads the @username stored in Cloud Firestore `users/{uid}` for the signed-in user.
     */
    suspend fun fetchStoredUsername(uid: String): String? {
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            doc.getString("username")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Google Sign-In using Jetpack Credential Manager:
     * 1. Primary: `GetSignInWithGoogleOption` (official button-triggered Google Account Chooser dialog,
     *    immune to One Tap bottom-sheet suppression/cooldowns that cause false `NoCredentialException`
     *    even when Google accounts are signed in on the device).
     * 2. Secondary: `GetGoogleIdOption` with `setFilterByAuthorizedAccounts(false)`.
     * 3. Tertiary fallback: Firebase Auth `startActivityForSignInWithProvider` (`OAuthProvider("google.com")`)
     *    so Google Sign-In succeeds reliably even if Play Services Credential Manager or SHA-1 / One Tap is blocked.
     */
    suspend fun signInWithGoogle(context: Context): AuthActionResult {
        val activity = context.findActivity()
            ?: return AuthActionResult.Error("Unable to open Google account chooser from this screen.")

        val webClientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            ""
        }

        val credentialManager = CredentialManager.create(activity)

        // Try Jetpack Credential Manager (Tier 1: GetSignInWithGoogleOption, Tier 2: GetGoogleIdOption)
        if (webClientId.isNotBlank()) {
            try {
                val result = requestGoogleCredentialFromManager(activity, credentialManager, webClientId)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)

                    val existingUser = auth.currentUser
                    val wasGuestSession = (existingUser != null && existingUser.isAnonymous) || isOfflineGuestActive(activity)
                    val prevGuestUid = existingUser?.uid ?: if (isOfflineGuestActive(activity)) "offline-guest" else null
                    val guestCustomName = prevGuestUid?.let { getCachedDisplayName(activity, it) }
                        ?.takeIf { it.isNotBlank() && it != "Guest Player" && it != "Grandmaster" }
                    var hadExistingAccountCollision = false

                    val signedInUser = if (existingUser != null && existingUser.isAnonymous) {
                        try {
                            existingUser.linkWithCredential(firebaseCred).await().user
                        } catch (_: FirebaseAuthUserCollisionException) {
                            // That Google account was already connected to Chessera previously — do NOT merge guest data.
                            hadExistingAccountCollision = true
                            auth.signInWithCredential(firebaseCred).await().user
                        }
                    } else {
                        auth.signInWithCredential(firebaseCred).await().user
                    } ?: return AuthActionResult.Error("Google sign-in succeeded, but Firebase user was null.")

                    setOfflineGuestActive(activity, false)
                    val (syncedUser, didMergeGuest) = syncGoogleUserToFirestore(
                        context = activity,
                        user = signedInUser,
                        wasGuestSession = wasGuestSession,
                        hadExistingAccountCollision = hadExistingAccountCollision,
                        guestCustomDisplayName = guestCustomName
                    )
                    val msg = when {
                        wasGuestSession && !didMergeGuest ->
                            "Signed in to existing Google account (Guest data was not merged because this Google account was previously connected)."
                        syncedUser.needsInitialUsername && didMergeGuest ->
                            "Guest account merged with new Gmail! Please create your compulsory @username."
                        syncedUser.needsInitialUsername ->
                            "Signed in with Google. Please create your compulsory @username."
                        didMergeGuest ->
                            "Guest progress merged with ${signedInUser.email ?: "your new Google account"}!"
                        else ->
                            "Signed in with Google"
                    }
                    return AuthActionResult.Success(
                        user = syncedUser,
                        message = msg
                    )
                }
            } catch (_: GetCredentialCancellationException) {
                return AuthActionResult.Error("Google sign-in canceled.", isCancellation = true)
            } catch (_: GoogleIdTokenParsingException) {
                // Fall through to Firebase OAuth provider fallback
            } catch (_: NoCredentialException) {
                // Fall through to Firebase OAuth provider fallback instead of failing with "No Google account available"
            } catch (_: GetCredentialException) {
                // Fall through to Firebase OAuth provider fallback
            } catch (e: Exception) {
                return AuthActionResult.Error(mapFirebaseError(e))
            }
        }

        // Tier 3 Fallback: Direct Firebase Auth Google OAuth Provider chooser (works on all devices regardless
        // of Play Services One Tap state or Credential Manager restrictions)
        return signInWithGoogleViaFirebaseOAuthProvider(activity)
    }

    private suspend fun requestGoogleCredentialFromManager(
        activity: Activity,
        credentialManager: CredentialManager,
        webClientId: String
    ): GetCredentialResponse {
        // 1. Explicit button-click flow: GetSignInWithGoogleOption always opens the account chooser
        // for signed-in Google accounts on the device, even when One Tap prompts are disabled or on cooldown.
        try {
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()
            val explicitRequest = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()
            return credentialManager.getCredential(
                request = explicitRequest,
                context = activity
            )
        } catch (cancel: GetCredentialCancellationException) {
            throw cancel
        } catch (_: GetCredentialException) {
            // Fall back to GetGoogleIdOption below
        }

        // 2. Fallback to GetGoogleIdOption with filterByAuthorizedAccounts = false
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        val googleIdRequest = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        return credentialManager.getCredential(
            request = googleIdRequest,
            context = activity
        )
    }

    private suspend fun signInWithGoogleViaFirebaseOAuthProvider(activity: Activity): AuthActionResult {
        return try {
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()

            val existingUser = auth.currentUser
            val wasGuestSession = (existingUser != null && existingUser.isAnonymous) || isOfflineGuestActive(activity)
            val prevGuestUid = existingUser?.uid ?: if (isOfflineGuestActive(activity)) "offline-guest" else null
            val guestCustomName = prevGuestUid?.let { getCachedDisplayName(activity, it) }
                ?.takeIf { it.isNotBlank() && it != "Guest Player" && it != "Grandmaster" }
            var hadExistingAccountCollision = false

            val pendingTask = auth.pendingAuthResult
            val authResult = if (pendingTask != null) {
                pendingTask.await()
            } else {
                if (existingUser != null && existingUser.isAnonymous) {
                    try {
                        existingUser.startActivityForLinkWithProvider(activity, provider).await()
                    } catch (_: FirebaseAuthUserCollisionException) {
                        hadExistingAccountCollision = true
                        auth.startActivityForSignInWithProvider(activity, provider).await()
                    }
                } else {
                    auth.startActivityForSignInWithProvider(activity, provider).await()
                }
            }

            val signedInUser = authResult.user
                ?: return AuthActionResult.Error("Google sign-in succeeded, but Firebase user was null.")

            setOfflineGuestActive(activity, false)
            val (syncedUser, didMergeGuest) = syncGoogleUserToFirestore(
                context = activity,
                user = signedInUser,
                wasGuestSession = wasGuestSession,
                hadExistingAccountCollision = hadExistingAccountCollision,
                guestCustomDisplayName = guestCustomName
            )
            val msg = when {
                wasGuestSession && !didMergeGuest ->
                    "Signed in to existing Google account (Guest data was not merged because this Google account was previously connected)."
                syncedUser.needsInitialUsername && didMergeGuest ->
                    "Guest account merged with new Gmail! Please create your compulsory @username."
                syncedUser.needsInitialUsername ->
                    "Signed in with Google. Please create your compulsory @username."
                didMergeGuest ->
                    "Guest progress merged with ${signedInUser.email ?: "your new Google account"}!"
                else ->
                    "Signed in with Google"
            }
            AuthActionResult.Success(
                user = syncedUser,
                message = msg
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            if (msg.contains("cancel", ignoreCase = true) || msg.contains("closed", ignoreCase = true)) {
                AuthActionResult.Error("Google sign-in canceled.", isCancellation = true)
            } else {
                AuthActionResult.Error(mapFirebaseError(e))
            }
        }
    }

    /**
     * Signs in using either an Email address OR a Firestore-backed @username + password.
     */
    suspend fun signInWithEmailOrUsername(
        identifierRaw: String,
        password: String,
        context: Context? = null
    ): AuthActionResult {
        val identifier = identifierRaw.trim()
        if (identifier.isEmpty()) {
            return AuthActionResult.Error("Enter your email or username.")
        }
        if (password.length < 6) {
            return AuthActionResult.Error("Password must be at least 6 characters.")
        }

        return try {
            val resolvedEmail: String
            var resolvedUsername: String? = null
            if (identifier.contains("@") && !identifier.startsWith("@")) {
                resolvedEmail = identifier
            } else {
                val cleanUsername = identifier.removePrefix("@").trim().lowercase()
                if (cleanUsername.isEmpty()) {
                    return AuthActionResult.Error("Enter a valid email or username.")
                }
                val usernameDoc = firestore.collection("usernames").document(cleanUsername).get().await()
                if (!usernameDoc.exists()) {
                    return AuthActionResult.Error("No account found for @$cleanUsername.")
                }
                resolvedEmail = usernameDoc.getString("email").orEmpty().trim()
                resolvedUsername = usernameDoc.getString("username") ?: cleanUsername
                if (resolvedEmail.isEmpty()) {
                    return AuthActionResult.Error("Username record is missing an email. Sign in with email instead.")
                }
            }

            val existingUser = auth.currentUser
            val wasGuestSession = (existingUser != null && existingUser.isAnonymous) ||
                (context != null && isOfflineGuestActive(context))

            val signedInUser = auth.signInWithEmailAndPassword(resolvedEmail, password).await().user
                ?: return AuthActionResult.Error("Sign-in failed. Please try again.")

            var authUser = signedInUser.toAuthUser(username = resolvedUsername)
            if (context != null) {
                setOfflineGuestActive(context, false)
                // Signing into an ALREADY EXISTING email account from Guest mode must NOT merge Guest data;
                // it strictly loads the existing account's own Firestore data.
                mergeAndSyncCareerWithFirestore(
                    context = context,
                    uid = signedInUser.uid,
                    email = signedInUser.email ?: resolvedEmail,
                    allowMergeFromGuest = false,
                    strictlyRestoreRemoteOnly = wasGuestSession
                )
                authUser = fetchAndSyncUserProfile(context, authUser)
            } else if (authUser.username.isNullOrBlank()) {
                val storedUname = fetchStoredUsername(signedInUser.uid)
                authUser = authUser.copy(
                    username = storedUname,
                    needsInitialUsername = storedUname.isNullOrBlank()
                )
            }

            AuthActionResult.Success(
                user = authUser,
                message = if (wasGuestSession) {
                    "Signed in to existing account (Guest data was not merged into existing account)."
                } else {
                    "Signed in successfully"
                }
            )
        } catch (e: Exception) {
            AuthActionResult.Error(mapFirebaseError(e))
        }
    }

    /**
     * Creates a new Email/Password account and reserves the compulsory unique @username in Cloud Firestore
     * (`usernames/{usernameLower}` + `users/{uid}`). Upgrades an Anonymous Guest if active.
     * Initial username creation sets `usernameChangeCount = 0` so the user retains all 3 username changes.
     */
    suspend fun signUpWithUsernameAndEmail(
        usernameRaw: String,
        emailRaw: String,
        password: String,
        displayNameRaw: String = "",
        context: Context? = null
    ): AuthActionResult {
        val cleanUsername = usernameRaw.trim().removePrefix("@")
        val usernameLower = cleanUsername.lowercase()
        val email = emailRaw.trim()

        if (cleanUsername.isEmpty()) {
            return AuthActionResult.Error("Creating a username is compulsory when signing up for the first time.")
        }
        if (!usernameRegex.matches(cleanUsername)) {
            return AuthActionResult.Error("Username must be 3–20 characters (letters, numbers, underscores).")
        }
        val cleanDisplayName = displayNameRaw.trim().ifBlank { cleanUsername }
        if (cleanDisplayName.length > 40) {
            return AuthActionResult.Error("Name must be 40 characters or fewer.")
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return AuthActionResult.Error("Enter a valid email address.")
        }
        if (password.length < 6) {
            return AuthActionResult.Error("Password must be at least 6 characters.")
        }

        return try {
            if (context != null) {
                val localOwner = getLocalUsernameOwner(context, usernameLower)
                val currentUid = auth.currentUser?.uid
                if (localOwner != null && localOwner != currentUid) {
                    return AuthActionResult.Error("Username @$cleanUsername is already taken.")
                }
            }

            // Check username availability first in Firestore
            try {
                val existingUsername = firestore.collection("usernames").document(usernameLower).get().await()
                if (existingUsername.exists()) {
                    return AuthActionResult.Error("Username @$cleanUsername is already taken.")
                }
            } catch (_: Exception) {
                // Proceed if Firestore lookup is offline; local check above still guards locally
            }

            val currentUser = auth.currentUser
            val wasGuestSession = (currentUser != null && currentUser.isAnonymous) ||
                (context != null && isOfflineGuestActive(context))
            var hadExistingAccountCollision = false
            val newUser = if (currentUser != null && currentUser.isAnonymous) {
                val emailCred = EmailAuthProvider.getCredential(email, password)
                try {
                    currentUser.linkWithCredential(emailCred).await().user
                } catch (_: FirebaseAuthUserCollisionException) {
                    hadExistingAccountCollision = true
                    auth.signInWithEmailAndPassword(email, password).await().user
                }
            } else {
                auth.createUserWithEmailAndPassword(email, password).await().user
            } ?: return AuthActionResult.Error("Account creation failed. Please try again.")

            try {
                newUser.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanDisplayName)
                        .build()
                ).await()
            } catch (_: Exception) {
                // Non-fatal: Firestore & local cache still hold displayName
            }

            // Reserve username lookup document + private user profile document in Firestore
            // Initial creation uses 0 of the 3 allowed username changes.
            try {
                val usernamePayload = mapOf(
                    "uid" to newUser.uid,
                    "username" to cleanUsername,
                    "email" to email,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                firestore.collection("usernames").document(usernameLower)
                    .set(usernamePayload)
                    .await()

                val userProfilePayload = mapOf(
                    "uid" to newUser.uid,
                    "username" to cleanUsername,
                    "usernameLower" to usernameLower,
                    "displayName" to cleanDisplayName,
                    "usernameChangeCount" to 0,
                    "email" to email,
                    "provider" to "password",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                firestore.collection("users").document(newUser.uid)
                    .set(userProfilePayload, SetOptions.merge())
                    .await()
            } catch (_: Exception) {
                // Account exists in Firebase Auth even if Firestore write hits offline/rules latency
            }

            val canMergeFromGuest = wasGuestSession && !hadExistingAccountCollision
            if (context != null) {
                setOfflineGuestActive(context, false)
                mergeAndSyncCareerWithFirestore(
                    context = context,
                    uid = newUser.uid,
                    email = email,
                    allowMergeFromGuest = canMergeFromGuest,
                    strictlyRestoreRemoteOnly = wasGuestSession && hadExistingAccountCollision
                )
                saveCachedProfile(
                    context = context,
                    uid = newUser.uid,
                    displayName = cleanDisplayName,
                    username = cleanUsername,
                    changeCount = 0
                )
            }

            AuthActionResult.Success(
                user = newUser.toAuthUser(
                    username = cleanUsername,
                    customDisplayName = cleanDisplayName,
                    usernameChangeCount = 0,
                    needsInitialUsername = false
                ),
                message = if (canMergeFromGuest) {
                    "Guest progress merged into new account @$cleanUsername ($email)!"
                } else {
                    "Account @$cleanUsername created"
                }
            )
        } catch (e: Exception) {
            AuthActionResult.Error(mapFirebaseError(e))
        }
    }

    /**
     * Completes compulsory first-time @username creation for an authenticated user (e.g. first-time
     * Google Sign-In or any new account that does not have a username yet).
     * Initial username creation sets `usernameChangeCount = 0` so all 3 username changes remain available.
     */
    suspend fun completeInitialUsernameSetup(
        context: Context,
        currentUser: ChesseraAuthUser,
        displayNameRaw: String,
        usernameRaw: String
    ): AuthActionResult {
        val cleanUsername = usernameRaw.trim().removePrefix("@")
        val usernameLower = cleanUsername.lowercase()

        if (cleanUsername.isEmpty()) {
            return AuthActionResult.Error("Creating a username is compulsory for first-time sign-up.")
        }
        if (!usernameRegex.matches(cleanUsername)) {
            return AuthActionResult.Error("Username must be 3–20 characters (letters, numbers, underscores).")
        }

        val cleanDisplayName = displayNameRaw.trim().ifBlank {
            currentUser.displayName.takeIf { it.isNotBlank() } ?: cleanUsername
        }
        if (cleanDisplayName.length > 40) {
            return AuthActionResult.Error("Name must be 40 characters or fewer.")
        }

        val uid = auth.currentUser?.uid ?: currentUser.uid
        val localOwner = getLocalUsernameOwner(context, usernameLower)
        if (localOwner != null && localOwner != uid) {
            return AuthActionResult.Error("Username @$cleanUsername is already taken.")
        }

        return try {
            try {
                val existingDoc = firestore.collection("usernames").document(usernameLower).get().await()
                if (existingDoc.exists()) {
                    val ownerUid = existingDoc.getString("uid")
                    if (!ownerUid.isNullOrBlank() && ownerUid != uid) {
                        return AuthActionResult.Error("Username @$cleanUsername is already taken.")
                    }
                }
            } catch (_: Exception) {
                // Offline fallback
            }

            val fbUser = auth.currentUser
            if (fbUser != null) {
                try {
                    fbUser.updateProfile(
                        UserProfileChangeRequest.Builder()
                            .setDisplayName(cleanDisplayName)
                            .build()
                    ).await()
                } catch (_: Exception) {
                }
            }

            val email = fbUser?.email ?: currentUser.email.orEmpty()
            try {
                val usernamePayload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "username" to cleanUsername,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank()) {
                    usernamePayload["email"] = email
                }
                firestore.collection("usernames").document(usernameLower)
                    .set(usernamePayload)
                    .await()

                val userPayload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to cleanDisplayName,
                    "username" to cleanUsername,
                    "usernameLower" to usernameLower,
                    "usernameChangeCount" to 0,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank()) {
                    userPayload["email"] = email
                }
                firestore.collection("users").document(uid)
                    .set(userPayload, SetOptions.merge())
                    .await()
            } catch (_: Exception) {
                // Local cache below still persists compulsory username
            }

            saveCachedProfile(
                context = context,
                uid = uid,
                displayName = cleanDisplayName,
                username = cleanUsername,
                changeCount = 0
            )

            val updatedUser = currentUser.copy(
                uid = uid,
                displayName = cleanDisplayName,
                username = cleanUsername,
                usernameChangeCount = 0,
                needsInitialUsername = false
            )
            AuthActionResult.Success(
                user = updatedUser,
                message = "Welcome @$cleanUsername! (3 of 3 username changes available)"
            )
        } catch (e: Exception) {
            AuthActionResult.Error(mapFirebaseError(e))
        }
    }

    /**
     * Updates the player's Display Name and/or @username from Profile -> Manage Profile.
     * - Display Name can be edited anytime without limit.
     * - Username can only be changed up to [MAX_USERNAME_CHANGES] (3) times after initial creation.
     */
    suspend fun updateUserProfile(
        context: Context,
        currentUser: ChesseraAuthUser,
        newDisplayNameRaw: String,
        newUsernameRaw: String
    ): AuthActionResult {
        val cleanDisplayName = newDisplayNameRaw.trim()
        val cleanUsername = newUsernameRaw.trim().removePrefix("@")
        val newUsernameLower = cleanUsername.lowercase()

        if (cleanDisplayName.isEmpty()) {
            return AuthActionResult.Error("Name cannot be empty.")
        }
        if (cleanDisplayName.length > 40) {
            return AuthActionResult.Error("Name must be 40 characters or fewer.")
        }

        // Guest Mode has no @username — only Display Name can be updated in Guest Mode
        if (currentUser.isAnonymous) {
            val uid = auth.currentUser?.uid ?: currentUser.uid
            if (cleanDisplayName == currentUser.displayName) {
                return AuthActionResult.Info("Your display name is already up to date.")
            }
            val fbUser = auth.currentUser
            if (fbUser != null) {
                try {
                    fbUser.updateProfile(
                        UserProfileChangeRequest.Builder()
                            .setDisplayName(cleanDisplayName)
                            .build()
                    ).await()
                } catch (_: Exception) {
                }
            }
            saveCachedProfile(
                context = context,
                uid = uid,
                displayName = cleanDisplayName,
                username = null,
                changeCount = 0
            )
            return AuthActionResult.Success(
                user = currentUser.copy(
                    displayName = cleanDisplayName,
                    username = null,
                    usernameChangeCount = 0,
                    needsInitialUsername = false
                ),
                message = "Display name updated to $cleanDisplayName."
            )
        }

        if (cleanUsername.isEmpty()) {
            return AuthActionResult.Error("Username is compulsory and cannot be empty.")
        }
        if (!usernameRegex.matches(cleanUsername)) {
            return AuthActionResult.Error("Username must be 3–20 characters (letters, numbers, underscores).")
        }

        val uid = auth.currentUser?.uid ?: currentUser.uid
        val existingUsername = currentUser.username?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }
            ?: getCachedUsername(context, uid)
        val isInitialCreation = existingUsername.isNullOrBlank()
        val isUsernameChanged = !isInitialCreation && (cleanUsername != existingUsername)
        val isDisplayNameChanged = (cleanDisplayName != currentUser.displayName)

        if (!isInitialCreation && !isUsernameChanged && !isDisplayNameChanged) {
            return AuthActionResult.Info("Your profile is already up to date.")
        }

        var remoteChangeCount = 0
        if (uid != "offline-guest" && !currentUser.isAnonymous) {
            try {
                val userDoc = firestore.collection("users").document(uid).get().await()
                if (userDoc.exists()) {
                    remoteChangeCount = (userDoc.getLong("usernameChangeCount")?.toInt() ?: 0)
                        .coerceIn(0, MAX_USERNAME_CHANGES)
                }
            } catch (_: Exception) {
            }
        }

        val currentChangeCount = maxOf(
            currentUser.usernameChangeCount,
            getCachedUsernameChangeCount(context, uid),
            remoteChangeCount
        ).coerceIn(0, MAX_USERNAME_CHANGES)

        if (isUsernameChanged && currentChangeCount >= MAX_USERNAME_CHANGES) {
            return AuthActionResult.Error(
                "You have already changed your username $MAX_USERNAME_CHANGES times. Username can no longer be changed."
            )
        }

        if (isInitialCreation || isUsernameChanged) {
            val localOwner = getLocalUsernameOwner(context, newUsernameLower)
            if (localOwner != null && localOwner != uid) {
                return AuthActionResult.Error("Username @$cleanUsername is already taken.")
            }

            if (uid != "offline-guest" && !currentUser.isAnonymous) {
                val oldLower = existingUsername?.lowercase().orEmpty()
                if (newUsernameLower != oldLower) {
                    try {
                        val existingDoc = firestore.collection("usernames").document(newUsernameLower).get().await()
                        if (existingDoc.exists()) {
                            val ownerUid = existingDoc.getString("uid")
                            if (!ownerUid.isNullOrBlank() && ownerUid != uid) {
                                return AuthActionResult.Error("Username @$cleanUsername is already taken.")
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }

        val nextChangeCount = if (isUsernameChanged) {
            (currentChangeCount + 1).coerceAtMost(MAX_USERNAME_CHANGES)
        } else {
            currentChangeCount
        }

        val fbUser = auth.currentUser
        if (fbUser != null && isDisplayNameChanged) {
            try {
                fbUser.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanDisplayName)
                        .build()
                ).await()
            } catch (_: Exception) {
            }
        }

        if (uid != "offline-guest" && !currentUser.isAnonymous) {
            val email = fbUser?.email ?: currentUser.email.orEmpty()
            try {
                if (isInitialCreation || isUsernameChanged) {
                    val usernamePayload = hashMapOf<String, Any>(
                        "uid" to uid,
                        "username" to cleanUsername,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (email.isNotBlank()) {
                        usernamePayload["email"] = email
                    }
                    firestore.collection("usernames").document(newUsernameLower)
                        .set(usernamePayload)
                        .await()

                    val oldLower = existingUsername?.lowercase().orEmpty()
                    if (oldLower.isNotBlank() && oldLower != newUsernameLower) {
                        try {
                            firestore.collection("usernames").document(oldLower).delete().await()
                        } catch (_: Exception) {
                        }
                    }
                }

                val userPayload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to cleanDisplayName,
                    "username" to cleanUsername,
                    "usernameLower" to newUsernameLower,
                    "usernameChangeCount" to nextChangeCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank()) {
                    userPayload["email"] = email
                }
                firestore.collection("users").document(uid)
                    .set(userPayload, SetOptions.merge())
                    .await()
            } catch (_: Exception) {
                // Local cache below still persists changes reliably
            }
        }

        saveCachedProfile(
            context = context,
            uid = uid,
            displayName = cleanDisplayName,
            username = cleanUsername,
            changeCount = nextChangeCount,
            previousUsername = existingUsername
        )

        val updatedUser = currentUser.copy(
            displayName = cleanDisplayName,
            username = cleanUsername,
            usernameChangeCount = nextChangeCount,
            needsInitialUsername = false
        )

        val remaining = MAX_USERNAME_CHANGES - nextChangeCount
        val successMsg = when {
            isUsernameChanged -> {
                "Profile saved! Username changed to @$cleanUsername ($remaining of $MAX_USERNAME_CHANGES changes remaining)."
            }
            isInitialCreation -> {
                "Profile saved! Username @$cleanUsername created ($remaining of $MAX_USERNAME_CHANGES changes remaining)."
            }
            else -> {
                "Name updated to $cleanDisplayName."
            }
        }

        return AuthActionResult.Success(
            user = updatedUser,
            message = successMsg
        )
    }

    /**
     * Sends a password reset email (accepts either email address or @username).
     */
    suspend fun sendPasswordReset(identifierRaw: String): AuthActionResult {
        val identifier = identifierRaw.trim()
        if (identifier.isEmpty()) {
            return AuthActionResult.Error("Enter your email or username first to reset your password.")
        }
        return try {
            val email = if (identifier.contains("@") && !identifier.startsWith("@")) {
                identifier
            } else {
                val cleanUsername = identifier.removePrefix("@").trim().lowercase()
                val doc = firestore.collection("usernames").document(cleanUsername).get().await()
                doc.getString("email")?.takeIf { it.isNotBlank() }
                    ?: return AuthActionResult.Error("No email found for @$cleanUsername.")
            }
            auth.sendPasswordResetEmail(email).await()
            AuthActionResult.Info("Password reset link sent to $email.")
        } catch (e: Exception) {
            AuthActionResult.Error(mapFirebaseError(e))
        }
    }

    /**
     * Signs in anonymously as a Guest using Firebase Anonymous Auth (free Spark plan).
     * If the device is completely offline on first launch, falls back gracefully to a local Guest session
     * so offline play remains accessible while keeping Sign Out & account linking consistent.
     */
    suspend fun signInAsGuest(context: Context): AuthActionResult {
        return try {
            val guestUser = auth.signInAnonymously().await().user
                ?: return AuthActionResult.Error("Guest sign-in failed. Please try again.")
            setOfflineGuestActive(context, false)
            val cachedName = getCachedDisplayName(context, guestUser.uid)
            AuthActionResult.Success(
                user = guestUser.toAuthUser(
                    username = null,
                    customDisplayName = cachedName,
                    usernameChangeCount = 0,
                    needsInitialUsername = false
                ),
                message = "Continuing as Guest"
            )
        } catch (_: FirebaseNetworkException) {
            setOfflineGuestActive(context, true)
            AuthActionResult.Success(
                user = offlineGuestUser(context),
                message = "Continuing as Offline Guest"
            )
        } catch (e: Exception) {
            AuthActionResult.Error(mapFirebaseError(e))
        }
    }

    /**
     * Signs out cleanly from Firebase Auth, offline Guest fallback, AND Jetpack Credential Manager
     * so the next launch/sign-in prompts cleanly without stale auto-selected credentials.
     */
    suspend fun signOut(context: Context): AuthActionResult {
        return try {
            val fbUser = auth.currentUser
            if (fbUser != null && !fbUser.isAnonymous) {
                mergeAndSyncCareerWithFirestore(
                    context = context,
                    uid = fbUser.uid,
                    email = fbUser.email,
                    allowMergeFromGuest = false,
                    strictlyRestoreRemoteOnly = false
                )
            }
            setOfflineGuestActive(context, false)
            auth.signOut()
            try {
                val credentialManager = CredentialManager.create(context.findActivity() ?: context)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (_: ClearCredentialException) {
                // Credential Manager may have no active cached state (e.g. email/guest login)
            } catch (_: Exception) {
                // Non-fatal; Firebase session is already signed out
            }
            AuthActionResult.Info("Signed out cleanly.")
        } catch (e: Exception) {
            AuthActionResult.Error(e.localizedMessage ?: "Failed to sign out.")
        }
    }

    /**
     * Asynchronously backs up the active signed-in account's latest career stats, ELO,
     * unlocked engine difficulty levels, and match history to Cloud Firestore `users/{uid}`.
     */
    @JvmStatic
    fun syncCareerProgressToAccountAsync(context: Context) {
        val fbUser = auth.currentUser ?: return
        if (fbUser.isAnonymous) return
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            mergeAndSyncCareerWithFirestore(
                context = appCtx,
                uid = fbUser.uid,
                email = fbUser.email,
                allowMergeFromGuest = false,
                strictlyRestoreRemoteOnly = false
            )
        }
    }

    /**
     * Synchronizes career progress with Cloud Firestore (`users/{uid}`):
     * - If `strictlyRestoreRemoteOnly == true` (e.g. a Guest logs into a Google/Email account that was
     *   ALREADY previously connected to Chessera and has existing data): Guest data is NOT merged.
     *   Instead, local stats are overwritten strictly with the existing account's saved cloud data.
     * - If `allowMergeFromGuest == true` and the Google/Email account has NO previous integration:
     *   the Guest's career progress is merged into the brand-new account.
     */
    private suspend fun mergeAndSyncCareerWithFirestore(
        context: Context,
        uid: String,
        email: String?,
        allowMergeFromGuest: Boolean,
        strictlyRestoreRemoteOnly: Boolean
    ) {
        if (uid.isBlank() || uid == "offline-guest") return
        val settings = SoundAndSettingsManager(context)
        val localPlayed = settings.gamesPlayed
        val localWon = settings.gamesWon
        val localLost = settings.gamesLost
        val localDrawn = settings.gamesDrawn
        val localStreak = settings.winStreak
        val localElo = settings.playerElo
        val localHistory = settings.rawMatchHistory.orEmpty()
        val localAnalysis = settings.rawLastGameAnalysisLog.orEmpty()
        val localUnlocked = settings.allUnlockedEngineLevels

        var remoteDocExists = false
        var remotePlayed = 0
        var remoteWon = 0
        var remoteLost = 0
        var remoteDrawn = 0
        var remoteStreak = 0
        var remoteElo = 1250
        var remoteHistory = ""
        var remoteAnalysis = ""
        val remoteUnlocked = HashMap<String, Int>()

        try {
            val userDoc = firestore.collection("users").document(uid).get().await()
            if (userDoc.exists()) {
                remoteDocExists = true
                remotePlayed = (userDoc.getLong("gamesPlayed")?.toInt() ?: 0).coerceAtLeast(0)
                remoteWon = (userDoc.getLong("gamesWon")?.toInt() ?: 0).coerceAtLeast(0)
                remoteLost = (userDoc.getLong("gamesLost")?.toInt() ?: 0).coerceAtLeast(0)
                remoteDrawn = (userDoc.getLong("gamesDrawn")?.toInt() ?: 0).coerceAtLeast(0)
                remoteStreak = (userDoc.getLong("winStreak")?.toInt() ?: 0).coerceAtLeast(0)
                remoteElo = (userDoc.getLong("playerElo")?.toInt() ?: 1250).coerceAtLeast(400)
                remoteHistory = userDoc.getString("matchHistoryRaw").orEmpty()
                remoteAnalysis = userDoc.getString("lastGameAnalysisLogRaw").orEmpty()

                val rawUnlockedMap = userDoc.get("unlockedEngineLevels") as? Map<*, *>
                rawUnlockedMap?.forEach { (k, v) ->
                    val engineKey = k?.toString().orEmpty()
                    val lvl = (v as? Number)?.toInt() ?: 1
                    if (engineKey.isNotBlank()) {
                        remoteUnlocked[engineKey] = lvl.coerceIn(1, SoundAndSettingsManager.DIFFICULTY_COUNT)
                    }
                }
            }
        } catch (_: Exception) {
        }

        // Case 1: Guest logged into a previously connected Google/Email account -> DO NOT MERGE Guest data!
        // Strictly restore ONLY the existing account's own saved Firestore data.
        if (strictlyRestoreRemoteOnly) {
            settings.applyMergedCareerStats(
                remotePlayed,
                remoteWon,
                remoteLost,
                remoteDrawn,
                remoteStreak,
                remoteElo,
                remoteHistory,
                remoteAnalysis,
                remoteUnlocked
            )
            return
        }

        // Case 2: Brand-new account with NO previous integration (`allowMergeFromGuest == true`)
        // OR normal ongoing sync for the already-active signed-in user.
        val finalPlayed: Int
        val finalWon: Int
        val finalLost: Int
        val finalDrawn: Int
        val finalStreak: Int
        val finalElo: Int
        val finalHistory: String
        val finalAnalysis: String
        val finalUnlocked = HashMap<String, Int>()

        if (allowMergeFromGuest && !remoteDocExists) {
            // Brand-new Google/Email account with no previous integration inherits Guest data
            finalPlayed = localPlayed
            finalWon = localWon
            finalLost = localLost
            finalDrawn = localDrawn
            finalStreak = localStreak
            finalElo = localElo
            finalHistory = localHistory
            finalAnalysis = localAnalysis
            finalUnlocked.putAll(localUnlocked)
        } else {
            // Normal sync for the active signed-in user
            finalPlayed = maxOf(localPlayed, remotePlayed)
            finalWon = maxOf(localWon, remoteWon)
            finalLost = maxOf(localLost, remoteLost)
            finalDrawn = maxOf(localDrawn, remoteDrawn)
            finalStreak = maxOf(localStreak, remoteStreak)
            finalElo = when {
                remotePlayed == 0 -> localElo
                localPlayed == 0 -> remoteElo
                else -> maxOf(localElo, remoteElo)
            }
            finalHistory = SoundAndSettingsManager.mergeRawMatchHistories(localHistory, remoteHistory)
            finalAnalysis = localAnalysis.ifBlank { remoteAnalysis }
            val allEngineKeys = (localUnlocked.keys + remoteUnlocked.keys).toSet()
            for (engId in allEngineKeys) {
                val locLvl = localUnlocked[engId] ?: 1
                val remLvl = remoteUnlocked[engId] ?: 1
                finalUnlocked[engId] = maxOf(locLvl, remLvl).coerceIn(1, SoundAndSettingsManager.DIFFICULTY_COUNT)
            }
        }

        settings.applyMergedCareerStats(
            finalPlayed,
            finalWon,
            finalLost,
            finalDrawn,
            finalStreak,
            finalElo,
            finalHistory,
            finalAnalysis,
            finalUnlocked
        )

        try {
            val careerPayload = hashMapOf<String, Any>(
                "uid" to uid,
                "gamesPlayed" to finalPlayed,
                "gamesWon" to finalWon,
                "gamesLost" to finalLost,
                "gamesDrawn" to finalDrawn,
                "winStreak" to finalStreak,
                "playerElo" to finalElo,
                "unlockedEngineLevels" to finalUnlocked,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (finalHistory.isNotBlank()) {
                careerPayload["matchHistoryRaw"] = finalHistory
            }
            if (finalAnalysis.isNotBlank()) {
                careerPayload["lastGameAnalysisLogRaw"] = finalAnalysis
            }
            if (!email.isNullOrBlank()) {
                careerPayload["email"] = email
            }
            if (allowMergeFromGuest) {
                careerPayload["mergedFromGuest"] = true
            }
            firestore.collection("users").document(uid)
                .set(careerPayload, SetOptions.merge())
                .await()

            val cachedUname = getCachedUsername(context, uid)?.trim()?.removePrefix("@")
            if (!cachedUname.isNullOrBlank()) {
                val publicStatsPayload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "username" to cachedUname,
                    "playerElo" to finalElo,
                    "gamesPlayed" to finalPlayed,
                    "gamesWon" to finalWon,
                    "gamesLost" to finalLost,
                    "gamesDrawn" to finalDrawn,
                    "winStreak" to finalStreak,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                getCachedDisplayName(context, uid)?.takeIf { it.isNotBlank() }?.let {
                    publicStatsPayload["displayName"] = it
                }
                if (!email.isNullOrBlank()) {
                    publicStatsPayload["email"] = email
                }
                try {
                    firestore.collection("usernames").document(cachedUname.lowercase())
                        .set(publicStatsPayload, SetOptions.merge())
                        .await()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Syncs Google user with Firestore and returns `(ChesseraAuthUser, didMergeGuestData)`.
     * Guest data is ONLY merged if `wasGuestSession == true` AND the Google account had NO previous
     * connection/integration with Chessera (`!hadPreviousIntegration`).
     */
    private suspend fun syncGoogleUserToFirestore(
        context: Context,
        user: FirebaseUser,
        wasGuestSession: Boolean = false,
        hadExistingAccountCollision: Boolean = false,
        guestCustomDisplayName: String? = null
    ): Pair<ChesseraAuthUser, Boolean> {
        var existingUsername: String? = getCachedUsername(context, user.uid)
        var existingDisplayName: String? = getCachedDisplayName(context, user.uid)
        var existingChangeCount: Int = getCachedUsernameChangeCount(context, user.uid)
        var hadPreviousFirestoreIntegration = false

        try {
            val userRef = firestore.collection("users").document(user.uid)
            val existing = userRef.get().await()
            if (existing.exists()) {
                val remoteUsername = existing.getString("username")?.takeIf { it.isNotBlank() }
                val remoteDisplayName = existing.getString("displayName")?.takeIf { it.isNotBlank() }
                val remoteCount = (existing.getLong("usernameChangeCount")?.toInt() ?: 0)
                    .coerceIn(0, MAX_USERNAME_CHANGES)
                val remoteHasProvider = !existing.getString("provider").isNullOrBlank()
                val remoteHasGames = (existing.getLong("gamesPlayed") ?: 0L) > 0L

                if (!remoteUsername.isNullOrBlank() || remoteHasProvider || remoteHasGames) {
                    hadPreviousFirestoreIntegration = true
                }
                if (!remoteUsername.isNullOrBlank()) {
                    existingUsername = remoteUsername
                }
                if (!remoteDisplayName.isNullOrBlank()) {
                    existingDisplayName = remoteDisplayName
                }
                existingChangeCount = maxOf(existingChangeCount, remoteCount)
            }
        } catch (_: Exception) {
            // Fall back to local cache
        }

        val hadPreviousIntegration = hadExistingAccountCollision ||
            hadPreviousFirestoreIntegration ||
            !existingUsername.isNullOrBlank()

        // Guest data can ONLY be merged when the Google account has NO previous integration with Chessera!
        val shouldMergeGuestIntoNewAccount = wasGuestSession && !hadPreviousIntegration
        val shouldRestoreExistingAccountOnly = wasGuestSession && hadPreviousIntegration

        val resolvedName = when {
            !existingDisplayName.isNullOrBlank() -> existingDisplayName!!
            shouldMergeGuestIntoNewAccount && !guestCustomDisplayName.isNullOrBlank() -> guestCustomDisplayName
            !user.displayName.isNullOrBlank() -> user.displayName!!
            !existingUsername.isNullOrBlank() -> existingUsername!!
            else -> "Chessera Player"
        }

        // First merge or restore career stats BEFORE writing user profile metadata
        mergeAndSyncCareerWithFirestore(
            context = context,
            uid = user.uid,
            email = user.email,
            allowMergeFromGuest = shouldMergeGuestIntoNewAccount,
            strictlyRestoreRemoteOnly = shouldRestoreExistingAccountOnly
        )

        try {
            val userRef = firestore.collection("users").document(user.uid)
            val payload = hashMapOf<String, Any>(
                "uid" to user.uid,
                "displayName" to resolvedName,
                "provider" to "google",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            user.email?.let { payload["email"] = it }
            user.photoUrl?.toString()?.let { payload["photoUrl"] = it }
            if (shouldMergeGuestIntoNewAccount) {
                payload["mergedFromGuest"] = true
            }
            userRef.set(payload, SetOptions.merge()).await()
        } catch (_: Exception) {
        }

        saveCachedProfile(
            context = context,
            uid = user.uid,
            displayName = resolvedName,
            username = existingUsername,
            changeCount = existingChangeCount
        )

        val authUser = user.toAuthUser(
            username = existingUsername,
            customDisplayName = resolvedName,
            usernameChangeCount = existingChangeCount,
            needsInitialUsername = existingUsername.isNullOrBlank()
        )
        return Pair(authUser, shouldMergeGuestIntoNewAccount)
    }

    private fun FirebaseUser.toAuthUser(
        username: String?,
        customDisplayName: String? = null,
        usernameChangeCount: Int = 0,
        needsInitialUsername: Boolean = false
    ): ChesseraAuthUser {
        val providerId = providerData
            .map { it.providerId }
            .firstOrNull { it != "firebase" }
            ?: if (isAnonymous) "anonymous" else "firebase"

        val label = when {
            isAnonymous -> "Guest"
            providerId == GoogleAuthProvider.PROVIDER_ID -> "Google"
            providerId == EmailAuthProvider.PROVIDER_ID -> "Email"
            else -> "Account"
        }

        val resolvedName = when {
            !customDisplayName.isNullOrBlank() -> customDisplayName
            !displayName.isNullOrBlank() -> displayName!!
            !username.isNullOrBlank() -> username
            !email.isNullOrBlank() -> email!!.substringBefore("@")
            isAnonymous -> "Guest Player"
            else -> "Chessera Player"
        }

        return ChesseraAuthUser(
            uid = uid,
            displayName = resolvedName,
            username = username,
            usernameChangeCount = usernameChangeCount.coerceIn(0, MAX_USERNAME_CHANGES),
            needsInitialUsername = needsInitialUsername,
            email = email,
            photoUrl = photoUrl?.toString(),
            isAnonymous = isAnonymous,
            providerLabel = label
        )
    }

    private fun mapFirebaseError(e: Exception): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least 6 characters."
        is FirebaseAuthInvalidCredentialsException -> "Invalid email/username or password."
        is FirebaseAuthInvalidUserException -> "No account exists with those credentials."
        is FirebaseAuthUserCollisionException -> "An account with this email already exists. Try signing in instead."
        is FirebaseException -> e.localizedMessage ?: "Authentication request failed."
        else -> e.localizedMessage ?: "Something went wrong. Please try again."
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
