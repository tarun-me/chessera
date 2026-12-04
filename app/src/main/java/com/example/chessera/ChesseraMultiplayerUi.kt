package com.example.chessera

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

private data class LichessPoolOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val timeMinutes: Int,
    val incrementSeconds: Int
)

private val LICHESS_POOLS = listOf(
    LichessPoolOption("10+5", "10 + 5", "Rapid", 10, 5),
    LichessPoolOption("15+10", "15 + 10", "Rapid", 15, 10),
    LichessPoolOption("20+0", "20 + 0", "Classical", 20, 0)
)

@Composable
fun LichessMatchmakingSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    isLichessLinked: Boolean,
    isMissingChallengeScope: Boolean,
    lichessAccount: TokenVault.LichessAccountSummary?,
    isSearching: Boolean,
    searchStatusText: String?,
    initialTab: Int = 0,
    friendsList: List<LichessFriendManager.FriendEntry> = emptyList(),
    isLoadingFriends: Boolean = false,
    friendsStatusMessage: String? = null,
    hostedRoom: LichessRoomManager.RoomPayload? = null,
    hostedRoomAutoAccept: Boolean = true,
    initialJoinRoomCode: String = "",
    openChallengeResult: LichessRoomManager.OpenChallengeResult? = null,
    roomStatusMessage: String? = null,
    onLoginWithLichess: () -> Unit,
    onStartSearch: (timeMinutes: Int, incrementSeconds: Int, rated: Boolean) -> Unit,
    onCancelSearch: () -> Unit,
    onRefreshFriends: () -> Unit = {},
    onFollowFriend: (String) -> Unit = {},
    onUnfollowFriend: (String) -> Unit = {},
    onOpenChallengeSetup: (String) -> Unit = {},
    onCreateHostedRoom: (Int, Int, String, Boolean, Boolean) -> Unit = { _, _, _, _, _ -> },
    onHostedRoomAutoAcceptChanged: (Boolean) -> Unit = {},
    onCloseHostedRoom: () -> Unit = {},
    onJoinRoomCode: (String) -> Unit = {},
    onCreateOpenWebLink: (Int, Int) -> Unit = { _, _ -> },
    onClearOpenWebLink: () -> Unit = {},
    onOpenWebSeatUrl: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var selectedPoolIndex by remember { mutableIntStateOf(0) }
    var ratedMatch by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .blockBackgroundTouches()
            .padding(horizontal = 16.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp)
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    cornerRadius = 28.dp,
                    tintColor = Color(0xFF30D158),
                    surfaceAlpha = 0.20f,
                    blurRadius = 28.dp,
                    refractionHeight = 14.dp,
                    refractionAmount = 28.dp
                )
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Play on Lichess",
                        color = primaryText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                    Text(
                        text = "Quick Match • Online Friends • Room Codes",
                        color = secondaryText,
                        fontSize = 12.sp,
                        fontFamily = fontFamily
                    )
                }
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_CLOSE,
                    tintColor = accentColor,
                    size = 34.dp,
                    onClick = {
                        settingsManager.playClickSound()
                        if (isSearching) onCancelSearch()
                        onDismiss()
                    }
                )
            }

            if (!isLichessLinked) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(uiChipBg(), RoundedCornerShape(18.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Connect Lichess to Play Online",
                        color = primaryText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                    Text(
                        text = "Link your Lichess.org account via PKCE browser sign-in to play pools, challenge friends, or create room codes. Offline Stockfish AI, Freestyle, and Pass & Play are always available.",
                        color = secondaryText,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        fontFamily = fontFamily
                    )
                    if (!searchStatusText.isNullOrBlank()) {
                        Text(
                            text = searchStatusText,
                            color = Color(0xFFFF6961),
                            fontSize = 12.sp,
                            fontFamily = fontFamily
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidBouncyClick(pressedScale = 0.97f) {
                                settingsManager.playClickSound()
                                onLoginWithLichess()
                            }
                            .background(Color(0xFF0A84FF).copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                            .border(1.dp, Color(0xFF0A84FF).copy(alpha = 0.80f), RoundedCornerShape(14.dp))
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Login with Lichess",
                            color = primaryText,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            } else {
                if (lichessAccount != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF30D158).copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                            .border(1.dp, Color(0xFF30D158).copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(Color(0xFF30D158), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lichessAccount.username,
                                color = primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildLichessRatingSummary(lichessAccount),
                                color = secondaryText,
                                fontSize = 11.sp,
                                fontFamily = fontFamily
                            )
                        }
                    }
                }

                if (isMissingChallengeScope) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFFD60A).copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .border(1.dp, Color(0xFFFFD60A).copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tap Reconnect Lichess once to grant friend-challenge & follow permissions.",
                            color = primaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .liquidBouncyClick(pressedScale = 0.95f) {
                                    settingsManager.playClickSound()
                                    onLoginWithLichess()
                                }
                                .background(Color(0xFF0A84FF).copy(alpha = 0.32f), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0xFF0A84FF), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Reconnect Lichess",
                                color = primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }
                }

                // Segmented Sub-Tab Bar: Quick Match | Friends | Room Code
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(uiChipBg(), RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Quick Match", "Friends", "Room Code").forEachIndexed { idx, tabLabel ->
                        val selected = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidBouncyClick(pressedScale = 0.96f) {
                                    settingsManager.playClickSound()
                                    activeTab = idx
                                    if (idx == 1 && friendsList.isEmpty() && !isLoadingFriends) {
                                        onRefreshFriends()
                                    }
                                }
                                .background(
                                    if (selected) Color(0xFF30D158).copy(alpha = 0.28f) else Color.Transparent,
                                    RoundedCornerShape(10.dp)
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) Color(0xFF30D158).copy(alpha = 0.70f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabLabel,
                                color = primaryText,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = fontFamily,
                                maxLines = 1
                            )
                        }
                    }
                }

                when (activeTab) {
                    0 -> QuickMatchTabSection(
                        settingsManager = settingsManager,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        selectedPoolIndex = selectedPoolIndex,
                        onSelectPool = { selectedPoolIndex = it },
                        ratedMatch = ratedMatch,
                        onRatedChanged = { ratedMatch = it },
                        isSearching = isSearching,
                        searchStatusText = searchStatusText,
                        onStartSearch = onStartSearch,
                        onCancelSearch = onCancelSearch
                    )

                    1 -> FriendsTabSection(
                        settingsManager = settingsManager,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        friendsList = friendsList,
                        isLoadingFriends = isLoadingFriends,
                        friendsStatusMessage = friendsStatusMessage,
                        onRefreshFriends = onRefreshFriends,
                        onFollowFriend = onFollowFriend,
                        onUnfollowFriend = onUnfollowFriend,
                        onOpenChallengeSetup = onOpenChallengeSetup
                    )

                    else -> RoomCodeTabSection(
                        context = context,
                        settingsManager = settingsManager,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        hostedRoom = hostedRoom,
                        hostedRoomAutoAccept = hostedRoomAutoAccept,
                        initialJoinRoomCode = initialJoinRoomCode,
                        openChallengeResult = openChallengeResult,
                        roomStatusMessage = roomStatusMessage,
                        onCreateHostedRoom = onCreateHostedRoom,
                        onHostedRoomAutoAcceptChanged = onHostedRoomAutoAcceptChanged,
                        onCloseHostedRoom = onCloseHostedRoom,
                        onJoinRoomCode = onJoinRoomCode,
                        onCreateOpenWebLink = onCreateOpenWebLink,
                        onClearOpenWebLink = onClearOpenWebLink,
                        onOpenWebSeatUrl = onOpenWebSeatUrl
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickMatchTabSection(
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    selectedPoolIndex: Int,
    onSelectPool: (Int) -> Unit,
    ratedMatch: Boolean,
    onRatedChanged: (Boolean) -> Unit,
    isSearching: Boolean,
    searchStatusText: String?,
    onStartSearch: (Int, Int, Boolean) -> Unit,
    onCancelSearch: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "TIME CONTROL (RAPID / CLASSICAL)",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LICHESS_POOLS.forEachIndexed { idx, pool ->
                val selected = selectedPoolIndex == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.96f) {
                            if (!isSearching) {
                                settingsManager.playClickSound()
                                onSelectPool(idx)
                            }
                        }
                        .background(
                            if (selected) Color(0xFF30D158).copy(alpha = 0.24f) else uiChipBg(),
                            RoundedCornerShape(16.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) Color(0xFF30D158) else accentColor.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = pool.label,
                        color = primaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = fontFamily
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = pool.subtitle,
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontFamily = fontFamily
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(true to "Rated", false to "Casual").forEach { (isRatedOpt, label) ->
                val active = ratedMatch == isRatedOpt
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.96f) {
                            if (!isSearching) {
                                settingsManager.playClickSound()
                                onRatedChanged(isRatedOpt)
                            }
                        }
                        .background(
                            if (active) Color(0xFF0A84FF).copy(alpha = 0.25f) else uiChipBg(),
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = primaryText,
                        fontSize = 13.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = fontFamily
                    )
                }
            }
        }

        Text(
            text = "Fair Play: Stockfish evaluation, hint arrows, and Undo are disabled during live Lichess games.",
            color = secondaryText.copy(alpha = 0.88f),
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontFamily = fontFamily
        )

        if (!searchStatusText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFFD60A).copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFFFD60A).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = searchStatusText,
                    color = primaryText,
                    fontSize = 12.sp,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        settingsManager.playClickSound()
                        onCancelSearch()
                    }
                    .background(Color(0xFFF43F5E).copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Cancel Search",
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        } else {
            val chosen = LICHESS_POOLS[selectedPoolIndex]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        settingsManager.playClickSound()
                        onStartSearch(chosen.timeMinutes, chosen.incrementSeconds, ratedMatch)
                    }
                    .background(Color(0xFF30D158).copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF30D158).copy(alpha = 0.82f), RoundedCornerShape(14.dp))
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Find ${chosen.label} ${if (ratedMatch) "Rated" else "Casual"} Match",
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

