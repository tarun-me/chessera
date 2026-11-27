package com.example.chessera

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch

/**
 * Floating Live Game Request Notification Banner shown in real time at the top of the screen
 * whenever a friend or player sends a live Game Request to the signed-in user.
 */
@Composable
fun LiveIncomingGameInviteBanner(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    topInset: Dp,
    currentUser: ChesseraAuthUser,
    invite: ChesseraGameInvite,
    onAcceptedMatchReady: (MultiplayerRoomSnapshot) -> Unit,
    onDeclinedOrDismissed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    var isResponding by remember(invite.inviteId) { mutableStateOf(false) }
    var errorText by remember(invite.inviteId) { mutableStateOf<String?>(null) }

    LaunchedEffect(invite.inviteId) {
        settingsManager.vibrate(45)
        settingsManager.playCheckSound()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topInset + 10.dp, start = 14.dp, end = 14.dp)
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides !isNothingMinimal) {
            val primaryText = uiPrimaryText()
            val secondaryText = uiSecondaryText()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(24.dp),
                        cornerRadius = 24.dp,
                        tintColor = accentColor,
                        blurRadius = 18.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .border(
                        width = 1.5.dp,
                        color = Color(0xFF30D158).copy(alpha = 0.65f),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(Color(0xFF30D158).copy(alpha = 0.22f), CircleShape)
                            .border(1.dp, Color(0xFF30D158), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "♟",
                            fontSize = 21.sp,
                            color = primaryText
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF30D158), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LIVE GAME REQUEST",
                                color = Color(0xFF30D158),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        val fromLabel = if (invite.fromUsername.isNotBlank()) {
                            "${invite.fromName} (@${invite.fromUsername})"
                        } else {
                            invite.fromName
                        }
                        Text(
                            text = "$fromLabel invited you to play!",
                            color = primaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Room Code: ${invite.roomCode}  •  Live Online Match",
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontFamily = fontFamily
                        )
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorText!!,
                        color = if (isNothingLight) Color(0xFFB41C15) else Color(0xFFFF9A94),
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .liquidBouncyClick(pressedScale = 0.95f, highlightCornerRadius = 14.dp) {
                                if (!isResponding) {
                                    settingsManager.playClickSound()
                                    isResponding = true
                                    scope.launch {
                                        ChesseraMultiplayerManager.respondToGameInvite(
                                            context = context,
                                            currentUser = currentUser,
                                            invite = invite,
                                            accept = false
                                        )
                                        isResponding = false
                                        onDeclinedOrDismissed()
                                    }
                                }
                            }
                            .background(
                                color = Color(0xFFFF453A).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .border(1.dp, Color(0xFFFF453A).copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Decline",
                            color = if (isNothingLight) Color(0xFFD71921) else Color(0xFFFF6961),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.58f)
                            .liquidBouncyClick(pressedScale = 0.95f, highlightCornerRadius = 14.dp) {
                                if (!isResponding) {
                                    settingsManager.playClickSound()
                                    isResponding = true
                                    errorText = null
                                    scope.launch {
                                        when (val res = ChesseraMultiplayerManager.respondToGameInvite(
                                            context = context,
                                            currentUser = currentUser,
                                            invite = invite,
                                            accept = true
                                        )) {
                                            is MultiplayerActionResult.Success -> {
                                                isResponding = false
                                                val snap = res.data
                                                if (snap != null) {
                                                    onAcceptedMatchReady(snap)
                                                } else {
                                                    onDeclinedOrDismissed()
                                                }
                                            }
                                            is MultiplayerActionResult.Error -> {
                                                isResponding = false
                                                errorText = res.message
                                            }
                                        }
                                    }
                                }
                            }
                            .background(
                                color = Color(0xFF30D158),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isResponding) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = "Accept & Play",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modal Liquid Glass Sheet for "Play with Friends (Online Multiplayer)":
 * - Create a Room with a 6-character Room Code (waits in real time for friend to join)
 * - Invite any online friend from the Friends list with 1 tap (sends a live Game Request notification)
 * - Or enter a 6-character Room Code to join a friend's room immediately
 */
@Composable
fun OnlineMultiplayerRoomSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    currentUser: ChesseraAuthUser?,
    game: chessGame,
    initialWaitingRoomCode: String? = null,
    onMatchStarted: (roomCode: String, isLocalWhite: Boolean, opponentName: String, initialSerializedState: String) -> Unit,
    onOpenFriendsSection: () -> Unit,
    onOpenSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    val useInvertedGlass = !isNothingMinimal

    var selectedModeTab by remember { mutableIntStateOf(0) } // 0 = Create / Invite Friend, 1 = Join with Code
    var activeWaitingRoomCode by remember { mutableStateOf(initialWaitingRoomCode) }
    var roomStatusText by remember { mutableStateOf("") }
    var joinCodeInput by remember { mutableStateOf("") }
    var directInviteUsername by remember { mutableStateOf("") }

    var friendsList by remember { mutableStateOf<List<ChesseraFriend>>(emptyList()) }
    var selectedFriendForProfile by remember { mutableStateOf<ChesseraPlayerPublicProfile?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val effectiveUser = currentUser ?: ChesseraAuthUser(
        uid = "offline-guest",
        displayName = settingsManager.playerName,
        username = null,
        isAnonymous = true,
        providerLabel = "Guest"
    )
    val hasValidUsername = !effectiveUser.isAnonymous && !effectiveUser.username.isNullOrBlank()

    // Keep local ELO synced for room creation / joining metadata
    LaunchedEffect(Unit) {
        ChesseraMultiplayerManager.lastKnownLocalElo = settingsManager.playerElo
    }

    // Load friends with live online status
    LaunchedEffect(effectiveUser.uid, effectiveUser.isAnonymous, effectiveUser.username) {
        if (hasValidUsername) {
            friendsList = ChesseraMultiplayerManager.loadCachedFriends(context, effectiveUser.uid)
            friendsList = ChesseraMultiplayerManager.fetchFriendsWithLiveStatus(context, effectiveUser)
        }
    }

    // Observe the created waiting room so as soon as the friend joins (via Room Code or Live Invite),
    // the chessboard match starts automatically!
    DisposableEffect(activeWaitingRoomCode) {
        val code = activeWaitingRoomCode
        if (!code.isNullOrBlank()) {
            ChesseraMultiplayerManager.observeRoom(code) { snap ->
                roomStatusText = snap.statusMessage
                if (snap.status == "playing" && snap.guestUid.isNotBlank()) {
                    val opp = if (snap.guestUsername.isNotBlank()) "@${snap.guestUsername}" else snap.guestName.ifBlank { "Friend" }
                    onMatchStarted(snap.roomCode, true, opp, snap.serializedGameState)
                }
            }
        }
        onDispose {
            // Note: MainActivity will re-register observeRoom once the match starts
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .blockBackgroundTouches()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            val primaryText = uiPrimaryText()
            val secondaryText = uiSecondaryText()
            val fieldBg = if (isNothingLight) Color(0xFFF3F3F7) else Color.White.copy(alpha = 0.08f)
            val fieldBorder = if (isNothingLight) Color(0xFFD0D0DA) else Color.White.copy(alpha = 0.24f)
            val focusedBorder = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF)
            val textFieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = primaryText,
                unfocusedTextColor = primaryText,
                focusedContainerColor = fieldBg,
                unfocusedContainerColor = fieldBg,
                focusedBorderColor = focusedBorder,
                unfocusedBorderColor = fieldBorder,
                focusedLabelColor = focusedBorder,
                unfocusedLabelColor = secondaryText,
                cursorColor = focusedBorder
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = accentColor,
                        blurRadius = 16.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Play with Friends",
                            color = primaryText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Real-time online match via Room Code or Live Friend Request",
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 17.dp) {
                                settingsManager.playClickSound()
                                ChesseraMultiplayerManager.stopObservingRoom()
                                onDismiss()
                            }
                            .background(uiChipBg(), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidSymbolIcon(
                            symbolName = AppleSymbolView.SYM_CLOSE,
                            size = 15.dp,
                            iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!hasValidUsername) {
                    // STRICT USERNAME GATE: Only signed-in players with a @username can create or join rooms!
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(uiChipBg(), RoundedCornerShape(20.dp))
                            .border(1.dp, focusedBorder.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .background(focusedBorder.copy(alpha = 0.18f), CircleShape)
                                .border(1.dp, focusedBorder.copy(alpha = 0.50f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidSymbolIcon(
                                symbolName = AppleSymbolView.SYM_PROFILE,
                                size = 26.dp,
                                iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "@username Required",
                            color = primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Only players with a registered @username can create or join a Room Code. Sign in with Google or Email to create your @username and play online!",
                            color = secondaryText,
                            fontSize = 12.5.sp,
                            fontFamily = fontFamily,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                    settingsManager.playClickSound()
                                    onOpenSignIn()
                                }
                                .background(
                                    color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sign In / Create Account",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                LiquidSegmentedPicker(
                    backdrop = backdrop,
                    options = listOf("Create / Invite", "Join with Code"),
                    selectedIndex = selectedModeTab,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onSelect = { idx ->
                        settingsManager.playClickSound()
                        selectedModeTab = idx
                        errorMessage = null
                        infoMessage = null
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (selectedModeTab == 0) {
                    // TAB 0: CREATE ROOM CODE & INVITE ONLINE FRIENDS
                    if (!activeWaitingRoomCode.isNullOrBlank()) {
                        val code = activeWaitingRoomCode!!
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(focusedBorder.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                .border(1.dp, focusedBorder.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "YOUR ROOM CODE",
                                color = secondaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = code,
                                color = primaryText,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 4.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF30D158)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = roomStatusText.ifBlank { "Waiting for friend to join Room $code..." },
                                    color = secondaryText,
                                    fontSize = 12.sp,
                                    fontFamily = fontFamily,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidBouncyClick(pressedScale = 0.95f, highlightCornerRadius = 12.dp) {
                                            settingsManager.playClickSound()
                                            copyRoomCodeToClipboard(context, code)
                                            infoMessage = "Room Code $code copied to clipboard!"
                                        }
                                        .background(uiChipBg(), RoundedCornerShape(12.dp))
                                        .border(1.dp, fieldBorder, RoundedCornerShape(12.dp))
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Copy Room Code",
                                        color = primaryText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = fontFamily
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                    if (!isBusy) {
                                        settingsManager.playClickSound()
                                        errorMessage = null
                                        infoMessage = null
                                        isBusy = true
                                        busyLabel = "Creating Room Code..."
                                        scope.launch {
                                            val freshGame = chessGame("online_multiplayer")
                                            when (val res = ChesseraMultiplayerManager.createRoom(effectiveUser, freshGame)) {
                                                is MultiplayerActionResult.Success -> {
                                                    isBusy = false
                                                    activeWaitingRoomCode = res.data.roomCode
                                                    infoMessage = res.message
                                                }
                                                is MultiplayerActionResult.Error -> {
                                                    isBusy = false
                                                    errorMessage = res.message
                                                }
                                            }
                                        }
                                    }
                                }
                                .background(
                                    color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(vertical = 13.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isBusy && busyLabel.startsWith("Creating")) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = busyLabel,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = fontFamily
                                    )
                                }
                            } else {
                                Text(
                                    text = "Generate Room Code",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // QUICK GAME REQUEST TO ANY @USERNAME OR ONLINE FRIEND
                    if (effectiveUser.isAnonymous) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(uiChipBg(), RoundedCornerShape(16.dp))
                                .border(1.dp, fieldBorder, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Want to manage Online Friends & send Live Game Requests?",
                                color = primaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "You can play with a Room Code as a Guest, or sign in with Google/Email to add friends and send live game notifications.",
                                color = secondaryText,
                                fontSize = 11.5.sp,
                                fontFamily = fontFamily,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 12.dp) {
                                        settingsManager.playClickSound()
                                        onOpenSignIn()
                                    }
                                    .background(focusedBorder, RoundedCornerShape(12.dp))
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sign In / Link Account",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    } else {
                        // Direct Request by @username
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "REQUEST GAME WITH FRIEND",
                                color = secondaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Manage Friends →",
                                color = focusedBorder,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                modifier = Modifier
                                    .liquidBouncyClick(pressedScale = 0.94f) {
                                        settingsManager.playClickSound()
                                        onOpenFriendsSection()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = directInviteUsername,
                                onValueChange = {
                                    directInviteUsername = it
                                    errorMessage = null
                                },
                                label = { Text("Friend's @username", fontFamily = fontFamily, fontSize = 12.sp) },
                                prefix = {
                                    Text("@", color = focusedBorder, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                                },
                                singleLine = true,
                                enabled = !isBusy,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Send
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = textFieldColors,
                                modifier = Modifier.weight(1f)
                            )

                            Box(
                                modifier = Modifier
                                    .liquidBouncyClick(pressedScale = 0.95f, highlightCornerRadius = 14.dp) {
                                        if (!isBusy && directInviteUsername.isNotBlank()) {
                                            settingsManager.playClickSound()
                                            errorMessage = null
                                            infoMessage = null
                                            isBusy = true
                                            busyLabel = "Sending request..."
                                            scope.launch {
                                                val freshGame = chessGame("online_multiplayer")
                                                when (val res = ChesseraMultiplayerManager.sendGameRequestToPlayer(
                                                    sender = effectiveUser,
                                                    targetUsernameRaw = directInviteUsername,
                                                    initialGame = freshGame,
                                                    existingRoomCode = activeWaitingRoomCode
                                                )) {
                                                    is MultiplayerActionResult.Success -> {
                                                        isBusy = false
                                                        activeWaitingRoomCode = res.data.roomCode
                                                        infoMessage = res.message
                                                        directInviteUsername = ""
                                                    }
                                                    is MultiplayerActionResult.Error -> {
                                                        isBusy = false
                                                        errorMessage = res.message
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .background(Color(0xFF30D158), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 15.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Request",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                        }

                        if (friendsList.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                friendsList.take(5).forEach { friend ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(uiChipBg(), RoundedCornerShape(14.dp))
                                            .border(1.dp, fieldBorder.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Tappable Friend Profile Icon -> opens Friend Profile Info Popup!
                                        Box(
                                            modifier = Modifier
                                                .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 18.dp) {
                                                    settingsManager.playClickSound()
                                                    selectedFriendForProfile = ChesseraPlayerPublicProfile(
                                                        uid = friend.uid,
                                                        displayName = friend.displayName,
                                                        username = friend.username,
                                                        eloRating = friend.eloRating,
                                                        gamesPlayed = friend.gamesPlayed,
                                                        gamesWon = friend.gamesWon,
                                                        gamesDrawn = friend.gamesDrawn,
                                                        gamesLost = friend.gamesLost,
                                                        winStreak = friend.winStreak,
                                                        isOnline = friend.isOnline
                                                    )
                                                },
                                            contentAlignment = Alignment.BottomEnd
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .background(focusedBorder.copy(alpha = 0.20f), CircleShape)
                                                    .border(1.dp, focusedBorder.copy(alpha = 0.45f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = friend.displayName.take(1).uppercase(),
                                                    color = primaryText,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = fontFamily
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(
                                                        if (friend.isOnline) Color(0xFF30D158) else Color(0xFF8E8E93),
                                                        CircleShape
                                                    )
                                                    .border(1.2.dp, Color.Black, CircleShape)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .liquidBouncyClick(pressedScale = 0.96f) {
                                                    settingsManager.playClickSound()
                                                    selectedFriendForProfile = ChesseraPlayerPublicProfile(
                                                        uid = friend.uid,
                                                        displayName = friend.displayName,
                                                        username = friend.username,
                                                        eloRating = friend.eloRating,
                                                        gamesPlayed = friend.gamesPlayed,
                                                        gamesWon = friend.gamesWon,
                                                        gamesDrawn = friend.gamesDrawn,
                                                        gamesLost = friend.gamesLost,
                                                        winStreak = friend.winStreak,
                                                        isOnline = friend.isOnline
                                                    )
                                                }
                                        ) {
                                            Text(
                                                text = friend.displayName,
                                                color = primaryText,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = fontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "@${friend.username}  •  ELO ${friend.eloRating}  •  " + if (friend.isOnline) "Online" else "Offline",
                                                color = if (friend.isOnline) Color(0xFF30D158) else secondaryText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = fontFamily
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 10.dp) {
                                                    if (!isBusy) {
                                                        settingsManager.playClickSound()
                                                        errorMessage = null
                                                        infoMessage = null
                                                        isBusy = true
                                                        busyLabel = "Inviting @${friend.username}..."
                                                        scope.launch {
                                                            val freshGame = chessGame("online_multiplayer")
                                                            when (val res = ChesseraMultiplayerManager.sendGameRequestToPlayer(
                                                                sender = effectiveUser,
                                                                targetUsernameRaw = friend.username,
                                                                initialGame = freshGame,
                                                                existingRoomCode = activeWaitingRoomCode
                                                            )) {
                                                                is MultiplayerActionResult.Success -> {
                                                                    isBusy = false
                                                                    activeWaitingRoomCode = res.data.roomCode
                                                                    infoMessage = res.message
                                                                }
                                                                is MultiplayerActionResult.Error -> {
                                                                    isBusy = false
                                                                    errorMessage = res.message
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .background(focusedBorder, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Request Game",
                                                color = Color.White,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = fontFamily
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // TAB 1: JOIN ROOM BY 6-CHAR ROOM CODE
                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = {
                            joinCodeInput = it.uppercase().trim().take(8)
                            errorMessage = null
                            infoMessage = null
                        },
                        label = { Text("Enter 6-character Room Code (e.g. CH84K2)", fontFamily = fontFamily, fontSize = 12.5.sp) },
                        singleLine = true,
                        enabled = !isBusy,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                if (!isBusy) {
                                    settingsManager.playClickSound()
                                    errorMessage = null
                                    infoMessage = null
                                    isBusy = true
                                    busyLabel = "Joining Room ${joinCodeInput}..."
                                    scope.launch {
                                        when (val res = ChesseraMultiplayerManager.joinRoomByCode(effectiveUser, joinCodeInput)) {
                                            is MultiplayerActionResult.Success -> {
                                                isBusy = false
                                                val snap = res.data
                                                val opp = if (snap.hostUsername.isNotBlank()) "@${snap.hostUsername}" else snap.hostName.ifBlank { "Host" }
                                                onMatchStarted(snap.roomCode, false, opp, snap.serializedGameState)
                                            }
                                            is MultiplayerActionResult.Error -> {
                                                isBusy = false
                                                errorMessage = res.message
                                            }
                                        }
                                    }
                                }
                            }
                            .background(
                                color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 13.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBusy) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = busyLabel.ifBlank { "Joining room..." },
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            }
                        } else {
                            Text(
                                text = "Join Room & Play",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }
                }
                } // end of hasValidUsername else branch

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFF453A).copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFFF453A).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = if (isNothingLight) Color(0xFFB41C15) else Color(0xFFFF9A94),
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            lineHeight = 16.sp
                        )
                    }
                } else if (!infoMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF30D158).copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF30D158).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = infoMessage!!,
                            color = if (isNothingLight) Color(0xFF127A30) else Color(0xFF8EF0A4),
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        selectedFriendForProfile?.let { profileInit ->
            FriendProfileInfoPopupSheet(
                backdrop = backdrop,
                settingsManager = settingsManager,
                accentColor = accentColor,
                fontFamily = fontFamily,
                initialProfile = profileInit,
                onDismiss = { selectedFriendForProfile = null }
            )
        }
    }
}

/**
 * Friends & Online Match Requests Sub-Page inside the Profile / Account Tab:
 * - Manage Online Friends (see live Online / Offline indicator dots)
 * - Add Friend by `@username`
 * - Invite friend & Request a Live Game (sends real-time notification to the other player)
 * - Open Room Code Lobby to create or join a room code directly
 */
@Composable
fun FriendsAndInvitesSubPageContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    lowProcessorAmoledMode: Boolean,
    authUser: ChesseraAuthUser?,
    game: chessGame,
    onBackToProfile: () -> Unit,
    onOpenRoomLobbyWithCode: (String?) -> Unit,
    onOpenSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNothingLight = LocalNothingLightMode.current
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val cardRadius = if (lowProcessorAmoledMode) 20.dp else 24.dp

    val effectiveUser = authUser ?: ChesseraAuthUser(
        uid = "offline-guest",
        displayName = settingsManager.playerName,
        username = null,
        isAnonymous = true,
        providerLabel = "Guest"
    )

    var friendsList by remember(effectiveUser.uid) {
        mutableStateOf(
            if (effectiveUser.isAnonymous) emptyList()
            else ChesseraMultiplayerManager.loadCachedFriends(context, effectiveUser.uid)
        )
    }
    var selectedFriendForProfile by remember { mutableStateOf<ChesseraPlayerPublicProfile?>(null) }
    var friendUsernameInput by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    var isActionBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val refreshFriends: () -> Unit = {
        if (!effectiveUser.isAnonymous && !isRefreshing) {
            isRefreshing = true
            scope.launch {
                ChesseraMultiplayerManager.updatePresence(effectiveUser, true)
                friendsList = ChesseraMultiplayerManager.fetchFriendsWithLiveStatus(context, effectiveUser)
                isRefreshing = false
            }
        }
    }

    LaunchedEffect(effectiveUser.uid, effectiveUser.isAnonymous) {
        if (!effectiveUser.isAnonymous) {
            refreshFriends()
        }
    }

    val backTintColor = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF)
    val backTintInt = if (lowProcessorAmoledMode) {
        android.graphics.Color.parseColor("#D71921")
    } else {
        android.graphics.Color.parseColor("#4AA8FF")
    }

    val fieldBg = if (isNothingLight) Color(0xFFF3F3F7) else Color.White.copy(alpha = 0.08f)
    val fieldBorder = if (isNothingLight) Color(0xFFD0D0DA) else Color.White.copy(alpha = 0.24f)
    val focusedBorder = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF)
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = primaryText,
        unfocusedTextColor = primaryText,
        focusedContainerColor = fieldBg,
        unfocusedContainerColor = fieldBg,
        focusedBorderColor = focusedBorder,
        unfocusedBorderColor = fieldBorder,
        focusedLabelColor = focusedBorder,
        unfocusedLabelColor = secondaryText,
        cursorColor = focusedBorder
    )

    // Apple iOS 26 Style Navigation Header (< Profile + Friends & Online)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                    settingsManager.playClickSound()
                    onBackToProfile()
                }
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(50.dp),
                    cornerRadius = 50.dp,
                    tintColor = Color.White,
                    surfaceAlpha = 0.16f,
                    blurRadius = 18.dp,
                    refractionHeight = 8.dp,
                    refractionAmount = 16.dp
                )
                .padding(start = 10.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AndroidSymbolIcon(
                symbolName = AppleSymbolView.SYM_BACK,
                size = 18.dp,
                iconColor = backTintInt
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "Profile",
                color = backTintColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = "Friends & Online",
            color = primaryText,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )

        if (!effectiveUser.isAnonymous) {
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.92f, highlightCornerRadius = 14.dp) {
                        settingsManager.playClickSound()
                        refreshFriends()
                    }
                    .background(uiChipBg(), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isRefreshing) "Syncing..." else "Refresh",
                    color = primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }
        }
    }

    // 1. ROOM CODE QUICK LAUNCH CARD
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = accentColor,
                surfaceAlpha = 0.17f
            )
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(uiChipBg(), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                AndroidSymbolIcon(
                    symbolName = AppleSymbolView.SYM_PERSONS,
                    size = 24.dp,
                    iconColor = uiIconColorInt()
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Play with Friends (Room Code)",
                    color = primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Create a 6-digit Room Code or join a friend's room code live",
                    color = secondaryText,
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                    settingsManager.playClickSound()
                    onOpenRoomLobbyWithCode(null)
                }
                .background(
                    color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF0A84FF),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(vertical = 12.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Open Room Code Lobby",
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    if (effectiveUser.isAnonymous) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(cardRadius),
                    cornerRadius = cardRadius,
                    tintColor = accentColor,
                    surfaceAlpha = 0.16f
                )
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Sign In to Manage Online Friends",
                color = primaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Guest sessions don't have a @username. Link Google or Email to add friends, see who is online, and send live game request notifications!",
                color = secondaryText,
                fontSize = 12.5.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                        settingsManager.playClickSound()
                        onOpenSignIn()
                    }
                    .background(focusedBorder, RoundedCornerShape(16.dp))
                    .padding(vertical = 12.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sign In / Create Account",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
        return
    }

    // 2. ADD FRIEND OR SEND DIRECT LIVE GAME REQUEST BY @USERNAME
    LiquidSectionLabel(text = "ADD FRIEND & INVITE BY @USERNAME", fontFamily = fontFamily)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = accentColor,
                surfaceAlpha = 0.16f
            )
            .padding(18.dp)
    ) {
        val addFriendAction: () -> Unit = {
            if (!isActionBusy && friendUsernameInput.isNotBlank()) {
                settingsManager.playClickSound()
                errorMessage = null
                infoMessage = null
                isActionBusy = true
                scope.launch {
                    when (val res = ChesseraMultiplayerManager.addFriendByUsername(
                        context = context,
                        currentUser = effectiveUser,
                        targetUsernameRaw = friendUsernameInput
                    )) {
                        is MultiplayerActionResult.Success -> {
                            isActionBusy = false
                            friendUsernameInput = ""
                            infoMessage = res.message
                            friendsList = ChesseraMultiplayerManager.loadCachedFriends(context, effectiveUser.uid)
                        }
                        is MultiplayerActionResult.Error -> {
                            isActionBusy = false
                            errorMessage = res.message
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = friendUsernameInput,
            onValueChange = {
                friendUsernameInput = it
                errorMessage = null
                infoMessage = null
            },
            label = { Text("Friend's @username (e.g. grandmaster_1)", fontFamily = fontFamily, fontSize = 12.5.sp) },
            prefix = {
                Text("@", color = focusedBorder, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            },
            singleLine = true,
            enabled = !isActionBusy,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { addFriendAction() }),
            shape = RoundedCornerShape(14.dp),
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFF453A).copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFFF453A).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = errorMessage!!,
                    color = if (isNothingLight) Color(0xFFB41C15) else Color(0xFFFF9A94),
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }
        } else if (!infoMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF30D158).copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF30D158).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = infoMessage!!,
                    color = if (isNothingLight) Color(0xFF127A30) else Color(0xFF8EF0A4),
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                        addFriendAction()
                    }
                    .background(focusedBorder, RoundedCornerShape(14.dp))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Add Friend",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                        if (!isActionBusy && friendUsernameInput.isNotBlank()) {
                            settingsManager.playClickSound()
                            errorMessage = null
                            infoMessage = null
                            isActionBusy = true
                            scope.launch {
                                val freshGame = chessGame("online_multiplayer")
                                when (val res = ChesseraMultiplayerManager.sendGameRequestToPlayer(
                                    sender = effectiveUser,
                                    targetUsernameRaw = friendUsernameInput,
                                    initialGame = freshGame
                                )) {
                                    is MultiplayerActionResult.Success -> {
                                        isActionBusy = false
                                        friendUsernameInput = ""
                                        onOpenRoomLobbyWithCode(res.data.roomCode)
                                    }
                                    is MultiplayerActionResult.Error -> {
                                        isActionBusy = false
                                        errorMessage = res.message
                                    }
                                }
                            }
                        }
                    }
                    .background(Color(0xFF30D158), RoundedCornerShape(14.dp))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Request Game",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // 3. ONLINE FRIENDS & ALL FRIENDS LIST
    val onlineCount = friendsList.count { it.isOnline }
    LiquidSectionLabel(
        text = "MY FRIENDS (${friendsList.size})  •  $onlineCount ONLINE",
        fontFamily = fontFamily
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = accentColor,
                surfaceAlpha = 0.16f
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (friendsList.isEmpty()) {
            Text(
                text = "No friends added yet. Enter a friend's @username above to add them, see when they're online, and send live game requests!",
                color = secondaryText,
                fontSize = 12.5.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        } else {
            friendsList.forEach { friend ->
                val openThisFriendProfile: () -> Unit = {
                    settingsManager.playClickSound()
                    selectedFriendForProfile = ChesseraPlayerPublicProfile(
                        uid = friend.uid,
                        displayName = friend.displayName,
                        username = friend.username,
                        eloRating = friend.eloRating,
                        gamesPlayed = friend.gamesPlayed,
                        gamesWon = friend.gamesWon,
                        gamesDrawn = friend.gamesDrawn,
                        gamesLost = friend.gamesLost,
                        winStreak = friend.winStreak,
                        isOnline = friend.isOnline
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(uiChipBg(), RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = if (friend.isOnline) Color(0xFF30D158).copy(alpha = 0.55f) else fieldBorder.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tappable Friend Avatar + Online Dot -> opens Friend Profile Info Popup!
                    Box(
                        modifier = Modifier.liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 21.dp) {
                            openThisFriendProfile()
                        },
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(focusedBorder.copy(alpha = 0.18f), CircleShape)
                                .border(1.dp, focusedBorder.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = friend.displayName.take(1).uppercase(),
                                color = primaryText,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(
                                    color = if (friend.isOnline) Color(0xFF30D158) else Color(0xFF8E8E93),
                                    shape = CircleShape
                                )
                                .border(1.5.dp, Color.Black, CircleShape)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.96f) {
                                openThisFriendProfile()
                            }
                    ) {
                        Text(
                            text = friend.displayName,
                            color = primaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "@${friend.username}  •  ELO ${friend.eloRating}  •  " + if (friend.isOnline) "● Online" else "○ Offline",
                            color = if (friend.isOnline) Color(0xFF30D158) else secondaryText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Request Live Game Button
                    Box(
                        modifier = Modifier
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 12.dp) {
                                if (!isActionBusy) {
                                    settingsManager.playClickSound()
                                    errorMessage = null
                                    infoMessage = null
                                    isActionBusy = true
                                    scope.launch {
                                        val freshGame = chessGame("online_multiplayer")
                                        when (val res = ChesseraMultiplayerManager.sendGameRequestToPlayer(
                                            sender = effectiveUser,
                                            targetUsernameRaw = friend.username,
                                            initialGame = freshGame
                                        )) {
                                            is MultiplayerActionResult.Success -> {
                                                isActionBusy = false
                                                onOpenRoomLobbyWithCode(res.data.roomCode)
                                            }
                                            is MultiplayerActionResult.Error -> {
                                                isActionBusy = false
                                                errorMessage = res.message
                                            }
                                        }
                                    }
                                }
                            }
                            .background(Color(0xFF30D158), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Request Game",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Remove Friend Button
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 16.dp) {
                                settingsManager.playClickSound()
                                scope.launch {
                                    friendsList = ChesseraMultiplayerManager.removeFriend(context, effectiveUser, friend)
                                    infoMessage = "Removed @${friend.username} from friends."
                                }
                            }
                            .background(Color(0xFFFF453A).copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidSymbolIcon(
                            symbolName = AppleSymbolView.SYM_CLOSE,
                            size = 13.dp,
                            iconColor = android.graphics.Color.parseColor("#FF6961")
                        )
                    }
                }
            }
        }
    }

    selectedFriendForProfile?.let { profileInit ->
        FriendProfileInfoPopupSheet(
            backdrop = backdrop,
            settingsManager = settingsManager,
            accentColor = accentColor,
            fontFamily = fontFamily,
            initialProfile = profileInit,
            onDismiss = { selectedFriendForProfile = null }
        )
    }
}

/**
 * Friend / Opponent Profile Info Popup Modal:
 * Shown whenever the player taps on a friend's profile icon during an Online Multiplayer match
 * or inside the Friends & Online / Room Code sections.
 * Displays:
 * - Friend's Display Name & `@username`
 * - Live Online / In-Match indicator badge
 * - ELO Rating & FIDE-style Rank Title badge
 * - Career Win Rate %, Wins / Played, Draws / Losses, and Win Streak
 */
@Composable
fun FriendProfileInfoPopupSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    initialProfile: ChesseraPlayerPublicProfile,
    activeRoomCode: String? = null,
    currentUser: ChesseraAuthUser? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    val useInvertedGlass = !isNothingMinimal

    var profile by remember(initialProfile.username, initialProfile.displayName) {
        mutableStateOf(initialProfile)
    }
    var isFetchingLive by remember(initialProfile.username, activeRoomCode) {
        mutableStateOf(true)
    }
    var addFriendStatus by remember { mutableStateOf<String?>(null) }
    var isAddingFriend by remember { mutableStateOf(false) }

    LaunchedEffect(initialProfile.username, initialProfile.displayName, activeRoomCode) {
        isFetchingLive = true
        val live = ChesseraMultiplayerManager.fetchPlayerPublicProfile(
            rawIdentifierOrUsername = initialProfile.username.ifBlank { initialProfile.displayName },
            activeRoomCodeForMatch = activeRoomCode,
            fallbackDisplayName = initialProfile.displayName,
            fallbackElo = initialProfile.eloRating
        )
        profile = live
        isFetchingLive = false
    }

    val cleanMyUsername = currentUser?.username?.trim()?.removePrefix("@").orEmpty()
    val canAddAsFriend = currentUser != null &&
        !currentUser.isAnonymous &&
        cleanMyUsername.isNotBlank() &&
        profile.username.isNotBlank() &&
        !profile.username.equals(cleanMyUsername, ignoreCase = true)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .blockBackgroundTouches()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            val primaryText = uiPrimaryText()
            val secondaryText = uiSecondaryText()
            val highlightColor = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF)
            val cardBorder = if (isNothingLight) Color(0xFFD0D0DA) else Color.White.copy(alpha = 0.22f)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        tintColor = accentColor,
                        blurRadius = 18.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Row: "PLAYER PROFILE" badge + Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                color = (if (profile.isOnline) Color(0xFF30D158) else secondaryText).copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = (if (profile.isOnline) Color(0xFF30D158) else secondaryText).copy(alpha = 0.50f),
                                shape = RoundedCornerShape(50.dp)
                            )
                            .padding(horizontal = 11.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    if (profile.isOnline) Color(0xFF30D158) else Color(0xFF8E8E93),
                                    CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (profile.isOnline) "ONLINE PLAYER" else "PLAYER PROFILE",
                            color = if (profile.isOnline) Color(0xFF30D158) else secondaryText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 0.8.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 17.dp) {
                                settingsManager.playClickSound()
                                onDismiss()
                            }
                            .background(uiChipBg(), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidSymbolIcon(
                            symbolName = AppleSymbolView.SYM_CLOSE,
                            size = 15.dp,
                            iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Player's Custom Profile Banner Artwork + Live Online Status Dot
                Box(contentAlignment = Alignment.BottomEnd) {
                    ProfileBannerArtwork(
                        bannerBgId = profile.bannerBg,
                        bannerPieceId = profile.bannerPiece,
                        bannerPieceWhite = profile.bannerPieceWhite,
                        bannerPieceStyle = profile.bannerPieceStyle,
                        fontFamily = fontFamily,
                        badgePillText = "ELO ${profile.eloRating}",
                        showEditButton = false,
                        bannerHeight = 108.dp,
                        cornerShape = RoundedCornerShape(18.dp),
                        modifier = Modifier.border(
                            width = 1.dp,
                            color = cardBorder,
                            shape = RoundedCornerShape(18.dp)
                        )
                    )
                    Box(
                        modifier = Modifier
                            .padding(10.dp)
                            .size(14.dp)
                            .background(
                                if (profile.isOnline) Color(0xFF30D158) else Color(0xFF8E8E93),
                                CircleShape
                            )
                            .border(2.dp, Color.Black, CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Friend's Display Name
                Text(
                    text = profile.displayName.ifBlank { profile.username.ifBlank { "Friend" } },
                    color = primaryText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Friend's @username Pill
                val cleanUname = profile.username.trim().removePrefix("@")
                if (cleanUname.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .background(uiChipBg(), RoundedCornerShape(50.dp))
                            .border(1.dp, cardBorder, RoundedCornerShape(50.dp))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "@$cleanUname",
                            color = highlightColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Prominent ELO Rating & Rank Badge Hero Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = highlightColor.copy(alpha = if (isNothingLight) 0.12f else 0.18f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .border(
                            width = 1.2.dp,
                            color = highlightColor.copy(alpha = 0.50f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(vertical = 16.dp, horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "ELO RATING",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.3.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${profile.eloRating}",
                        color = primaryText,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = fontFamily,
                        letterSpacing = (-0.8).sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                color = Color(0xFFFF9F0A).copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50.dp)
                            )
                            .border(1.dp, Color(0xFFFF9F0A).copy(alpha = 0.55f), RoundedCornerShape(50.dp))
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = profile.rankTitle,
                            color = if (isNothingLight) Color(0xFFB45309) else Color(0xFFFFD60A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Match Stats Grid (Win Rate, Wins / Played, Win Streak)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(uiChipBg(), RoundedCornerShape(16.dp))
                            .border(1.dp, cardBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${profile.winRatePercent}%",
                            color = Color(0xFF30D158),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Win Rate",
                            color = secondaryText,
                            fontSize = 11.sp,
                            fontFamily = fontFamily
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(uiChipBg(), RoundedCornerShape(16.dp))
                            .border(1.dp, cardBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${profile.gamesWon} / ${profile.gamesPlayed}",
                            color = primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Wins / Played",
                            color = secondaryText,
                            fontSize = 11.sp,
                            fontFamily = fontFamily
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(uiChipBg(), RoundedCornerShape(16.dp))
                            .border(1.dp, cardBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${profile.winStreak}",
                            color = Color(0xFFFF9F0A),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Win Streak",
                            color = secondaryText,
                            fontSize = 11.sp,
                            fontFamily = fontFamily
                        )
                    }
                }

                if (isFetchingLive) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Syncing live profile stats...",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontFamily = fontFamily
                    )
                }

                if (!addFriendStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = addFriendStatus!!,
                        color = Color(0xFF30D158),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (canAddAsFriend) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                    if (!isAddingFriend) {
                                        settingsManager.playClickSound()
                                        isAddingFriend = true
                                        scope.launch {
                                            when (val res = ChesseraMultiplayerManager.addFriendByUsername(
                                                context = context,
                                                currentUser = currentUser!!,
                                                targetUsernameRaw = profile.username
                                            )) {
                                                is MultiplayerActionResult.Success -> {
                                                    isAddingFriend = false
                                                    addFriendStatus = res.message
                                                }
                                                is MultiplayerActionResult.Error -> {
                                                    isAddingFriend = false
                                                    addFriendStatus = res.message
                                                }
                                            }
                                        }
                                    }
                                }
                                .background(Color(0xFF30D158).copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFF30D158).copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                .padding(vertical = 12.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isAddingFriend) "Adding..." else "Add Friend",
                                color = if (isNothingLight) Color(0xFF127A30) else Color(0xFF8EF0A4),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                settingsManager.playClickSound()
                                onDismiss()
                            }
                            .background(
                                color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 12.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Close",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }
    }
}

private fun copyRoomCodeToClipboard(context: Context, roomCode: String) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Chessera Room Code", roomCode))
    } catch (_: Exception) {
    }
}
