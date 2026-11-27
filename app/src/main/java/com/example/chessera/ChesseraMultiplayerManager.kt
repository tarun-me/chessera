package com.example.chessera

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Random

/**
 * Represents a friend in the player's Chessera Friends list with real-time online status and career stats.
 */
data class ChesseraFriend(
    val uid: String,
    val displayName: String,
    val username: String,
    val isOnline: Boolean = false,
    val lastSeenMillis: Long = 0L,
    val eloRating: Int = 1250,
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val gamesDrawn: Int = 0,
    val gamesLost: Int = 0,
    val winStreak: Int = 0,
    val bannerBg: Int = 0,
    val bannerPiece: Int = 0,
    val bannerPieceWhite: Boolean = true,
    val bannerPieceStyle: Int = 0
)

/**
 * Public profile and ELO rating summary shown when tapping a friend's or opponent's profile icon.
 */
data class ChesseraPlayerPublicProfile(
    val uid: String = "",
    val displayName: String,
    val username: String,
    val eloRating: Int = 1250,
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val gamesDrawn: Int = 0,
    val gamesLost: Int = 0,
    val winStreak: Int = 0,
    val isOnline: Boolean = true,
    val bannerBg: Int = 0,
    val bannerPiece: Int = 0,
    val bannerPieceWhite: Boolean = true,
    val bannerPieceStyle: Int = 0
) {
    val rankTitle: String
        get() = when {
            eloRating >= 2200 -> "Grandmaster"
            eloRating >= 1900 -> "International Master"
            eloRating >= 1650 -> "FIDE Master"
            eloRating >= 1450 -> "Candidate Master"
            eloRating >= 1250 -> "Club Player"
            else -> "Rising Challenger"
        }

    val winRatePercent: Int
        get() = if (gamesPlayed > 0) ((gamesWon * 100) / gamesPlayed).coerceIn(0, 100) else 100
}

/**
 * Represents a live incoming or outgoing Friend Request.
 */