@Composable
private fun FriendsTabSection(
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    friendsList: List<LichessFriendManager.FriendEntry>,
    isLoadingFriends: Boolean,
    friendsStatusMessage: String?,
    onRefreshFriends: () -> Unit,
    onFollowFriend: (String) -> Unit,
    onUnfollowFriend: (String) -> Unit,
    onOpenChallengeSetup: (String) -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    var directUsername by remember { mutableStateOf("") }
    var followUsername by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Direct Challenge Any Lichess Username
        Text(
            text = "CHALLENGE ANY LICHESS PLAYER",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassInlineInput(
                value = directUsername,
                onValueChange = { directUsername = it },
                placeholder = "Type Lichess username...",
                fontFamily = fontFamily,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        val clean = LichessFriendManager.cleanUsername(directUsername)
                        if (clean.isNotEmpty()) {
                            settingsManager.playClickSound()
                            onOpenChallengeSetup(clean)
                        }
                    }
                    .background(Color(0xFF0A84FF).copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF0A84FF).copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Text(
                    text = "Challenge",
                    color = primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }

        // Add / Follow Friend Input
        Text(
            text = "ADD / FOLLOW FRIEND",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassInlineInput(
                value = followUsername,
                onValueChange = { followUsername = it },
                placeholder = "Follow friend username...",
                fontFamily = fontFamily,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        val clean = LichessFriendManager.cleanUsername(followUsername)
                        if (clean.isNotEmpty()) {
                            settingsManager.playClickSound()
                            onFollowFriend(clean)
                            followUsername = ""
                        }
                    }
                    .background(Color(0xFF30D158).copy(alpha = 0.24f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF30D158).copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Text(
                    text = "Follow",
                    color = primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }

        if (!friendsStatusMessage.isNullOrBlank()) {
            Text(
                text = friendsStatusMessage,
                color = Color(0xFFFFD60A),
                fontSize = 11.5.sp,
                fontFamily = fontFamily
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FOLLOWING (${friendsList.size})",
                color = secondaryText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                fontFamily = fontFamily
            )
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.94f) {
                        if (!isLoadingFriends) {
                            settingsManager.playClickSound()
                            onRefreshFriends()
                        }
                    }
                    .background(uiChipBg(), RoundedCornerShape(10.dp))
                    .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isLoadingFriends) "Refreshing..." else "Refresh",
                    color = primaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }
        }

        if (friendsList.isEmpty()) {
            Text(
                text = if (isLoadingFriends) {
                    "Loading followed players & live status..."
                } else {
                    "No followed Lichess friends yet. Follow someone above or challenge any username directly."
                },
                color = secondaryText,
                fontSize = 12.sp,
                fontFamily = fontFamily
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                friendsList.forEach { friend ->
                    val dotColor = when (friend.presenceRank()) {
                        0 -> Color(0xFF30D158) // Online
                        1 -> Color(0xFFFFD60A) // In Game
                        else -> Color(0xFF8E8E93) // Offline
                    }
                    val ratingSummary = buildString {
                        if (friend.rapidRating > 0) append("R:${friend.rapidRating}")
                        if (friend.blitzRating > 0) {
                            if (isNotEmpty()) append(" • ")
                            append("B:${friend.blitzRating}")
                        }
                    }.ifBlank { "Standard" }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(uiChipBg(), RoundedCornerShape(14.dp))
                            .border(1.dp, accentColor.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(dotColor, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = friend.username,
                                color = primaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${friend.presenceLabel()} • $ratingSummary",
                                color = secondaryText,
                                fontSize = 11.sp,
                                fontFamily = fontFamily,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .liquidBouncyClick(pressedScale = 0.94f) {
                                    settingsManager.playClickSound()
                                    onOpenChallengeSetup(friend.username)
                                }
                                .background(Color(0xFF30D158).copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0xFF30D158).copy(alpha = 0.68f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Challenge",
                                color = primaryText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .liquidBouncyClick(pressedScale = 0.94f) {
                                    settingsManager.playClickSound()
                                    onUnfollowFriend(friend.username)
                                }
                                .background(Color(0xFFF43F5E).copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "✕",
                                color = primaryText,
                                fontSize = 11.sp,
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

@Composable
private fun RoomCodeTabSection(
    context: Context,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    hostedRoom: LichessRoomManager.RoomPayload?,
    hostedRoomAutoAccept: Boolean,
    initialJoinRoomCode: String,
    openChallengeResult: LichessRoomManager.OpenChallengeResult?,
    roomStatusMessage: String?,
    onCreateHostedRoom: (Int, Int, String, Boolean, Boolean) -> Unit,
    onHostedRoomAutoAcceptChanged: (Boolean) -> Unit,
    onCloseHostedRoom: () -> Unit,
    onJoinRoomCode: (String) -> Unit,
    onCreateOpenWebLink: (Int, Int) -> Unit,
    onClearOpenWebLink: () -> Unit,
    onOpenWebSeatUrl: (String) -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    var tcIndex by remember { mutableIntStateOf(4) } // default 10+5
    var hostColor by remember { mutableStateOf("random") }
    var roomRated by remember { mutableStateOf(false) }
    var autoAccept by remember(hostedRoomAutoAccept) { mutableStateOf(hostedRoomAutoAccept) }
    var joinInput by remember(initialJoinRoomCode) { mutableStateOf(initialJoinRoomCode) }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!roomStatusMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFFD60A).copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFFFD60A).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = roomStatusMessage,
                    color = primaryText,
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }
        }

        // SECTION A: APP-TO-APP ROOM CODE (CH-...)
        Text(
            text = "A. APP-TO-APP ROOM CODE (CH-...)",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )

        if (hostedRoom == null) {
            TimeControlChipStrip(
                selectedIndex = tcIndex,
                onSelectIndex = {
                    settingsManager.playClickSound()
                    tcIndex = it
                },
                fontFamily = fontFamily,
                accentColor = accentColor
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("random" to "Random", "white" to "White", "black" to "Black").forEach { (key, label) ->
                    val active = hostColor == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.96f) {
                                settingsManager.playClickSound()
                                hostColor = key
                            }
                            .background(if (active) Color(0xFF0A84FF).copy(alpha = 0.26f) else uiChipBg(), RoundedCornerShape(10.dp))
                            .border(1.dp, if (active) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = fontFamily)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(false to "Casual", true to "Rated").forEach { (isR, lbl) ->
                    val active = roomRated == isR
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.96f) {
                                settingsManager.playClickSound()
                                roomRated = isR
                            }
                            .background(if (active) Color(0xFF30D158).copy(alpha = 0.24f) else uiChipBg(), RoundedCornerShape(10.dp))
                            .border(1.dp, if (active) Color(0xFF30D158) else Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = fontFamily)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Auto-Accept Joining Friend",
                    color = primaryText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = fontFamily
                )
                Switch(
                    checked = autoAccept,
                    onCheckedChange = {
                        autoAccept = it
                        onHostedRoomAutoAcceptChanged(it)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF30D158))
                )
            }

            val preset = LichessChallengeManager.DIRECT_TIME_CONTROLS[tcIndex]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        settingsManager.playClickSound()
                        onCreateHostedRoom(preset.clockLimitSeconds, preset.clockIncrementSeconds, hostColor, roomRated, autoAccept)
                    }
                    .background(Color(0xFF30D158).copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF30D158).copy(alpha = 0.80f), RoundedCornerShape(14.dp))
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Create Room (${preset.label})",
                    color = primaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF30D158).copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFF30D158).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Room Open — Waiting for Friend",
                    color = Color(0xFF30D158),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Text(
                    text = hostedRoom.roomCode,
                    color = primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${hostedRoom.timeControlLabel()} • Host: ${hostedRoom.hostColor} • ${if (hostedRoom.rated) "Rated" else "Casual"}",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                settingsManager.playClickSound()
                                copyToClipboard(context, "Chessera Room Code", hostedRoom.roomCode)
                                copiedFeedback = "Room code copied!"
                            }
                            .background(uiChipBg(), RoundedCornerShape(10.dp))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Copy Code", color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                settingsManager.playClickSound()
                                shareTextIntent(
                                    context,
                                    "Join my Chessera Lichess match (${hostedRoom.timeControlLabel()}): ${hostedRoom.roomCode}\n${hostedRoom.deepLinkUri}"
                                )
                            }
                            .background(Color(0xFF0A84FF).copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFF0A84FF), RoundedCornerShape(10.dp))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Share Link", color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                    Box(
                        modifier = Modifier
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                settingsManager.playClickSound()
                                onCloseHostedRoom()
                            }
                            .background(Color(0xFFF43F5E).copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Close", color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                }
                if (!copiedFeedback.isNullOrBlank()) {
                    Text(copiedFeedback!!, color = Color(0xFF30D158), fontSize = 11.sp, fontFamily = fontFamily)
                }
            }
        }

        // JOIN ROOM
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassInlineInput(
                value = joinInput,
                onValueChange = { joinInput = it },
                placeholder = "Paste CH-... room code or link",
                fontFamily = fontFamily,
                accentColor = accentColor,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        if (joinInput.trim().isNotEmpty()) {
                            settingsManager.playClickSound()
                            onJoinRoomCode(joinInput.trim())
                        }
                    }
                    .background(Color(0xFF0A84FF).copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF0A84FF).copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Text("Join Room", color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // SECTION B: OPEN WEB LINK (PLAY ANYONE — EVEN WITHOUT CHESSERA)
        Text(
            text = "B. OPEN WEB LINK (PLAY ANYONE ON LICHESS)",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )

        if (openChallengeResult == null) {
            val preset = LichessChallengeManager.DIRECT_TIME_CONTROLS[tcIndex]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        settingsManager.playClickSound()
                        onCreateOpenWebLink(preset.clockLimitSeconds, preset.clockIncrementSeconds)
                    }
                    .background(uiChipBg(), RoundedCornerShape(14.dp))
                    .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Create Open Web Link (${preset.label} Casual)",
                    color = primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(uiChipBg(), RoundedCornerShape(16.dp))
                    .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Open Lichess Challenge Ready",
                    color = primaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Text(
                    text = openChallengeResult.urlBlack.ifBlank { openChallengeResult.url },
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                settingsManager.playClickSound()
                                val oppLink = openChallengeResult.urlBlack.ifBlank { openChallengeResult.url }
                                shareTextIntent(context, "Play me on Lichess: $oppLink")
                            }
                            .background(Color(0xFF0A84FF).copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFF0A84FF), RoundedCornerShape(10.dp))
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Share Opponent Link", color = primaryText, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                settingsManager.playClickSound()
                                onOpenWebSeatUrl(openChallengeResult.urlWhite.ifBlank { openChallengeResult.url })
                            }
                            .background(Color(0xFF30D158).copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFF30D158), RoundedCornerShape(10.dp))
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Join My Seat", color = primaryText, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .liquidBouncyClick(pressedScale = 0.95f) {
                            settingsManager.playClickSound()
                            onClearOpenWebLink()
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Reset", color = secondaryText, fontSize = 11.sp, fontFamily = fontFamily)
                }
            }
        }
    }
}

