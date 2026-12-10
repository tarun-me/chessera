package com.example.chessera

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

@Composable
fun LocalProfileAvatarCircle(
    initials: String,
    accentColorArgb: Int,
    size: Dp = 44.dp,
    fontFamily: FontFamily
) {
    val bgColor = Color(accentColorArgb)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor.copy(alpha = 0.24f), CircleShape)
            .border(1.5.dp, bgColor.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.ifBlank { "PL" }.take(2),
            color = uiPrimaryText(),
            fontSize = (size.value * 0.36f).sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = fontFamily
        )
    }
}

@Composable
fun ProfileAccountActionSection(
    localProfile: LocalProfileManager.ProfileSnapshot,
    isLichessLinked: Boolean,
    lichessAccount: TokenVault.LichessAccountSummary?,
    isMissingChallengeScope: Boolean = false,
    isBusy: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    onOpenManageProfile: () -> Unit,
    onOpenPlayLichess: () -> Unit,
    onLoginWithLichess: () -> Unit,
    onDisconnectLichess: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = iosGrayText()
    val sysBlue = iosBlue()
    val sysGreen = iosGreen()
    val sysRed = iosRed()
    val sysOrange = iosOrange()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.96f, onClick = onOpenManageProfile)
                    .background(iosControlBg(), RoundedCornerShape(14.dp))
                    .border(1.dp, iosHairlineBorder(), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Edit Local Profile",
                    color = primaryText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isLichessLinked) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.96f, onClick = onOpenPlayLichess)
                        .background(sysGreen, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Play Lichess",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.96f) {
                            if (!isBusy) onLoginWithLichess()
                        }
                        .background(sysBlue, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isBusy) "Connecting..." else "Login with Lichess",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (isLichessLinked && lichessAccount != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(iosGroupedCardBg(), RoundedCornerShape(14.dp))
                    .border(1.dp, iosHairlineBorder(), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lichess: ${lichessAccount.username}",
                        color = primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildLichessRatingSummary(lichessAccount),
                        color = secondaryText,
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .liquidBouncyClick(pressedScale = 0.94f) {
                            if (!isBusy) onDisconnectLichess()
                        }
                        .background(sysRed, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Disconnect",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }
            if (isMissingChallengeScope) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sysOrange.copy(alpha = 0.16f).compositeOver(iosGroupedCardBg()), RoundedCornerShape(12.dp))
                        .border(1.dp, sysOrange.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Friend invites require updated Lichess scopes.",
                        color = primaryText,
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                if (!isBusy) onLoginWithLichess()
                            }
                            .background(sysBlue, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Reconnect Lichess",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        } else {
            Text(
                text = "Local stats: ${localProfile.totalWins()}W • ${localProfile.totalLosses()}L • ${localProfile.totalDraws()}D  (100% offline-first)",
                color = secondaryText,
                fontSize = 11.5.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ManageProfileSubPageContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    lowProcessorAmoledMode: Boolean,
    localProfile: LocalProfileManager.ProfileSnapshot,
    isLichessLinked: Boolean,
    lichessAccount: TokenVault.LichessAccountSummary?,
    isMissingChallengeScope: Boolean = false,
    lichessStatusMessage: String?,
    isBusy: Boolean,
    onBackToProfile: () -> Unit,
    onSaveLocalProfile: (String, Int, String) -> Unit,
    onLoginWithLichess: () -> Unit,
    onRefreshLichessAccount: () -> Unit,
    onDisconnectLichess: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = iosGrayText()
    val sysBlue = iosBlue()
    val sysGreen = iosGreen()
    val cardRadius = if (lowProcessorAmoledMode) 20.dp else 24.dp
    val backTintColor = sysBlue
    val backTintInt = if (isNothingLightTheme()) {
        android.graphics.Color.parseColor("#007AFF")
    } else {
        android.graphics.Color.parseColor("#0A84FF")
    }

    var nameInput by remember(localProfile.displayName) { mutableStateOf(localProfile.displayName) }
    var selectedColorArgb by remember(localProfile.accentColorArgb) { mutableIntStateOf(localProfile.accentColorArgb) }
    var selectedBoardMode by remember(localProfile.preferredBoardMode) { mutableStateOf(localProfile.preferredBoardMode) }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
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
            text = "Local Profile & Lichess",
            color = primaryText,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
    }

    // 1. On-Device Identity Card (iPhone Settings Grouped Card Style)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = sysBlue,
                surfaceAlpha = 0.16f,
                isDarkModal = true
            )
            .background(iosSheetBg(), RoundedCornerShape(cardRadius))
            .border(1.dp, iosHairlineBorder(), RoundedCornerShape(cardRadius))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LocalProfileAvatarCircle(
                initials = LocalProfileManager.computeInitials(nameInput),
                accentColorArgb = selectedColorArgb,
                size = 54.dp,
                fontFamily = fontFamily
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Local On-Device Profile",
                    color = primaryText,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Text(
                    text = "Saved locally without any account or telemetry",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily
                )
            }
        }

        Text(
            text = "DISPLAY NAME",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(iosGroupedCardBg(), RoundedCornerShape(14.dp))
                .border(1.dp, iosHairlineBorder(), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (nameInput.isEmpty()) {
                Text(
                    text = "Player",
                    color = Color(0xFF8E8E93),
                    fontSize = 14.sp,
                    fontFamily = fontFamily
                )
            }
            BasicTextField(
                value = nameInput,
                onValueChange = { if (it.length <= 24) nameInput = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                ),
                cursorBrush = SolidColor(primaryText),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val sanitized = LocalProfileManager.sanitizeDisplayName(nameInput)
                    nameInput = sanitized
                    onSaveLocalProfile(sanitized, selectedColorArgb, selectedBoardMode)
                    savedBanner = "Saved profile locally"
                }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            text = "AVATAR ACCENT COLOR",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LocalProfileManager.ACCENT_PALETTE.forEach { argb ->
                val isSelected = selectedColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 17.dp) {
                            settingsManager.playClickSound()
                            selectedColorArgb = argb
                        }
                        .background(Color(argb), CircleShape)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                )
            }
        }

        Text(
            text = "PREFERRED BOARD MODE",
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
            listOf(LocalProfileManager.BOARD_MODE_2D, LocalProfileManager.BOARD_MODE_3D).forEach { mode ->
                val active = selectedBoardMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.96f) {
                            settingsManager.playClickSound()
                            selectedBoardMode = mode
                        }
                        .background(
                            if (active) sysBlue.copy(alpha = 0.24f).compositeOver(iosGroupedCardBg()) else iosControlBg(),
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) sysBlue else iosHairlineBorder(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$mode Board",
                        color = primaryText,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = fontFamily
                    )
                }
            }
        }

        if (!savedBanner.isNullOrBlank()) {
            Text(
                text = savedBanner!!,
                color = sysGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidBouncyClick(pressedScale = 0.97f) {
                    settingsManager.playClickSound()
                    val clean = LocalProfileManager.sanitizeDisplayName(nameInput)
                    nameInput = clean
                    onSaveLocalProfile(clean, selectedColorArgb, selectedBoardMode)
                    savedBanner = "Profile saved on device."
                }
                .background(sysGreen, RoundedCornerShape(14.dp))
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Save Local Profile",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 2. Per-Mode W/L/D Counters Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = sysBlue,
                surfaceAlpha = 0.15f,
                isDarkModal = true
            )
            .background(iosSheetBg(), RoundedCornerShape(cardRadius))
            .border(1.dp, iosHairlineBorder(), RoundedCornerShape(cardRadius))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "W / L / D BY MODE",
            color = secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )
        ModeStatsSummaryRow("vs Stockfish (AI)", localProfile.aiStats, fontFamily)
        ModeStatsSummaryRow("Pass & Play", localProfile.passAndPlayStats, fontFamily)
        ModeStatsSummaryRow("Freestyle Chess", localProfile.freestyleStats, fontFamily)
        ModeStatsSummaryRow("Lichess Online", localProfile.lichessStats, fontFamily)
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 3. Optional Login with Lichess Card
    LichessConnectionCard(
        backdrop = backdrop,
        cardRadius = cardRadius,
        accentColor = accentColor,
        fontFamily = fontFamily,
        isLichessLinked = isLichessLinked,
        lichessAccount = lichessAccount,
        isMissingChallengeScope = isMissingChallengeScope,
        statusMessage = lichessStatusMessage,
        isBusy = isBusy,
        onLoginWithLichess = onLoginWithLichess,
        onRefreshProfile = onRefreshLichessAccount,
        onDisconnect = onDisconnectLichess
    )
}