data class ChesseraFriendRequest(
    val requestId: String,
    val fromUid: String,
    val fromName: String,
    val fromUsername: String,
    val toUid: String,
    val toUsername: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Represents a live real-time Game Request / Match Invitation sent from one player to another.
 */
data class ChesseraGameInvite(
    val inviteId: String,
    val roomCode: String,
    val fromUid: String,
    val fromName: String,
    val fromUsername: String,
    val toUid: String,
    val toUsername: String,
    val status: String = "pending", // "pending", "accepted", "declined"
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Represents a real-time Online Multiplayer Chess Room identified by a 6-character Room Code.
 */
data class MultiplayerRoomSnapshot(
    val roomCode: String,
    val hostUid: String,
    val hostName: String,
    val hostUsername: String,
    val guestUid: String = "",
    val guestName: String = "",
    val guestUsername: String = "",
    val status: String = "waiting", // "waiting", "playing", "finished", "abandoned"
    val fen: String = "",
    val serializedGameState: String = "",
    val lastMoveUci: String = "",
    val moveCount: Int = 0,
    val isWhiteTurn: Boolean = true,
    val isGameOver: Boolean = false,
    val statusMessage: String = "",
    val lastMovedByUid: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

sealed class MultiplayerActionResult<out T> {
    data class Success<T>(val data: T, val message: String) : MultiplayerActionResult<T>()
    data class Error(val message: String) : MultiplayerActionResult<Nothing>()
}

/**
 * Manages real-time Online Multiplayer Rooms (via 6-char Room Code), Online Friends List,
 * Real-Time Presence (Online/Offline indicator), and Live Game Request Notifications
 * on the 100% free Firebase Spark plan using Cloud Firestore snapshot listeners.
 *
 * Uses owner-scoped dual-channel documents in `usernames/` (`room_<code>` owned by Host's `uid`
 * and `room_guest_<code>` owned by Guest's `uid`) so every write strictly satisfies
 * `request.resource.data.uid == request.auth.uid` and every read/listener satisfies `allow get: if true`.
 */
object ChesseraMultiplayerManager {

    private const val PREFS_MULTIPLAYER = "chessera_multiplayer_prefs"
    private const val KEY_PREFIX_FRIENDS = "friends_json_"
    private const val KEY_HANDLED_INVITES = "handled_invite_ids"
    private const val NOTIFICATION_CHANNEL_ID = "chessera_live_game_invites_v2"
    private const val ROOM_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val ONLINE_TIMEOUT_MS = 180_000L // 3 minutes heartbeat window

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val random = Random()

    private var activeHostRoomListener: ListenerRegistration? = null
    private var activeGuestRoomListener: ListenerRegistration? = null
    private var activeLegacyRoomListener: ListenerRegistration? = null
    private val activeInviteListeners = mutableListOf<ListenerRegistration>()

    @Volatile
    var activeRoomCode: String? = null
        private set

    @Volatile
    var localPlayerIsWhite: Boolean = true
        private set

    @Volatile
    var currentOpponentName: String = "Friend"
        private set

    @Volatile
    var currentOpponentUsername: String = ""
        private set

    @Volatile
    var currentOpponentDisplayName: String = "Friend"
        private set

    @Volatile
    var currentOpponentElo: Int = 1250
        private set

    @Volatile
    var lastKnownLocalElo: Int = 1250

    @Volatile
    var localBannerBg: Int = 0

    @Volatile
    var localBannerPiece: Int = 0

    @Volatile
    var localBannerPieceWhite: Boolean = true

    @Volatile
    var localBannerPieceStyle: Int = 0

    @Volatile
    var currentOpponentBannerBg: Int = 2
        private set

    @Volatile
    var currentOpponentBannerPiece: Int = 0
        private set

    @Volatile
    var currentOpponentBannerPieceWhite: Boolean = false
        private set

    @Volatile
    var currentOpponentBannerPieceStyle: Int = 0
        private set

    fun syncLocalBannerFromSettings(settings: SoundAndSettingsManager) {
        localBannerBg = settings.profileBannerBg
        localBannerPiece = settings.profileBannerPiece
        localBannerPieceWhite = settings.isProfileBannerPieceWhite
        localBannerPieceStyle = settings.profileBannerPieceStyle
    }

    fun currentOpponentAvatarStyle(): ProfileAvatarStyle = ProfileAvatarStyle(
        bannerBgId = currentOpponentBannerBg,
        bannerPieceId = currentOpponentBannerPiece,
        bannerPieceWhite = currentOpponentBannerPieceWhite,
        bannerPieceStyle = currentOpponentBannerPieceStyle
    )

    private var lastNotifiedInviteId: String? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_MULTIPLAYER, Context.MODE_PRIVATE)

    private fun isInviteAlreadyHandled(context: Context, inviteId: String): Boolean {
        val set = prefs(context).getStringSet(KEY_HANDLED_INVITES, emptySet()) ?: emptySet()
        return set.contains(inviteId)
    }

    private fun markInviteHandled(context: Context, inviteId: String) {
        val existing = prefs(context).getStringSet(KEY_HANDLED_INVITES, emptySet())?.toMutableSet() ?: mutableSetOf()
        existing.add(inviteId)
        // Keep bounded size
        val trimmed = if (existing.size > 100) existing.toList().takeLast(80).toSet() else existing
        prefs(context).edit().putStringSet(KEY_HANDLED_INVITES, trimmed).apply()
    }

    /**
     * Ensures there is an active Firebase Auth session (`request.auth != null`) before writing
     * to Cloud Firestore, automatically signing in anonymously if the user was in offline-guest mode.
     */
    private suspend fun ensureFirebaseAuthUid(fallbackUid: String): String {
        val current = auth.currentUser
        if (current != null) return current.uid
        return try {
            auth.signInAnonymously().await().user?.uid ?: fallbackUid
        } catch (_: Exception) {
            fallbackUid
        }
    }

    fun generateRoomCode(): String {
        val sb = StringBuilder(6)
        for (i in 0 until 6) {
            sb.append(ROOM_CHARS[random.nextInt(ROOM_CHARS.length)])
        }
        return sb.toString()
    }

    // =========================================================================
    // 1. REAL-TIME ONLINE PRESENCE HEARTBEAT
    // =========================================================================

    suspend fun updatePresence(user: ChesseraAuthUser?, isOnline: Boolean) {
        if (user == null || user.isAnonymous) return
        val realUid = auth.currentUser?.uid ?: user.uid
        val now = System.currentTimeMillis()
        val payload = hashMapOf<String, Any>(
            "uid" to realUid,
            "isOnline" to isOnline,
            "lastSeenMillis" to now,
            "displayName" to user.displayName,
            "bannerBg" to localBannerBg,
            "bannerPiece" to localBannerPiece,
            "bannerPieceWhite" to localBannerPieceWhite,
            "bannerPieceStyle" to localBannerPieceStyle,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        user.email?.takeIf { it.isNotBlank() }?.let { payload["email"] = it }
        user.username?.takeIf { it.isNotBlank() }?.let { uname ->
            payload["username"] = uname
            try {
                firestore.collection("usernames").document(uname.lowercase())
                    .set(payload, SetOptions.merge())
                    .await()
            } catch (_: Exception) {
            }
        }
        try {
            firestore.collection("users").document(realUid)
                .set(payload, SetOptions.merge())
                .await()
        } catch (_: Exception) {
        }
    }

    // =========================================================================
    // 2. FRIENDS MANAGEMENT (ADD BY @USERNAME, REMOVE, LIVE ONLINE STATUS)
    // =========================================================================

    fun loadCachedFriends(context: Context, myUid: String): List<ChesseraFriend> {
        val raw = prefs(context).getString(KEY_PREFIX_FRIENDS + myUid, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ChesseraFriend>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val uname = obj.optString("username").trim()
                if (uname.isNotEmpty()) {
                    list.add(
                        ChesseraFriend(
                            uid = obj.optString("uid", uname.lowercase()),
                            displayName = obj.optString("displayName", uname),
                            username = uname,
                            isOnline = obj.optBoolean("isOnline", false),
                            lastSeenMillis = obj.optLong("lastSeenMillis", 0L),
                            eloRating = obj.optInt("eloRating", 1250).coerceAtLeast(400),
                            gamesPlayed = obj.optInt("gamesPlayed", 0).coerceAtLeast(0),
                            gamesWon = obj.optInt("gamesWon", 0).coerceAtLeast(0),
                            gamesDrawn = obj.optInt("gamesDrawn", 0).coerceAtLeast(0),
                            gamesLost = obj.optInt("gamesLost", 0).coerceAtLeast(0),
                            winStreak = obj.optInt("winStreak", 0).coerceAtLeast(0)
                        )
                    )
                }
            }
            list.sortedWith(compareByDescending<ChesseraFriend> { it.isOnline }.thenBy { it.displayName.lowercase() })
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCachedFriends(context: Context, myUid: String, friends: List<ChesseraFriend>) {
        val arr = JSONArray()
        friends.distinctBy { it.username.lowercase() }.forEach { f ->
            val obj = JSONObject()
            obj.put("uid", f.uid)
            obj.put("displayName", f.displayName)
            obj.put("username", f.username)
            obj.put("isOnline", f.isOnline)
            obj.put("lastSeenMillis", f.lastSeenMillis)
            obj.put("eloRating", f.eloRating)
            obj.put("gamesPlayed", f.gamesPlayed)
            obj.put("gamesWon", f.gamesWon)
            obj.put("gamesDrawn", f.gamesDrawn)
            obj.put("gamesLost", f.gamesLost)
            obj.put("winStreak", f.winStreak)
            arr.put(obj)
        }
        prefs(context).edit().putString(KEY_PREFIX_FRIENDS + myUid, arr.toString()).apply()
    }

    /**
     * Fetches the user's friends list from Cloud Firestore (`users/{uid}` and `usernames/{usernameLower}`)
     * and enriches each friend with their live online status.
     */
    suspend fun fetchFriendsWithLiveStatus(
        context: Context,
        currentUser: ChesseraAuthUser
    ): List<ChesseraFriend> {
        if (currentUser.isAnonymous) return emptyList()
        val realUid = auth.currentUser?.uid ?: currentUser.uid
        val cached = loadCachedFriends(context, currentUser.uid).associateBy { it.username.lowercase() }.toMutableMap()

        try {
            val userDoc = firestore.collection("users").document(realUid).get().await()
            val remoteFriends = userDoc.get("friendsList") as? List<*>
            remoteFriends?.forEach { entry ->
                val rawStr = entry?.toString().orEmpty()
                val parts = rawStr.split("|")
                if (parts.size >= 2) {
                    val fUid = parts[0]
                    val fUname = parts[1]
                    val fName = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: fUname
                    if (fUname.isNotBlank()) {
                        cached.putIfAbsent(
                            fUname.lowercase(),
                            ChesseraFriend(uid = fUid, displayName = fName, username = fUname)
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        val myUnameLower = currentUser.username?.lowercase().orEmpty()
        if (myUnameLower.isNotBlank()) {
            try {
                val unameDoc = firestore.collection("usernames").document(myUnameLower).get().await()
                val remoteFriends = unameDoc.get("friendsList") as? List<*>
                remoteFriends?.forEach { entry ->
                    val rawStr = entry?.toString().orEmpty()
                    val parts = rawStr.split("|")
                    if (parts.size >= 2) {
                        val fUid = parts[0]
                        val fUname = parts[1]
                        val fName = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: fUname
                        if (fUname.isNotBlank()) {
                            cached.putIfAbsent(
                                fUname.lowercase(),
                                ChesseraFriend(uid = fUid, displayName = fName, username = fUname)
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val now = System.currentTimeMillis()
        val refreshed = mutableListOf<ChesseraFriend>()
        for (friend in cached.values) {
            var isOnline = friend.isOnline
            var lastSeen = friend.lastSeenMillis
            var displayName = friend.displayName
            var resolvedUid = friend.uid
            var eloRating = friend.eloRating
            var gamesPlayed = friend.gamesPlayed
            var gamesWon = friend.gamesWon
            var gamesDrawn = friend.gamesDrawn
            var gamesLost = friend.gamesLost
            var winStreak = friend.winStreak
            try {
                val fDoc = firestore.collection("usernames").document(friend.username.lowercase()).get().await()
                if (fDoc.exists()) {
                    resolvedUid = fDoc.getString("uid")?.takeIf { it.isNotBlank() } ?: resolvedUid
                    displayName = fDoc.getString("displayName")?.takeIf { it.isNotBlank() }
                        ?: fDoc.getString("username")?.takeIf { it.isNotBlank() }
                        ?: displayName
                    val remoteOnline = fDoc.getBoolean("isOnline") ?: false
                    val remoteLastSeen = fDoc.getLong("lastSeenMillis") ?: 0L
                    lastSeen = remoteLastSeen
                    isOnline = remoteOnline && (remoteLastSeen == 0L || (now - remoteLastSeen) < ONLINE_TIMEOUT_MS)
                    fDoc.getLong("playerElo")?.toInt()?.takeIf { it >= 400 }?.let { eloRating = it }
                    fDoc.getLong("gamesPlayed")?.toInt()?.takeIf { it >= 0 }?.let { gamesPlayed = it }
                    fDoc.getLong("gamesWon")?.toInt()?.takeIf { it >= 0 }?.let { gamesWon = it }
                    fDoc.getLong("gamesDrawn")?.toInt()?.takeIf { it >= 0 }?.let { gamesDrawn = it }
                    fDoc.getLong("gamesLost")?.toInt()?.takeIf { it >= 0 }?.let { gamesLost = it }
                    fDoc.getLong("winStreak")?.toInt()?.takeIf { it >= 0 }?.let { winStreak = it }
                }
            } catch (_: Exception) {
            }
            refreshed.add(
                friend.copy(
                    uid = resolvedUid,
                    displayName = displayName,
                    isOnline = isOnline,
                    lastSeenMillis = lastSeen,
                    eloRating = eloRating,
                    gamesPlayed = gamesPlayed,
                    gamesWon = gamesWon,
                    gamesDrawn = gamesDrawn,
                    gamesLost = gamesLost,
                    winStreak = winStreak
                )
            )
        }

        val sorted = refreshed.sortedWith(
            compareByDescending<ChesseraFriend> { it.isOnline }.thenBy { it.displayName.lowercase() }
        )
        saveCachedFriends(context, currentUser.uid, sorted)
        return sorted
    }

    /**
     * Adds a friend by their `@username` (looks up `usernames/{usernameLower}` in Cloud Firestore).
     */
    suspend fun addFriendByUsername(
        context: Context,
        currentUser: ChesseraAuthUser,
        targetUsernameRaw: String
    ): MultiplayerActionResult<ChesseraFriend> {
        if (currentUser.isAnonymous || currentUser.username.isNullOrBlank()) {
            return MultiplayerActionResult.Error("Sign in with Google or Email and create a @username to add friends.")
        }

        val cleanTarget = targetUsernameRaw.trim().removePrefix("@")
        val targetLower = cleanTarget.lowercase()
        if (cleanTarget.isEmpty()) {
            return MultiplayerActionResult.Error("Enter your friend's @username.")
        }
        if (targetLower == currentUser.username.lowercase()) {
            return MultiplayerActionResult.Error("You cannot add yourself as a friend.")
        }

        return try {
            val targetDoc = firestore.collection("usernames").document(targetLower).get().await()
            if (!targetDoc.exists()) {
                return MultiplayerActionResult.Error("No player found with username @$cleanTarget.")
            }

            val friendUid = targetDoc.getString("uid").orEmpty().ifBlank { targetLower }
            val friendUsername = targetDoc.getString("username")?.takeIf { it.isNotBlank() } ?: cleanTarget
            var friendDisplayName = targetDoc.getString("displayName")?.takeIf { it.isNotBlank() } ?: friendUsername
            val remoteOnline = targetDoc.getBoolean("isOnline") ?: false
            val remoteLastSeen = targetDoc.getLong("lastSeenMillis") ?: 0L
            val isOnline = remoteOnline && (remoteLastSeen == 0L || (System.currentTimeMillis() - remoteLastSeen) < ONLINE_TIMEOUT_MS)
            var friendElo = (targetDoc.getLong("playerElo")?.toInt() ?: 1250).coerceAtLeast(400)
            var friendPlayed = (targetDoc.getLong("gamesPlayed")?.toInt() ?: 0).coerceAtLeast(0)
            var friendWon = (targetDoc.getLong("gamesWon")?.toInt() ?: 0).coerceAtLeast(0)
            var friendDrawn = (targetDoc.getLong("gamesDrawn")?.toInt() ?: 0).coerceAtLeast(0)
            var friendLost = (targetDoc.getLong("gamesLost")?.toInt() ?: 0).coerceAtLeast(0)
            var friendStreak = (targetDoc.getLong("winStreak")?.toInt() ?: 0).coerceAtLeast(0)

            if (friendUid != targetLower) {
                try {
                    val userDoc = firestore.collection("users").document(friendUid).get().await()
                    if (userDoc.exists()) {
                        friendDisplayName = userDoc.getString("displayName")?.takeIf { it.isNotBlank() } ?: friendDisplayName
                        userDoc.getLong("playerElo")?.toInt()?.takeIf { it >= 400 }?.let { friendElo = it }
                        userDoc.getLong("gamesPlayed")?.toInt()?.takeIf { it >= 0 }?.let { friendPlayed = it }
                        userDoc.getLong("gamesWon")?.toInt()?.takeIf { it >= 0 }?.let { friendWon = it }
                        userDoc.getLong("gamesDrawn")?.toInt()?.takeIf { it >= 0 }?.let { friendDrawn = it }
                        userDoc.getLong("gamesLost")?.toInt()?.takeIf { it >= 0 }?.let { friendLost = it }
                        userDoc.getLong("winStreak")?.toInt()?.takeIf { it >= 0 }?.let { friendStreak = it }
                    }
                } catch (_: Exception) {
                }
            }

            val newFriend = ChesseraFriend(
                uid = friendUid,
                displayName = friendDisplayName,
                username = friendUsername,
                isOnline = isOnline,
                lastSeenMillis = remoteLastSeen,
                eloRating = friendElo,
                gamesPlayed = friendPlayed,
                gamesWon = friendWon,
                gamesDrawn = friendDrawn,
                gamesLost = friendLost,
                winStreak = friendStreak
            )

            val existing = loadCachedFriends(context, currentUser.uid).toMutableList()
            existing.removeAll { it.username.equals(friendUsername, ignoreCase = true) }
            existing.add(0, newFriend)
            saveCachedFriends(context, currentUser.uid, existing)

            val realUid = auth.currentUser?.uid ?: currentUser.uid
            val friendSerializedEntry = "$friendUid|$friendUsername|$friendDisplayName"

            try {
                firestore.collection("users").document(realUid)
                    .set(
                        mapOf(
                            "uid" to realUid,
                            "friendsList" to FieldValue.arrayUnion(friendSerializedEntry)
                        ),
                        SetOptions.merge()
                    )
                    .await()
            } catch (_: Exception) {
            }

            try {
                firestore.collection("usernames").document(currentUser.username.lowercase())
                    .set(
                        mapOf(
                            "uid" to realUid,
                            "username" to currentUser.username,
                            "friendsList" to FieldValue.arrayUnion(friendSerializedEntry)
                        ),
                        SetOptions.merge()
                    )
                    .await()
            } catch (_: Exception) {
            }

            MultiplayerActionResult.Success(
                data = newFriend,
                message = "Added @$friendUsername to your Friends list!"
            )
        } catch (e: Exception) {
            MultiplayerActionResult.Error(e.localizedMessage ?: "Failed to add friend. Check your connection.")
        }
    }

    suspend fun removeFriend(
        context: Context,
        currentUser: ChesseraAuthUser,
        friend: ChesseraFriend
    ): List<ChesseraFriend> {
        val updated = loadCachedFriends(context, currentUser.uid)
            .filterNot { it.username.equals(friend.username, ignoreCase = true) }
        saveCachedFriends(context, currentUser.uid, updated)

        val realUid = auth.currentUser?.uid ?: currentUser.uid
        val entry = "${friend.uid}|${friend.username}|${friend.displayName}"
        try {
            firestore.collection("users").document(realUid)
                .update("friendsList", FieldValue.arrayRemove(entry))
                .await()
        } catch (_: Exception) {
        }
        currentUser.username?.lowercase()?.let { myLower ->
            try {
                firestore.collection("usernames").document(myLower)
                    .update("friendsList", FieldValue.arrayRemove(entry))
                    .await()
            } catch (_: Exception) {
            }
        }
        return updated
    }

    // =========================================================================
    // 3. MULTIPLAYER ROOM CREATION & ROOM CODE JOINING
    //    Uses owner-scoped documents in `usernames/`:
    //    - `usernames/room_<codeLower>` (owned & written by Host, read by both)
    //    - `usernames/room_guest_<codeLower>` (owned & written by Guest, read by both)
    // =========================================================================

    private fun hostRoomDocRef(roomCode: String) =
        firestore.collection("usernames").document("room_${roomCode.trim().lowercase()}")

    private fun guestRoomDocRef(roomCode: String) =
        firestore.collection("usernames").document("room_guest_${roomCode.trim().lowercase()}")

    private fun legacyRoomDocRef(roomCode: String) =
        firestore.collection("multiplayer_rooms").document(roomCode.trim().uppercase())

    /**
     * Fetches the public profile (Display Name, @username, ELO Rating, Rank Title, Win/Loss stats, Online status)
     * for a friend or active online match opponent.
     */
    suspend fun fetchPlayerPublicProfile(
        rawIdentifierOrUsername: String,
        activeRoomCodeForMatch: String? = null,
        fallbackDisplayName: String? = null,
        fallbackElo: Int = 1250
    ): ChesseraPlayerPublicProfile {
        val cleanInput = rawIdentifierOrUsername.trim().removePrefix("@")
        var resolvedUsername = cleanInput.ifBlank { currentOpponentUsername }
        var resolvedDisplayName = fallbackDisplayName?.takeIf { it.isNotBlank() && !it.startsWith("@") }
            ?: currentOpponentDisplayName.takeIf { it.isNotBlank() && it != "Friend" && it != "Waiting..." }
            ?: resolvedUsername.ifBlank { "Friend" }
        var resolvedUid = ""
        var resolvedElo = if (fallbackElo >= 400) fallbackElo else currentOpponentElo.coerceAtLeast(1250)
        var gamesPlayed = 0
        var gamesWon = 0
        var gamesDrawn = 0
        var gamesLost = 0
        var winStreak = 0
        var isOnline = true
        var bannerBg = currentOpponentBannerBg
        var bannerPiece = currentOpponentBannerPiece
        var bannerPieceWhite = currentOpponentBannerPieceWhite
        var bannerPieceStyle = currentOpponentBannerPieceStyle

        // 1. If inside an active online room match, inspect the room channels for the opponent's username/name/elo
        val roomCode = (activeRoomCodeForMatch?.takeIf { it.isNotBlank() } ?: activeRoomCode).orEmpty().trim().uppercase()
        if (roomCode.isNotBlank()) {
            try {
                val hDoc = hostRoomDocRef(roomCode).get().await()
                val gDoc = guestRoomDocRef(roomCode).get().await()
                val myUid = auth.currentUser?.uid.orEmpty()
                val hostUid = hDoc.getString("hostUid").orEmpty()
                val opponentIsGuest = (hostUid.isNotBlank() && hostUid == myUid) || localPlayerIsWhite

                if (opponentIsGuest) {
                    val gUname = gDoc.getString("guestUsername")?.takeIf { it.isNotBlank() }
                        ?: hDoc.getString("guestUsername").orEmpty()
                    val gName = gDoc.getString("guestName")?.takeIf { it.isNotBlank() }
                        ?: hDoc.getString("guestName").orEmpty()
                    val gUid = gDoc.getString("guestUid")?.takeIf { it.isNotBlank() }
                        ?: hDoc.getString("guestUid").orEmpty()
                    val gElo = gDoc.getLong("guestElo")?.toInt()
                        ?: hDoc.getLong("guestElo")?.toInt()
                    if (gUname.isNotBlank()) resolvedUsername = gUname.removePrefix("@")
                    if (gName.isNotBlank()) resolvedDisplayName = gName
                    if (gUid.isNotBlank()) resolvedUid = gUid
                    if (gElo != null && gElo >= 400) resolvedElo = gElo
                } else {
                    val hUname = hDoc.getString("hostUsername").orEmpty()
                    val hName = hDoc.getString("hostName").orEmpty()
                    val hElo = hDoc.getLong("hostElo")?.toInt()
                    if (hUname.isNotBlank()) resolvedUsername = hUname.removePrefix("@")
                    if (hName.isNotBlank()) resolvedDisplayName = hName
                    if (hostUid.isNotBlank()) resolvedUid = hostUid
                    if (hElo != null && hElo >= 400) resolvedElo = hElo
                }
            } catch (_: Exception) {
            }
        }

        // 2. Look up `usernames/{usernameLower}` (publicly readable via `allow get: if true`)
        val lookupLower = resolvedUsername.trim().removePrefix("@").lowercase()
        if (lookupLower.isNotBlank() && !lookupLower.startsWith("room_")) {
            try {
                val uDoc = firestore.collection("usernames").document(lookupLower).get().await()
                if (uDoc.exists()) {
                    resolvedUid = uDoc.getString("uid")?.takeIf { it.isNotBlank() } ?: resolvedUid
                    resolvedUsername = uDoc.getString("username")?.takeIf { it.isNotBlank() } ?: resolvedUsername
                    resolvedDisplayName = uDoc.getString("displayName")?.takeIf { it.isNotBlank() } ?: resolvedDisplayName
                    uDoc.getLong("playerElo")?.toInt()?.takeIf { it >= 400 }?.let { resolvedElo = it }
                    uDoc.getLong("gamesPlayed")?.toInt()?.takeIf { it >= 0 }?.let { gamesPlayed = it }
                    uDoc.getLong("gamesWon")?.toInt()?.takeIf { it >= 0 }?.let { gamesWon = it }
                    uDoc.getLong("gamesDrawn")?.toInt()?.takeIf { it >= 0 }?.let { gamesDrawn = it }
                    uDoc.getLong("gamesLost")?.toInt()?.takeIf { it >= 0 }?.let { gamesLost = it }
                    uDoc.getLong("winStreak")?.toInt()?.takeIf { it >= 0 }?.let { winStreak = it }
                    uDoc.getLong("bannerBg")?.toInt()?.let { bannerBg = it.coerceIn(0, 7) }
                    uDoc.getLong("bannerPiece")?.toInt()?.let { bannerPiece = it.coerceIn(0, 5) }
                    uDoc.getBoolean("bannerPieceWhite")?.let { bannerPieceWhite = it }
                    uDoc.getLong("bannerPieceStyle")?.toInt()?.let { bannerPieceStyle = it.coerceIn(0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1) }
                    val remoteOnline = uDoc.getBoolean("isOnline") ?: true
                    val remoteLastSeen = uDoc.getLong("lastSeenMillis") ?: 0L
                    isOnline = remoteOnline && (remoteLastSeen == 0L || (System.currentTimeMillis() - remoteLastSeen) < ONLINE_TIMEOUT_MS)
                }
            } catch (_: Exception) {
            }
        }

        // 3. Also check `users/{resolvedUid}` if available
        if (resolvedUid.isNotBlank()) {
            try {
                val userDoc = firestore.collection("users").document(resolvedUid).get().await()
                if (userDoc.exists()) {
                    resolvedDisplayName = userDoc.getString("displayName")?.takeIf { it.isNotBlank() } ?: resolvedDisplayName
                    resolvedUsername = userDoc.getString("username")?.takeIf { it.isNotBlank() } ?: resolvedUsername
                    userDoc.getLong("playerElo")?.toInt()?.takeIf { it >= 400 }?.let { resolvedElo = it }
                    userDoc.getLong("gamesPlayed")?.toInt()?.takeIf { it >= 0 }?.let { gamesPlayed = maxOf(gamesPlayed, it) }
                    userDoc.getLong("gamesWon")?.toInt()?.takeIf { it >= 0 }?.let { gamesWon = maxOf(gamesWon, it) }
                    userDoc.getLong("gamesDrawn")?.toInt()?.takeIf { it >= 0 }?.let { gamesDrawn = maxOf(gamesDrawn, it) }
                    userDoc.getLong("gamesLost")?.toInt()?.takeIf { it >= 0 }?.let { gamesLost = maxOf(gamesLost, it) }
                    userDoc.getLong("winStreak")?.toInt()?.takeIf { it >= 0 }?.let { winStreak = maxOf(winStreak, it) }
                }
            } catch (_: Exception) {
            }
        }

        return ChesseraPlayerPublicProfile(
            uid = resolvedUid,
            displayName = resolvedDisplayName.ifBlank { resolvedUsername.ifBlank { "Friend" } },
            username = resolvedUsername.removePrefix("@"),
            eloRating = resolvedElo,
            gamesPlayed = gamesPlayed,
            gamesWon = gamesWon,
            gamesDrawn = gamesDrawn,
            gamesLost = gamesLost,
            winStreak = winStreak,
            isOnline = isOnline,
            bannerBg = bannerBg,
            bannerPiece = bannerPiece,
            bannerPieceWhite = bannerPieceWhite,
            bannerPieceStyle = bannerPieceStyle
        )
    }

    /**
     * Creates a new Online Multiplayer Room with a 6-character Room Code and sets the creator as White (Host).
     * Strictly requires a signed-in player with a valid `@username`.
     */
    suspend fun createRoom(
        hostUser: ChesseraAuthUser,
        initialGame: chessGame,
        hostElo: Int = lastKnownLocalElo
    ): MultiplayerActionResult<MultiplayerRoomSnapshot> {
        val cleanHostUsername = hostUser.username?.trim()?.removePrefix("@").orEmpty()
        if (hostUser.isAnonymous || cleanHostUsername.isEmpty()) {
            return MultiplayerActionResult.Error("Only players with a @username can create rooms. Please sign in and create your @username first.")
        }

        val realAuthUid = ensureFirebaseAuthUid(hostUser.uid)
        val fbEmail = auth.currentUser?.email ?: hostUser.email.orEmpty()
        val code = generateRoomCode()
        val codeLower = code.lowercase()
        val hostUname = cleanHostUsername
        val now = System.currentTimeMillis()
        val effectiveElo = hostElo.coerceAtLeast(400)

        // Include `"uid" to realAuthUid`, `"username"`, and `"email"` so Firestore security rules
        // (`request.resource.data.uid == request.auth.uid`) on `usernames/{docId}` always pass!
        val payload = hashMapOf<String, Any>(
            "uid" to realAuthUid,
            "username" to "room_$codeLower",
            "email" to fbEmail,
            "roomCode" to code,
            "hostUid" to realAuthUid,
            "hostName" to hostUser.displayName,
            "hostUsername" to hostUname,
            "hostElo" to effectiveElo,
            "guestUid" to "",
            "guestName" to "",
            "guestUsername" to "",
            "status" to "waiting",
            "fen" to initialGame.toFEN(),
            "serializedGameState" to initialGame.serializeState(),
            "lastMoveUci" to "",
            "moveCount" to 0,
            "isWhiteTurn" to true,
            "isGameOver" to false,
            "statusMessage" to "Waiting for friend to join Room $code...",
            "lastMovedByUid" to realAuthUid,
            "hostBannerBg" to localBannerBg,
            "hostBannerPiece" to localBannerPiece,
            "hostBannerPieceWhite" to localBannerPieceWhite,
            "hostBannerPieceStyle" to localBannerPieceStyle,
            "updatedAtMillis" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        var wroteAny = false
        var lastError: Exception? = null

        // Primary: `usernames/room_<codeLower>` (permitted by `usernames/{doc}` rules)
        try {
            hostRoomDocRef(code).set(payload).await()
            wroteAny = true
        } catch (e: Exception) {
            lastError = e
        }

        // Secondary mirror: `multiplayer_rooms/<CODE>`
        try {
            legacyRoomDocRef(code).set(payload).await()
            wroteAny = true
        } catch (_: Exception) {
        }

        // Tertiary backup: `users/<realAuthUid>`
        if (!wroteAny) {
            try {
                firestore.collection("users").document(realAuthUid)
                    .set(
                        mapOf(
                            "uid" to realAuthUid,
                            "activeHostedRoomCode" to code,
                            "activeHostedRoom" to payload
                        ),
                        SetOptions.merge()
                    )
                    .await()
                wroteAny = true
            } catch (e: Exception) {
                lastError = e
            }
        }

        if (!wroteAny) {
            val detail = lastError?.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Please check your internet connection."
            return MultiplayerActionResult.Error("Could not create room: $detail")
        }

        activeRoomCode = code
        localPlayerIsWhite = true
        currentOpponentName = "Waiting..."

        val snapshot = MultiplayerRoomSnapshot(
            roomCode = code,
            hostUid = realAuthUid,
            hostName = hostUser.displayName,
            hostUsername = hostUname,
            status = "waiting",
            fen = initialGame.toFEN(),
            serializedGameState = initialGame.serializeState(),
            updatedAtMillis = now
        )
        return MultiplayerActionResult.Success(snapshot, "Room $code created! Share the code or invite a friend.")
    }

    /**
     * Joins an existing Online Multiplayer Room using a 6-character Room Code as Black (Guest).
     * Strictly requires a signed-in player with a valid `@username`.
     */
    suspend fun joinRoomByCode(
        guestUser: ChesseraAuthUser,
        roomCodeRaw: String,
        guestElo: Int = lastKnownLocalElo
    ): MultiplayerActionResult<MultiplayerRoomSnapshot> {
        val cleanGuestUsername = guestUser.username?.trim()?.removePrefix("@").orEmpty()
        if (guestUser.isAnonymous || cleanGuestUsername.isEmpty()) {
            return MultiplayerActionResult.Error("Only players with a @username can join rooms. Please sign in and create your @username first.")
        }

        val code = roomCodeRaw.trim().uppercase()
        val codeLower = code.lowercase()
        if (code.length < 4) {
            return MultiplayerActionResult.Error("Enter a valid 6-character Room Code.")
        }

        val realAuthUid = ensureFirebaseAuthUid(guestUser.uid)
        val fbEmail = auth.currentUser?.email ?: guestUser.email.orEmpty()
        val effectiveGuestElo = guestElo.coerceAtLeast(400)

        return try {
            var hostDoc = try {
                hostRoomDocRef(code).get().await()
            } catch (_: Exception) {
                null
            }
            if (hostDoc == null || !hostDoc.exists()) {
                hostDoc = try {
                    legacyRoomDocRef(code).get().await()
                } catch (_: Exception) {
                    null
                }
            }

            if (hostDoc == null || !hostDoc.exists()) {
                return MultiplayerActionResult.Error("Room $code not found. Check the Room Code and try again.")
            }

            val guestDoc = try {
                guestRoomDocRef(code).get().await()
            } catch (_: Exception) {
                null
            }

            val hostStatus = hostDoc.getString("status").orEmpty()
            val guestStatus = guestDoc?.getString("status").orEmpty()
            val status = if (guestStatus == "playing") "playing" else hostStatus

            val hostUid = hostDoc.getString("hostUid").orEmpty().ifBlank { hostDoc.getString("uid").orEmpty() }
            val hostName = hostDoc.getString("hostName").orEmpty().ifBlank { "Host Player" }
            val hostUsername = hostDoc.getString("hostUsername").orEmpty().ifBlank { hostName }
            val existingGuestUid = guestDoc?.getString("guestUid")?.takeIf { it.isNotBlank() }
                ?: hostDoc.getString("guestUid").orEmpty()

            if (status == "abandoned" || status == "finished") {
                return MultiplayerActionResult.Error("Room $code has already ended.")
            }
            if (existingGuestUid.isNotBlank() && existingGuestUid != realAuthUid && hostUid != realAuthUid) {
                return MultiplayerActionResult.Error("Room $code is already full.")
            }

            val isRejoiningAsHost = (hostUid == realAuthUid)
            val guestUname = cleanGuestUsername
            val now = System.currentTimeMillis()
            val hostEloVal = (hostDoc.getLong("hostElo")?.toInt() ?: 1250).coerceAtLeast(400)

            val initialFen = hostDoc.getString("fen").orEmpty()
            val initialSerialized = hostDoc.getString("serializedGameState").orEmpty()
            val initialMoveCount = (hostDoc.getLong("moveCount")?.toInt() ?: 0)

            if (!isRejoiningAsHost) {
                // Write Guest's join state to `usernames/room_guest_<codeLower>` with `"uid" to realAuthUid`
                // so Guest owns this document and satisfies `request.resource.data.uid == request.auth.uid`!
                val guestPayload = hashMapOf<String, Any>(
                    "uid" to realAuthUid,
                    "username" to "room_guest_$codeLower",
                    "email" to fbEmail,
                    "roomCode" to code,
                    "hostUid" to hostUid,
                    "hostName" to hostName,
                    "hostUsername" to hostUsername,
                    "hostElo" to hostEloVal,
                    "guestUid" to realAuthUid,
                    "guestName" to guestUser.displayName,
                    "guestUsername" to guestUname,
                    "guestElo" to effectiveGuestElo,
                    "guestBannerBg" to localBannerBg,
                    "guestBannerPiece" to localBannerPiece,
                    "guestBannerPieceWhite" to localBannerPieceWhite,
                    "guestBannerPieceStyle" to localBannerPieceStyle,
                    "status" to "playing",
                    "fen" to initialFen,
                    "serializedGameState" to initialSerialized,
                    "lastMoveUci" to hostDoc.getString("lastMoveUci").orEmpty(),
                    "moveCount" to initialMoveCount,
                    "isWhiteTurn" to (hostDoc.getBoolean("isWhiteTurn") ?: true),
                    "isGameOver" to (hostDoc.getBoolean("isGameOver") ?: false),
                    "statusMessage" to "${guestUser.displayName} joined Room $code!",
                    "lastMovedByUid" to realAuthUid,
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                var joinedOk = false
                try {
                    guestRoomDocRef(code).set(guestPayload).await()
                    joinedOk = true
                } catch (_: Exception) {
                }
                try {
                    legacyRoomDocRef(code).set(guestPayload, SetOptions.merge()).await()
                    joinedOk = true
                } catch (_: Exception) {
                }
                if (!joinedOk) {
                    return MultiplayerActionResult.Error("Unable to join Room $code. Check your connection.")
                }
            }

            activeRoomCode = code
            localPlayerIsWhite = isRejoiningAsHost
            if (isRejoiningAsHost) {
                val gName = guestDoc?.getString("guestName")?.takeIf { it.isNotBlank() } ?: "Friend"
                val gUname = guestDoc?.getString("guestUsername").orEmpty().removePrefix("@")
                currentOpponentName = if (gUname.isNotBlank()) "@$gUname" else gName
                currentOpponentDisplayName = gName
                currentOpponentUsername = gUname
                currentOpponentElo = (guestDoc?.getLong("guestElo")?.toInt() ?: 1250).coerceAtLeast(400)
                currentOpponentBannerBg = (guestDoc?.getLong("guestBannerBg")?.toInt() ?: 2).coerceIn(0, 7)
                currentOpponentBannerPiece = (guestDoc?.getLong("guestBannerPiece")?.toInt() ?: 0).coerceIn(0, 5)
                currentOpponentBannerPieceWhite = guestDoc?.getBoolean("guestBannerPieceWhite") ?: false
                currentOpponentBannerPieceStyle = (guestDoc?.getLong("guestBannerPieceStyle")?.toInt() ?: 0).coerceIn(0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1)
            } else {
                val hUname = hostUsername.removePrefix("@")
                currentOpponentName = if (hUname.isNotBlank()) "@$hUname" else hostName
                currentOpponentDisplayName = hostName
                currentOpponentUsername = hUname
                currentOpponentElo = hostEloVal
                currentOpponentBannerBg = (hostDoc.getLong("hostBannerBg")?.toInt() ?: 0).coerceIn(0, 7)
                currentOpponentBannerPiece = (hostDoc.getLong("hostBannerPiece")?.toInt() ?: 0).coerceIn(0, 5)
                currentOpponentBannerPieceWhite = hostDoc.getBoolean("hostBannerPieceWhite") ?: true
                currentOpponentBannerPieceStyle = (hostDoc.getLong("hostBannerPieceStyle")?.toInt() ?: 0).coerceIn(0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1)
            }

            val snapshot = MultiplayerRoomSnapshot(
                roomCode = code,
                hostUid = hostUid,
                hostName = hostName,
                hostUsername = hostUsername,
                guestUid = if (isRejoiningAsHost) existingGuestUid else realAuthUid,
                guestName = if (isRejoiningAsHost) guestDoc?.getString("guestName").orEmpty() else guestUser.displayName,
                guestUsername = if (isRejoiningAsHost) guestDoc?.getString("guestUsername").orEmpty() else guestUname,
                status = "playing",
                fen = initialFen,
                serializedGameState = initialSerialized,
                lastMoveUci = hostDoc.getString("lastMoveUci").orEmpty(),
                moveCount = initialMoveCount,
                isWhiteTurn = hostDoc.getBoolean("isWhiteTurn") ?: true,
                isGameOver = hostDoc.getBoolean("isGameOver") ?: false,
                statusMessage = "${guestUser.displayName} joined Room $code!",
                lastMovedByUid = realAuthUid,
                updatedAtMillis = now
            )

            MultiplayerActionResult.Success(snapshot, "Joined Room $code vs @$hostUsername!")
        } catch (e: Exception) {
            MultiplayerActionResult.Error(e.localizedMessage ?: "Unable to join room $code.")
        }
    }

    /**
     * Listens in real time to BOTH the Host channel (`usernames/room_<codeLower>`) and the Guest channel
     * (`usernames/room_guest_<codeLower>`) and merges the latest move count & guest join state.
     */
    fun observeRoom(
        roomCode: String,
        onUpdate: (MultiplayerRoomSnapshot) -> Unit
    ) {
        stopObservingRoom()
        val code = roomCode.trim().uppercase()
        activeRoomCode = code

        var latestHostDoc: DocumentSnapshot? = null
        var latestGuestDoc: DocumentSnapshot? = null
        var lastEmittedMoveCount = -1
        var lastEmittedStatus = ""
        var lastEmittedGuestUid = ""

        val emitMergedState = {
            val hDoc = latestHostDoc
            val gDoc = latestGuestDoc
            if (hDoc != null && hDoc.exists()) {
                val hMoves = hDoc.getLong("moveCount")?.toInt() ?: 0
                val gMoves = if (gDoc != null && gDoc.exists()) (gDoc.getLong("moveCount")?.toInt() ?: -1) else -1

                // Pick whichever channel has the higher moveCount for board state!
                val activeMoveDoc = if (gMoves > hMoves && gDoc != null) gDoc else hDoc
                val maxMoves = maxOf(hMoves, gMoves.coerceAtLeast(0))

                val hostUid = hDoc.getString("hostUid").orEmpty().ifBlank { hDoc.getString("uid").orEmpty() }
                val hostName = hDoc.getString("hostName").orEmpty()
                val hostUsername = hDoc.getString("hostUsername").orEmpty()

                val guestUid = gDoc?.getString("guestUid")?.takeIf { it.isNotBlank() }
                    ?: hDoc.getString("guestUid").orEmpty()
                val guestName = gDoc?.getString("guestName")?.takeIf { it.isNotBlank() }
                    ?: hDoc.getString("guestName").orEmpty()
                val guestUsername = gDoc?.getString("guestUsername")?.takeIf { it.isNotBlank() }
                    ?: hDoc.getString("guestUsername").orEmpty()

                val myUid = auth.currentUser?.uid.orEmpty()
                if (hostUid.isNotBlank() && hostUid == myUid) {
                    if (guestUsername.isNotBlank() || guestName.isNotBlank()) {
                        currentOpponentUsername = guestUsername.removePrefix("@")
                        currentOpponentDisplayName = guestName.ifBlank { guestUsername }
                        currentOpponentName = if (currentOpponentUsername.isNotBlank()) "@$currentOpponentUsername" else currentOpponentDisplayName
                        val gElo = gDoc?.getLong("guestElo")?.toInt() ?: hDoc.getLong("guestElo")?.toInt()
                        if (gElo != null && gElo >= 400) currentOpponentElo = gElo
                        (gDoc?.getLong("guestBannerBg") ?: hDoc.getLong("guestBannerBg"))?.toInt()?.let {
                            currentOpponentBannerBg = it.coerceIn(0, 7)
                        }
                        (gDoc?.getLong("guestBannerPiece") ?: hDoc.getLong("guestBannerPiece"))?.toInt()?.let {
                            currentOpponentBannerPiece = it.coerceIn(0, 5)
                        }
                        (gDoc?.getBoolean("guestBannerPieceWhite") ?: hDoc.getBoolean("guestBannerPieceWhite"))?.let {
                            currentOpponentBannerPieceWhite = it
                        }
                        (gDoc?.getLong("guestBannerPieceStyle") ?: hDoc.getLong("guestBannerPieceStyle"))?.toInt()?.let {
                            currentOpponentBannerPieceStyle = it.coerceIn(0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1)
                        }
                    }
                } else if (hostUsername.isNotBlank() || hostName.isNotBlank()) {
                    currentOpponentUsername = hostUsername.removePrefix("@")
                    currentOpponentDisplayName = hostName.ifBlank { hostUsername }
                    currentOpponentName = if (currentOpponentUsername.isNotBlank()) "@$currentOpponentUsername" else currentOpponentDisplayName
                    val hElo = hDoc.getLong("hostElo")?.toInt()
                    if (hElo != null && hElo >= 400) currentOpponentElo = hElo
                    hDoc.getLong("hostBannerBg")?.toInt()?.let {
                        currentOpponentBannerBg = it.coerceIn(0, 7)
                    }
                    hDoc.getLong("hostBannerPiece")?.toInt()?.let {
                        currentOpponentBannerPiece = it.coerceIn(0, 5)
                    }
                    hDoc.getBoolean("hostBannerPieceWhite")?.let {
                        currentOpponentBannerPieceWhite = it
                    }
                    hDoc.getLong("hostBannerPieceStyle")?.toInt()?.let {
                        currentOpponentBannerPieceStyle = it.coerceIn(0, ChessPieceVectorRenderer.PIECE_STYLE_COUNT - 1)
                    }
                }

                val hStatus = hDoc.getString("status").orEmpty()
                val gStatus = gDoc?.getString("status").orEmpty()
                val mergedStatus = when {
                    hStatus == "finished" || gStatus == "finished" -> "finished"
                    guestUid.isNotBlank() || hStatus == "playing" || gStatus == "playing" -> "playing"
                    else -> hStatus.ifBlank { "waiting" }
                }

                val updatedAtMillis = maxOf(
                    hDoc.getLong("updatedAtMillis") ?: 0L,
                    gDoc?.getLong("updatedAtMillis") ?: 0L
                )

                if (maxMoves > lastEmittedMoveCount ||
                    mergedStatus != lastEmittedStatus ||
                    guestUid != lastEmittedGuestUid
                ) {
                    lastEmittedMoveCount = maxMoves
                    lastEmittedStatus = mergedStatus
                    lastEmittedGuestUid = guestUid

                    val snap = MultiplayerRoomSnapshot(
                        roomCode = code,
                        hostUid = hostUid,
                        hostName = hostName,
                        hostUsername = hostUsername,
                        guestUid = guestUid,
                        guestName = guestName,
                        guestUsername = guestUsername,
                        status = mergedStatus,
                        fen = activeMoveDoc.getString("fen").orEmpty(),
                        serializedGameState = activeMoveDoc.getString("serializedGameState").orEmpty(),
                        lastMoveUci = activeMoveDoc.getString("lastMoveUci").orEmpty(),
                        moveCount = maxMoves,
                        isWhiteTurn = activeMoveDoc.getBoolean("isWhiteTurn") ?: (maxMoves % 2 == 0),
                        isGameOver = activeMoveDoc.getBoolean("isGameOver") ?: false,
                        statusMessage = activeMoveDoc.getString("statusMessage").orEmpty(),
                        lastMovedByUid = activeMoveDoc.getString("lastMovedByUid").orEmpty(),
                        updatedAtMillis = updatedAtMillis
                    )
                    onUpdate(snap)
                }
            }
        }

        activeHostRoomListener = hostRoomDocRef(code).addSnapshotListener { snap, _ ->
            if (snap != null && snap.exists()) {
                latestHostDoc = snap
                emitMergedState()
            }
        }
        activeGuestRoomListener = guestRoomDocRef(code).addSnapshotListener { snap, _ ->
            if (snap != null && snap.exists()) {
                latestGuestDoc = snap
                emitMergedState()
            }
        }
        activeLegacyRoomListener = legacyRoomDocRef(code).addSnapshotListener { snap, _ ->
            if (snap != null && snap.exists() && latestHostDoc == null) {
                latestHostDoc = snap
                emitMergedState()
            }
        }
    }

    fun stopObservingRoom() {
        activeHostRoomListener?.remove()
        activeHostRoomListener = null
        activeGuestRoomListener?.remove()
        activeGuestRoomListener = null
        activeLegacyRoomListener?.remove()
        activeLegacyRoomListener = null
    }

    /**
     * Publishes a local move made by the player on the 2D or 3D chessboard to the player's own
     * room channel document (`usernames/room_<code>` for White/Host, `usernames/room_guest_<code>`
     * for Black/Guest) so `request.resource.data.uid == request.auth.uid` is always satisfied!
     */
    fun publishLocalMove(
        game: chessGame,
        moverUid: String,
        statusMsg: String
    ) {
        val code = (game.onlineRoomCode?.takeIf { it.isNotBlank() } ?: activeRoomCode ?: return).uppercase()
        val codeLower = code.lowercase()
        val realUid = auth.currentUser?.uid ?: moverUid
        val fbEmail = auth.currentUser?.email.orEmpty()
        val isHostWhite = game.isOnlinePlayerWhite
        val lastRec = game.lastMoveRecord
        val lastUci = lastRec?.playedMoveUci.orEmpty()
        val moveCount = game.moveAnalysisLog.size
        val now = System.currentTimeMillis()

        val docUsername = if (isHostWhite) "room_$codeLower" else "room_guest_$codeLower"
        val updates = hashMapOf<String, Any>(
            "uid" to realUid,
            "username" to docUsername,
            "email" to fbEmail,
            "roomCode" to code,
            "fen" to game.toFEN(),
            "serializedGameState" to game.serializeState(),
            "lastMoveUci" to lastUci,
            "moveCount" to moveCount,
            "isWhiteTurn" to game.isWhiteTurn,
            "isGameOver" to game.isGameOver,
            "status" to if (game.isGameOver) "finished" else "playing",
            "statusMessage" to statusMsg,
            "lastMovedByUid" to realUid,
            "updatedAtMillis" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!isHostWhite) {
            updates["guestUid"] = realUid
        } else {
            updates["hostUid"] = realUid
        }

        val myChannelRef = if (isHostWhite) hostRoomDocRef(code) else guestRoomDocRef(code)
        myChannelRef.set(updates, SetOptions.merge())
        legacyRoomDocRef(code).set(updates, SetOptions.merge())
    }

    // =========================================================================
    // 4. LIVE REAL-TIME GAME REQUESTS & NOTIFICATIONS
    //    Sender writes to `usernames/invite_<senderLower>_to_<targetLower>` and
    //    `usernames/invite_to_<targetLower>` with `"uid" to senderAuthUid`!
    // =========================================================================

    private fun directInviteDocRef(senderLower: String, targetLower: String) =
        firestore.collection("usernames").document("invite_${senderLower}_to_${targetLower}")

    private fun inboxInviteDocRef(targetLower: String) =
        firestore.collection("usernames").document("invite_to_${targetLower}")

    /**
     * Creates a room and sends a live real-time Game Request notification to a friend (or any `@username`).
     */
    suspend fun sendGameRequestToPlayer(
        sender: ChesseraAuthUser,
        targetUsernameRaw: String,
        initialGame: chessGame,
        existingRoomCode: String? = null
    ): MultiplayerActionResult<ChesseraGameInvite> {
        if (sender.isAnonymous || sender.username.isNullOrBlank()) {
            return MultiplayerActionResult.Error("Sign in with Google or Email to send live game requests.")
        }
        val cleanTarget = targetUsernameRaw.trim().removePrefix("@")
        val targetLower = cleanTarget.lowercase()
        val senderLower = sender.username.trim().removePrefix("@").lowercase()
        if (cleanTarget.isEmpty()) {
            return MultiplayerActionResult.Error("Enter a valid @username to invite.")
        }

        val realAuthUid = ensureFirebaseAuthUid(sender.uid)
        val fbEmail = auth.currentUser?.email ?: sender.email.orEmpty()

        val targetDoc = try {
            firestore.collection("usernames").document(targetLower).get().await()
        } catch (e: Exception) {
            return MultiplayerActionResult.Error("Could not reach server: ${e.localizedMessage ?: "network error"}")
        }

        if (!targetDoc.exists()) {
            return MultiplayerActionResult.Error("Player @$cleanTarget was not found.")
        }

        val targetUid = targetDoc.getString("uid").orEmpty().ifBlank { targetLower }
        val targetUsername = targetDoc.getString("username")?.takeIf { it.isNotBlank() } ?: cleanTarget

        val roomCode = if (!existingRoomCode.isNullOrBlank()) {
            existingRoomCode.uppercase()
        } else {
            when (val roomRes = createRoom(sender, initialGame)) {
                is MultiplayerActionResult.Success -> roomRes.data.roomCode
                is MultiplayerActionResult.Error -> return roomRes
            }
        }

        val now = System.currentTimeMillis()
        val inviteId = "${roomCode}_${now}"
        val invite = ChesseraGameInvite(
            inviteId = inviteId,
            roomCode = roomCode,
            fromUid = realAuthUid,
            fromName = sender.displayName,
            fromUsername = sender.username,
            toUid = targetUid,
            toUsername = targetUsername,
            status = "pending",
            timestamp = now
        )

        // Include `"uid" to realAuthUid` so the sender owns their invite document in `usernames/`!
        val invitePayload = hashMapOf<String, Any>(
            "uid" to realAuthUid,
            "username" to "invite_${senderLower}_to_${targetLower}",
            "email" to fbEmail,
            "inviteId" to invite.inviteId,
            "roomCode" to invite.roomCode,
            "fromUid" to invite.fromUid,
            "fromName" to invite.fromName,
            "fromUsername" to invite.fromUsername,
            "toUid" to invite.toUid,
            "toUsername" to invite.toUsername,
            "status" to "pending",
            "timestamp" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        var delivered = false
        // Path 1: Sender-owned invite channel `usernames/invite_<senderLower>_to_<targetLower>` (100% permitted!)
        try {
            directInviteDocRef(senderLower, targetLower).set(invitePayload).await()
            delivered = true
        } catch (_: Exception) {
        }

        // Path 2: General inbox `usernames/invite_to_<targetLower>`
        try {
            val inboxPayload = HashMap(invitePayload)
            inboxPayload["username"] = "invite_to_$targetLower"
            inboxInviteDocRef(targetLower).set(inboxPayload).await()
            delivered = true
        } catch (_: Exception) {
        }

        // Path 3: `game_invites/{inviteId}` collection
        try {
            firestore.collection("game_invites").document(inviteId).set(invitePayload).await()
            delivered = true
        } catch (_: Exception) {
        }

        return if (delivered) {
            MultiplayerActionResult.Success(
                data = invite,
                message = "Live game request sent to @$targetUsername (Room: $roomCode)!"
            )
        } else {
            MultiplayerActionResult.Error("Failed to deliver game request to @$targetUsername.")
        }
    }

    /**
     * Subscribes in real time to incoming Game Requests for the signed-in user:
     * - Listens to `usernames/invite_to_<myUsernameLower>`
     * - Listens to `usernames/invite_<friendLower>_to_<myUsernameLower>` for every friend in the user's Friends list
     * - Listens to `usernames/<myUsernameLower>`
     */
    fun observeIncomingGameInvites(
        context: Context,
        currentUser: ChesseraAuthUser?,
        onIncomingInvite: (ChesseraGameInvite?) -> Unit
    ) {
        stopObservingInvites()
        if (currentUser == null || currentUser.isAnonymous || currentUser.username.isNullOrBlank()) {
            onIncomingInvite(null)
            return
        }

        val appCtx = context.applicationContext
        val myUsernameLower = currentUser.username.trim().removePrefix("@").lowercase()

        val inspectInviteFields: (String, String, String, String, String, String, String, Long) -> Unit =
            { inviteId, roomCode, status, fromUid, fromName, fromUsername, toUid, timestamp ->
                val ageMs = System.currentTimeMillis() - timestamp
                if (status == "pending" &&
                    inviteId.isNotBlank() &&
                    roomCode.isNotBlank() &&
                    ageMs < 600_000L &&
                    !isInviteAlreadyHandled(appCtx, inviteId)
                ) {
                    val invite = ChesseraGameInvite(
                        inviteId = inviteId,
                        roomCode = roomCode,
                        fromUid = fromUid,
                        fromName = fromName.ifBlank { "Friend" },
                        fromUsername = fromUsername,
                        toUid = toUid,
                        toUsername = currentUser.username,
                        status = status,
                        timestamp = timestamp
                    )
                    onIncomingInvite(invite)
                    if (lastNotifiedInviteId != inviteId) {
                        lastNotifiedInviteId = inviteId
                        postSystemGameInviteNotification(appCtx, invite)
                    }
                }
            }

        val handleInviteDoc: (DocumentSnapshot?) -> Unit = { doc ->
            if (doc != null && doc.exists()) {
                val directInviteId = doc.getString("inviteId").orEmpty()
                if (directInviteId.isNotBlank()) {
                    inspectInviteFields(
                        directInviteId,
                        doc.getString("roomCode").orEmpty(),
                        doc.getString("status").orEmpty(),
                        doc.getString("fromUid").orEmpty(),
                        doc.getString("fromName").orEmpty(),
                        doc.getString("fromUsername").orEmpty(),
                        doc.getString("toUid").orEmpty(),
                        doc.getLong("timestamp") ?: 0L
                    )
                } else {
                    val rawMap = doc.get("liveGameInvite") as? Map<*, *>
                    if (rawMap != null) {
                        inspectInviteFields(
                            rawMap["inviteId"]?.toString().orEmpty(),
                            rawMap["roomCode"]?.toString().orEmpty(),
                            rawMap["status"]?.toString().orEmpty(),
                            rawMap["fromUid"]?.toString().orEmpty(),
                            rawMap["fromName"]?.toString().orEmpty(),
                            rawMap["fromUsername"]?.toString().orEmpty(),
                            rawMap["toUid"]?.toString().orEmpty(),
                            (rawMap["timestamp"] as? Number)?.toLong() ?: 0L
                        )
                    }
                }
            }
        }

        // 1. General inbox document `usernames/invite_to_<myUsernameLower>`
        activeInviteListeners.add(
            inboxInviteDocRef(myUsernameLower).addSnapshotListener { doc, _ ->
                handleInviteDoc(doc)
            }
        )

        // 2. Per-friend direct invite documents `usernames/invite_<friendLower>_to_<myUsernameLower>`
        val friends = loadCachedFriends(appCtx, currentUser.uid)
        friends.forEach { friend ->
            val friendLower = friend.username.trim().removePrefix("@").lowercase()
            if (friendLower.isNotBlank()) {
                activeInviteListeners.add(
                    directInviteDocRef(friendLower, myUsernameLower).addSnapshotListener { doc, _ ->
                        handleInviteDoc(doc)
                    }
                )
            }
        }

        // 3. Own username document `usernames/<myUsernameLower>`
        activeInviteListeners.add(
            firestore.collection("usernames").document(myUsernameLower).addSnapshotListener { doc, _ ->
                handleInviteDoc(doc)
            }
        )
    }

    fun stopObservingInvites() {
        activeInviteListeners.forEach { it.remove() }
        activeInviteListeners.clear()
    }

    /**
     * Marks an incoming Game Invite as accepted or declined, records it locally as handled,
     * and joins the room if accepted.
     */
    suspend fun respondToGameInvite(
        context: Context,
        currentUser: ChesseraAuthUser,
        invite: ChesseraGameInvite,
        accept: Boolean
    ): MultiplayerActionResult<MultiplayerRoomSnapshot?> {
        markInviteHandled(context, invite.inviteId)

        return if (accept) {
            when (val joinRes = joinRoomByCode(currentUser, invite.roomCode)) {
                is MultiplayerActionResult.Success -> MultiplayerActionResult.Success(joinRes.data, joinRes.message)
                is MultiplayerActionResult.Error -> joinRes
            }
        } else {
            val realAuthUid = ensureFirebaseAuthUid(currentUser.uid)
            val code = invite.roomCode.uppercase()
            val codeLower = code.lowercase()
            val declinePayload = hashMapOf<String, Any>(
                "uid" to realAuthUid,
                "username" to "room_guest_$codeLower",
                "email" to (auth.currentUser?.email ?: currentUser.email.orEmpty()),
                "roomCode" to code,
                "status" to "waiting",
                "statusMessage" to "@${currentUser.username ?: currentUser.displayName} declined the game request.",
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                guestRoomDocRef(code).set(declinePayload).await()
            } catch (_: Exception) {
            }
            MultiplayerActionResult.Success(null, "Game request declined.")
        }
    }

    /**
     * Posts a native Android High-Priority System Heads-Up Notification when a live Game Request arrives.
     */
    private fun postSystemGameInviteNotification(context: Context, invite: ChesseraGameInvite) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val soundUri = ChesseraPlayReminderScheduler.customNotificationSoundUri(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val audioAttrs = android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Live Chess Game Requests",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Real-time notifications when a friend invites you to play chess"
                    enableVibration(true)
                    setSound(soundUri, audioAttrs)
                }
                nm.createNotificationChannel(channel)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("invite_room_code", invite.roomCode)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                invite.inviteId.hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val senderLabel = if (invite.fromUsername.isNotBlank()) {
                "${invite.fromName} (@${invite.fromUsername})"
            } else {
                invite.fromName
            }

            val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Game Request from $senderLabel")
                .setContentText("Invited you to play! Room Code: ${invite.roomCode} • Tap to accept")
                .setSound(soundUri)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(invite.inviteId.hashCode(), notification)
        } catch (_: Exception) {
        }
    }
}