@Composable
fun ChallengeSetupDialog(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    targetUsername: String,
    onSendChallenge: (targetUsername: String, limitSec: Int, incSec: Int, color: String, rated: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    var tcIndex by remember { mutableIntStateOf(2) } // 5+3
    var sideColor by remember { mutableStateOf("random") }
    var rated by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .blockBackgroundTouches()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(26.dp),
                    cornerRadius = 26.dp,
                    tintColor = accentColor,
                    surfaceAlpha = 0.22f
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Challenge $targetUsername",
                    color = primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_CLOSE,
                    tintColor = accentColor,
                    size = 32.dp,
                    onClick = {
                        settingsManager.playClickSound()
                        onDismiss()
                    }
                )
            }

            Text("TIME CONTROL", color = secondaryText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            TimeControlChipStrip(
                selectedIndex = tcIndex,
                onSelectIndex = {
                    settingsManager.playClickSound()
                    tcIndex = it
                },
                fontFamily = fontFamily,
                accentColor = accentColor
            )

            Text("SIDE", color = secondaryText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("random" to "Random", "white" to "White", "black" to "Black").forEach { (key, lbl) ->
                    val active = sideColor == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.96f) {
                                settingsManager.playClickSound()
                                sideColor = key
                            }
                            .background(if (active) Color(0xFF0A84FF).copy(alpha = 0.26f) else uiChipBg(), RoundedCornerShape(10.dp))
                            .border(1.dp, if (active) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = primaryText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = fontFamily)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "Casual", true to "Rated").forEach { (rOpt, lbl) ->
                    val active = rated == rOpt
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.96f) {
                                settingsManager.playClickSound()
                                rated = rOpt
                            }
                            .background(if (active) Color(0xFF30D158).copy(alpha = 0.24f) else uiChipBg(), RoundedCornerShape(10.dp))
                            .border(1.dp, if (active) Color(0xFF30D158) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, color = primaryText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = fontFamily)
                    }
                }
            }

            val chosen = LichessChallengeManager.DIRECT_TIME_CONTROLS[tcIndex]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        settingsManager.playClickSound()
                        onSendChallenge(targetUsername, chosen.clockLimitSeconds, chosen.clockIncrementSeconds, sideColor, rated)
                    }
                    .background(Color(0xFF30D158).copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF30D158), RoundedCornerShape(14.dp))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Send ${chosen.label} Challenge",
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