@Composable
fun LichessConnectionCard(
    backdrop: Backdrop,
    cardRadius: Dp,
    accentColor: Color,
    fontFamily: FontFamily,
    isLichessLinked: Boolean,
    lichessAccount: TokenVault.LichessAccountSummary?,
    isMissingChallengeScope: Boolean = false,
    statusMessage: String?,
    isBusy: Boolean,
    onLoginWithLichess: () -> Unit,
    onRefreshProfile: () -> Unit,
    onDisconnect: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = iosGrayText()
    val sysBlue = iosBlue()
    val sysGreen = iosGreen()
    val sysRed = iosRed()
    val sysOrange = iosOrange()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(cardRadius),
                cornerRadius = cardRadius,
                tintColor = if (isLichessLinked) sysGreen else sysBlue,
                surfaceAlpha = 0.16f,
                isDarkModal = true
            )
            .background(iosSheetBg(), RoundedCornerShape(cardRadius))
            .border(1.dp, iosHairlineBorder(), RoundedCornerShape(cardRadius))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isLichessLinked) "LICHESS CONNECTED" else "OPTIONAL ONLINE PLAY",
            color = if (isLichessLinked) sysGreen else secondaryText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            fontFamily = fontFamily
        )

        if (isLichessLinked) {
            Text(
                text = lichessAccount?.username?.takeIf { it.isNotBlank() } ?: "Connected Lichess Account",
                color = primaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            Text(
                text = if (lichessAccount != null) {
                    buildLichessRatingSummary(lichessAccount)
                } else {
                    "Fetching Rapid & Classical ratings..."
                },
                color = secondaryText,
                fontSize = 13.sp,
                fontFamily = fontFamily
            )
            if (isMissingChallengeScope) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sysOrange.copy(alpha = 0.16f).compositeOver(iosGroupedCardBg()), RoundedCornerShape(12.dp))
                        .border(1.dp, sysOrange.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Missing challenge:write / follow permissions.",
                        color = primaryText,
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                if (!isBusy) onLoginWithLichess()
                            }
                            .background(sysBlue, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Reconnect Lichess",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    color = sysOrange,
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.96f) {
                            if (!isBusy) onRefreshProfile()
                        }
                        .background(iosControlBg(), RoundedCornerShape(12.dp))
                        .border(1.dp, iosHairlineBorder(), RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isBusy) "Syncing..." else "Refresh Ratings",
                        color = sysBlue,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.96f) {
                            if (!isBusy) onDisconnect()
                        }
                        .background(sysRed, RoundedCornerShape(12.dp))
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Disconnect Lichess",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }
        } else {
            Text(
                text = "Login with Lichess",
                color = primaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            Text(
                text = "Connect via OAuth2 PKCE (io.github.tarunme.chessera://lichess-auth) for rated or casual Rapid & Classical matches on Lichess.org. Your token is encrypted in AndroidKeyStore.",
                color = secondaryText,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                fontFamily = fontFamily
            )
            if (isMissingChallengeScope) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sysOrange.copy(alpha = 0.16f).compositeOver(iosGroupedCardBg()), RoundedCornerShape(12.dp))
                        .border(1.dp, sysOrange.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Missing challenge:write / follow permissions.",
                        color = primaryText,
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .liquidBouncyClick(pressedScale = 0.95f) {
                                if (!isBusy) onLoginWithLichess()
                            }
                            .background(sysBlue, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Reconnect Lichess",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    color = sysRed,
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        if (!isBusy) onLoginWithLichess()
                    }
                    .background(sysBlue, RoundedCornerShape(14.dp))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isBusy) "Opening Browser..." else "Login with Lichess",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

@Composable
private fun ModeStatsSummaryRow(
    label: String,
    stats: LocalProfileManager.ModeStats,
    fontFamily: FontFamily
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(iosGroupedCardBg(), RoundedCornerShape(12.dp))
            .border(1.dp, iosHairlineBorder(), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = uiPrimaryText(),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily
        )
        Text(
            text = "${stats.wins}W / ${stats.losses}L / ${stats.draws}D",
            color = iosGrayText(),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily
        )
    }
}

@Composable
fun AccountAuthLiquidGlassSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    localProfile: LocalProfileManager.ProfileSnapshot,
    isLichessLinked: Boolean,
    lichessAccount: TokenVault.LichessAccountSummary?,
    isMissingChallengeScope: Boolean = false,
    lichessStatusMessage: String?,
    isBusy: Boolean,
    onSaveDisplayNameAndColor: (String, Int, String) -> Unit,
    onLoginWithLichess: () -> Unit,
    onRefreshLichessAccount: () -> Unit,
    onDisconnectLichess: () -> Unit,
    onDismiss: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = iosGrayText()
    val sysBlue = iosBlue()
    val sysGreen = iosGreen()
    val useInvertedGlass = !LocalLowProcessorAmoledMode.current
    var nameInput by remember(localProfile.displayName) { mutableStateOf(localProfile.displayName) }
    var colorArgb by remember(localProfile.accentColorArgb) { mutableIntStateOf(localProfile.accentColorArgb) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .blockBackgroundTouches()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    cornerRadius = 28.dp,
                    tintColor = sysBlue,
                    surfaceAlpha = 0.22f,
                    blurRadius = 28.dp,
                    refractionHeight = 14.dp,
                    refractionAmount = 28.dp,
                    isDarkModal = true
                )
                .background(iosSheetBg(), RoundedCornerShape(28.dp))
                .border(1.dp, iosHairlineBorder(), RoundedCornerShape(28.dp))
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LocalProfileAvatarCircle(
                        initials = LocalProfileManager.computeInitials(nameInput),
                        accentColorArgb = colorArgb,
                        size = 42.dp,
                        fontFamily = fontFamily
                    )
                    Column {
                        Text(
                            text = "Profile & Lichess",
                            color = primaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Text(
                            text = "${localProfile.totalGames()} local & online games",
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontFamily = fontFamily
                        )
                    }
                }
                LiquidGlassSymbolCircleButton(
                    backdrop = backdrop,
                    symbolName = AppleSymbolView.SYM_CLOSE,
                    tintColor = if (isNothingLightTheme()) Color(0xFF111114) else Color.White,
                    size = 34.dp,
                    onClick = {
                        settingsManager.playClickSound()
                        onDismiss()
                    }
                )
            }

            // Local display name quick edit
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(iosGroupedCardBg(), RoundedCornerShape(14.dp))
                    .border(1.dp, iosHairlineBorder(), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                BasicTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 24) nameInput = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = primaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily
                    ),
                    cursorBrush = SolidColor(primaryText),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LocalProfileManager.ACCENT_PALETTE.forEach { argb ->
                    val selected = colorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 14.dp) {
                                settingsManager.playClickSound()
                                colorArgb = argb
                            }
                            .background(Color(argb), CircleShape)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                                shape = CircleShape
                            )
                    )
                }
            }

            if (!savedMsg.isNullOrBlank()) {
                Text(
                    text = savedMsg!!,
                    color = sysGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        settingsManager.playClickSound()
                        val clean = LocalProfileManager.sanitizeDisplayName(nameInput)
                        nameInput = clean
                        onSaveDisplayNameAndColor(clean, colorArgb, localProfile.preferredBoardMode)
                        savedMsg = "Local profile updated"
                    }
                    .background(sysBlue, RoundedCornerShape(14.dp))
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Save Display Name & Accent",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }

            LichessConnectionCard(
                backdrop = backdrop,
                cardRadius = 18.dp,
                accentColor = accentColor,
                fontFamily = fontFamily,
                isLichessLinked = isLichessLinked,
                lichessAccount = lichessAccount,
                isMissingChallengeScope = isMissingChallengeScope,
                statusMessage = lichessStatusMessage,
                isBusy = isBusy,
                onLoginWithLichess = onLoginWithLichess,
                onRefreshProfile = onRefreshLichessAccount,
                onDisconnect = onDisconnectLichess
            )
        }
        }
    }
}

fun buildLichessRatingSummary(summary: TokenVault.LichessAccountSummary): String {
    val rapid = if (summary.rapidRating > 0) "Rapid ${summary.rapidRating}" else "Rapid Unrated"
    val classical = if (summary.classicalRating > 0) "Classical ${summary.classicalRating}" else "Classical Unrated"
    return "$rapid  •  $classical"
}