@Composable
fun WaitingChallengeDialog(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    opponentUsername: String,
    onCancelChallenge: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .blockBackgroundTouches()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    tintColor = accentColor,
                    surfaceAlpha = 0.22f
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Waiting for $opponentUsername...",
                color = primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Challenge is live on Lichess. Keep this open until your friend accepts.",
                color = secondaryText,
                fontSize = 12.5.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.96f) {
                        settingsManager.playClickSound()
                        onCancelChallenge()
                    }
                    .background(Color(0xFFF43F5E).copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFFF43F5E), RoundedCornerShape(14.dp))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Cancel Challenge", color = primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            }
        }
    }
}

@Composable
fun LiveIncomingLichessInviteBanner(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    fontFamily: FontFamily,
    challenge: LichessChallengeManager.IncomingChallenge,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(22.dp),
                cornerRadius = 22.dp,
                tintColor = Color(0xFF30D158),
                surfaceAlpha = 0.28f,
                blurRadius = 24.dp,
                refractionHeight = 12.dp,
                refractionAmount = 24.dp
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lichess Challenge from ${challenge.challengerUsername}",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val ratingStr = if (challenge.challengerRating > 0) " (${challenge.challengerRating})" else ""
                Text(
                    text = "${challenge.timeControlLabel} • ${if (challenge.rated) "Rated" else "Casual"}$ratingStr",
                    color = secondaryText,
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        settingsManager.playClickSound()
                        onDecline()
                    }
                    .background(Color(0xFFF43F5E).copy(alpha = 0.26f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Decline", color = primaryText, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        settingsManager.playClickSound()
                        onAccept()
                    }
                    .background(Color(0xFF30D158).copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF30D158).copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Accept", color = primaryText, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily)
            }
        }
    }
}

@Composable
private fun TimeControlChipStrip(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    fontFamily: FontFamily,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LichessChallengeManager.DIRECT_TIME_CONTROLS.forEachIndexed { idx, preset ->
            val selected = selectedIndex == idx
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.95f) { onSelectIndex(idx) }
                    .background(
                        if (selected) Color(0xFF30D158).copy(alpha = 0.25f) else uiChipBg(),
                        RoundedCornerShape(10.dp)
                    )
                    .border(
                        1.dp,
                        if (selected) Color(0xFF30D158) else accentColor.copy(alpha = 0.20f),
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = preset.label,
                    color = uiPrimaryText(),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

@Composable
private fun GlassInlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    fontFamily: FontFamily,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(uiChipBg(), RoundedCornerShape(12.dp))
            .border(1.dp, accentColor.copy(alpha = 0.26f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = uiSecondaryText().copy(alpha = 0.55f),
                fontSize = 12.5.sp,
                fontFamily = fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = uiPrimaryText(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = fontFamily
            ),
            cursorBrush = SolidColor(uiPrimaryText()),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareTextIntent(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Chessera Match"))
}

@Composable
fun LichessOpponentInfoDialog(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    opponentName: String,
    opponentRating: Int,
    speedLabel: String,
    rated: Boolean,
    gameId: String,
    onDismiss: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .blockBackgroundTouches()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    tintColor = accentColor,
                    surfaceAlpha = 0.22f
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = opponentName.ifBlank { "Lichess Opponent" },
                    color = primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_CLOSE,
                    tintColor = accentColor,
                    size = 32.dp,
                    onClick = {
                        settingsManager.playClickSound()
                        onDismiss()
                    }
                )
            }
            Text(
                text = buildString {
                    if (opponentRating > 0) append("Rating: $opponentRating  •  ")
                    append(speedLabel.replaceFirstChar { it.uppercase() })
                    append(if (rated) " Rated" else " Casual")
                },
                color = secondaryText,
                fontSize = 13.sp,
                fontFamily = fontFamily
            )
            if (gameId.isNotBlank()) {
                Text(
                    text = "Lichess Game ID: $gameId",
                    color = secondaryText.copy(alpha = 0.8f),
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily
                )
            }
        }
    }
}
