package com.example.chessera

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

data class ProfileBannerThemeSpec(
    val id: Int,
    val label: String,
    val startColor: Color,
    val midColor: Color,
    val endColor: Color,
    val glowColor: Color,
    val checkerColor: Color,
    val dotAccent: Boolean = false
)

val PROFILE_BANNER_THEMES: List<ProfileBannerThemeSpec> = listOf(
    ProfileBannerThemeSpec(
        id = 0,
        label = "Walnut",
        startColor = Color(0xFF5D2F18),
        midColor = Color(0xFF33180C),
        endColor = Color(0xFF7B4323),
        glowColor = Color(0xFFF3BA6B),
        checkerColor = Color(0xFFF5DFBA)
    ),
    ProfileBannerThemeSpec(
        id = 1,
        label = "Emerald",
        startColor = Color(0xFF15452A),
        midColor = Color(0xFF0C2617),
        endColor = Color(0xFF287148),
        glowColor = Color(0xFF5EE896),
        checkerColor = Color(0xFFEAF3D4)
    ),
    ProfileBannerThemeSpec(
        id = 2,
        label = "Midnight",
        startColor = Color(0xFF192236),
        midColor = Color(0xFF0E131F),
        endColor = Color(0xFF2B3D60),
        glowColor = Color(0xFF64D2FF),
        checkerColor = Color(0xFFD6E3F8)
    ),
    ProfileBannerThemeSpec(
        id = 3,
        label = "Crimson",
        startColor = Color(0xFF631521),
        midColor = Color(0xFF2C090F),
        endColor = Color(0xFF962033),
        glowColor = Color(0xFFFF6B7A),
        checkerColor = Color(0xFFFFD6DA)
    ),
    ProfileBannerThemeSpec(
        id = 4,
        label = "Ocean",
        startColor = Color(0xFF163554),
        midColor = Color(0xFF0C1D30),
        endColor = Color(0xFF255B8A),
        glowColor = Color(0xFF4AA8FF),
        checkerColor = Color(0xFFD9EBFA)
    ),
    ProfileBannerThemeSpec(
        id = 5,
        label = "Amber",
        startColor = Color(0xFF634011),
        midColor = Color(0xFF2E1D07),
        endColor = Color(0xFF9C691F),
        glowColor = Color(0xFFFFD166),
        checkerColor = Color(0xFFFFEDC2)
    ),
    ProfileBannerThemeSpec(
        id = 6,
        label = "Marble",
        startColor = Color(0xFF163E38),
        midColor = Color(0xFF0C221F),
        endColor = Color(0xFF25685D),
        glowColor = Color(0xFF5EEAD4),
        checkerColor = Color(0xFFDEF7F2)
    ),
    ProfileBannerThemeSpec(
        id = 7,
        label = "Mono",
        startColor = Color(0xFF1D1D22),
        midColor = Color(0xFF0B0B0E),
        endColor = Color(0xFF2E2E36),
        glowColor = Color(0xFFD71921),
        checkerColor = Color(0xFFE5E5EC),
        dotAccent = true
    )
)

data class ProfileBannerPieceSpec(
    val id: Int,
    val label: String,
    val whiteChar: Char,
    val blackChar: Char
) {
    fun charForColor(isWhite: Boolean): Char = if (isWhite) whiteChar else blackChar
}

val PROFILE_BANNER_PIECES: List<ProfileBannerPieceSpec> = listOf(
    ProfileBannerPieceSpec(0, "King", 'K', 'k'),
    ProfileBannerPieceSpec(1, "Queen", 'Q', 'q'),
    ProfileBannerPieceSpec(2, "Rook", 'R', 'r'),
    ProfileBannerPieceSpec(3, "Bishop", 'B', 'b'),
    ProfileBannerPieceSpec(4, "Knight", 'N', 'n'),
    ProfileBannerPieceSpec(5, "Pawn", 'P', 'p')
)

fun resolveBannerTheme(bgId: Int): ProfileBannerThemeSpec =
    PROFILE_BANNER_THEMES.getOrElse(bgId.coerceIn(0, PROFILE_BANNER_THEMES.lastIndex)) {
        PROFILE_BANNER_THEMES[0]
    }

fun resolveBannerPiece(pieceId: Int): ProfileBannerPieceSpec =
    PROFILE_BANNER_PIECES.getOrElse(pieceId.coerceIn(0, PROFILE_BANNER_PIECES.lastIndex)) {
        PROFILE_BANNER_PIECES[0]
    }

/**
 * Compact specification of a player's customizable Profile Banner / Avatar Icon.
 */
data class ProfileAvatarStyle(
    val bannerBgId: Int = 0,
    val bannerPieceId: Int = 0,
    val bannerPieceWhite: Boolean = true,
    val bannerPieceStyle: Int = 0
)

/**
 * Circular miniature Profile Icon matching the player's customized Profile Banner
 * (chosen background gradient + spotlight glow + crisp vector chess piece in chosen style).
 * Shown in Offline modes (Vs Bot, PvP, Freestyle), Online Multiplayer, and Friends/Profile popups.
 */
@Composable
fun ProfileBannerAvatarIcon(
    avatarStyle: ProfileAvatarStyle,
    size: Dp = 26.dp,
    showOnlineDot: Boolean = false,
    isOnline: Boolean = true,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val theme = resolveBannerTheme(avatarStyle.bannerBgId)
    val pieceChar = resolveBannerPiece(avatarStyle.bannerPieceId).charForColor(avatarStyle.bannerPieceWhite)
    val ringColor = borderColor ?: if (showOnlineDot && isOnline) {
        Color(0xFF30D158).copy(alpha = 0.80f)
    } else {
        Color.White.copy(alpha = 0.36f)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.BottomEnd
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(width = if (size >= 36.dp) 1.5.dp else 1.dp, color = ringColor, shape = CircleShape)
        ) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w * 0.5f, h * 0.5f)
            val radius = this.size.minDimension * 0.5f

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(theme.startColor, theme.midColor, theme.endColor),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                radius = radius,
                center = center
            )

            // Contrast halo so both White and Black pieces read sharply at small icon sizes
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (avatarStyle.bannerPieceWhite) {
                        listOf(theme.glowColor.copy(alpha = 0.38f), Color.Transparent)
                    } else {
                        listOf(Color.White.copy(alpha = 0.52f), Color.White.copy(alpha = 0.16f), Color.Transparent)
                    },
                    center = center,
                    radius = radius * 0.92f
                ),
                radius = radius * 0.92f,
                center = center
            )

            val pieceSize = this.size.minDimension * 0.78f
            ChessPieceVectorRenderer.drawPiece(
                drawContext.canvas.nativeCanvas,
                pieceChar,
                center.x - pieceSize * 0.5f,
                center.y - pieceSize * 0.51f,
                pieceSize,
                avatarStyle.bannerPieceStyle,
                0f,
                false
            )
        }

        if (showOnlineDot) {
            val dotSize = (size * 0.28f).coerceIn(6.5.dp, 12.dp)
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .background(
                        if (isOnline) Color(0xFF30D158) else Color(0xFF8E8E93),
                        CircleShape
                    )
                    .border(1.dp, Color.Black, CircleShape)
            )
        }
    }
}

/**
 * Full-bleed customizable Profile Banner artwork featuring the player's chosen background theme,
 * decorative chess motif, and crisp vector chess piece in any of the 9 piece styles.
 */
@Composable
fun ProfileBannerArtwork(
    bannerBgId: Int,
    bannerPieceId: Int,
    bannerPieceWhite: Boolean,
    bannerPieceStyle: Int,
    fontFamily: FontFamily,
    badgePillText: String? = null,
    showEditButton: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    bannerHeight: Dp = 136.dp,
    cornerShape: RoundedCornerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    modifier: Modifier = Modifier
) {
    val theme = resolveBannerTheme(bannerBgId)
    val pieceSpec = resolveBannerPiece(bannerPieceId)
    val pieceChar = pieceSpec.charForColor(bannerPieceWhite)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bannerHeight)
            .clip(cornerShape)
            .then(
                if (onEditClick != null) {
                    Modifier.liquidBouncyClick(pressedScale = 0.985f, highlightCornerRadius = 24.dp) {
                        onEditClick()
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Diagonal gradient backdrop
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(theme.startColor, theme.midColor, theme.endColor),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                size = size
            )

            // 2. Subtle decorative chessboard checker grid fading toward center
            val sq = (h / 4.2f).coerceAtLeast(18f)
            val cols = (w / sq).toInt() + 2
            val rows = (h / sq).toInt() + 2
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if ((r + c) % 2 == 0) {
                        val cx = (c + 0.5f) * sq
                        val edgeFactor = (kotlin.math.abs(cx - w * 0.5f) / (w * 0.5f)).coerceIn(0f, 1f)
                        val alpha = 0.035f + edgeFactor * 0.065f
                        drawRect(
                            color = theme.checkerColor.copy(alpha = alpha),
                            topLeft = Offset(c * sq, r * sq),
                            size = Size(sq, sq)
                        )
                    }
                }
            }

            // Optional Nothing-inspired subtle corner dot matrix on Mono theme
            if (theme.dotAccent) {
                val dotGap = sq * 0.55f
                var y = dotGap * 0.6f
                while (y < h) {
                    var x = dotGap * 0.6f
                    while (x < w) {
                        val isCornerDot = (x < w * 0.28f || x > w * 0.72f)
                        if (isCornerDot) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.10f),
                                radius = 1.6f,
                                center = Offset(x, y)
                            )
                        }
                        x += dotGap
                    }
                    y += dotGap
                }
            }

            // 3. Soft center spotlight behind featured chess piece (higher luminance behind Black pieces)
            val center = Offset(w * 0.5f, h * 0.54f)
            val spotlightRadius = h * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (bannerPieceWhite) {
                        listOf(
                            theme.glowColor.copy(alpha = 0.36f),
                            theme.glowColor.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.42f),
                            theme.glowColor.copy(alpha = 0.24f),
                            Color.Transparent
                        )
                    },
                    center = center,
                    radius = spotlightRadius
                ),
                radius = spotlightRadius,
                center = center
            )

            // 4. Crisp frosted medallion ring anchoring the featured chess piece
            val ringRadius = h * 0.36f
            drawCircle(
                color = if (bannerPieceWhite) {
                    Color.Black.copy(alpha = 0.20f)
                } else {
                    Color.White.copy(alpha = 0.26f)
                },
                radius = ringRadius,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.24f),
                radius = ringRadius,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f)
            )

            // 5. Featured vector chess piece drawn with the exact gameplay renderer
            val pieceSize = h * 0.62f
            ChessPieceVectorRenderer.drawPiece(
                drawContext.canvas.nativeCanvas,
                pieceChar,
                center.x - pieceSize * 0.5f,
                center.y - pieceSize * 0.52f,
                pieceSize,
                bannerPieceStyle,
                0.28f,
                false
            )

            // 6. Soft bottom edge vignette so the banner transitions seamlessly into the card body
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)),
                    startY = h * 0.68f,
                    endY = h
                ),
                topLeft = Offset(0f, h * 0.68f),
                size = Size(w, h * 0.32f)
            )
        }

        // Top-left compact badge pill (e.g., ELO or Piece Style summary)
        if (!badgePillText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.38f), RoundedCornerShape(50.dp))
                    .border(0.9.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgePillText,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Top-right quick customize button
        if (showEditButton && onEditClick != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                        onEditClick()
                    }
                    .background(Color.Black.copy(alpha = 0.44f), RoundedCornerShape(50.dp))
                    .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Edit Banner",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Simple, one-screen Profile Banner customizer modal:
 * Live preview + Background swatches + Piece picker (White/Black) + 9 Piece Styles.
 * Every tap saves immediately.
 */
@Composable
fun ProfileBannerCustomizerSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    bannerBgId: Int,
    bannerPieceId: Int,
    bannerPieceWhite: Boolean,
    bannerPieceStyle: Int,
    onBannerBgChanged: (Int) -> Unit,
    onBannerPieceChanged: (Int) -> Unit,
    onBannerPieceWhiteChanged: (Boolean) -> Unit,
    onBannerPieceStyleChanged: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = isNothingMinimal && LocalNothingLightMode.current
    val useInvertedGlass = !isNothingMinimal
    val sheetScroll = rememberScrollState()
    val selectedBorderColor = if (isNothingMinimal) {
        if (isNothingLight) Color(0xFF111114) else Color(0xFFD71921)
    } else {
        Color(0xFF4AA8FF)
    }
    val activePieceSpec = resolveBannerPiece(bannerPieceId)
    val activePieceChar = activePieceSpec.charForColor(bannerPieceWhite)
    val activeTheme = resolveBannerTheme(bannerBgId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.46f))
            .blockBackgroundTouches()
            .padding(
                horizontal = if (isLandscape) 86.dp else 18.dp,
                vertical = if (isLandscape) 14.dp else 30.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            val primaryText = uiPrimaryText()
            val secondaryText = uiSecondaryText()
            val cardSurface = when {
                isNothingLight -> Color(0xFFF3F3F7)
                isNothingMinimal -> Color(0xFF151519)
                else -> Color.White.copy(alpha = 0.08f)
            }
            val tileBorderUnselected = when {
                isNothingLight -> Color(0xFFD6D6E0)
                isNothingMinimal -> Color(0xFF2B2B32)
                else -> Color.White.copy(alpha = 0.14f)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = accentColor,
                        blurRadius = 18.dp,
                        refractionHeight = 14.dp,
                        refractionAmount = 26.dp,
                        isDarkModal = true
                    )
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CUSTOMIZE",
                            color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Profile Banner",
                            color = primaryText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_CLOSE,
                        tintColor = accentColor,
                        size = 36.dp,
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Banner Preview (pinned above scroll so every tap is visible right away!)
                ProfileBannerArtwork(
                    bannerBgId = bannerBgId,
                    bannerPieceId = bannerPieceId,
                    bannerPieceWhite = bannerPieceWhite,
                    bannerPieceStyle = bannerPieceStyle,
                    fontFamily = fontFamily,
                    badgePillText = "${activeTheme.label} • ${activePieceSpec.label}",
                    showEditButton = false,
                    bannerHeight = 114.dp,
                    cornerShape = RoundedCornerShape(18.dp),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(18.dp)
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(sheetScroll)
                ) {
                    // ---------------------------------------------------------
                    // 1. BANNER BACKGROUND (4x2 visual swatches)
                    // ---------------------------------------------------------
                    Text(
                        text = "BANNER BACKGROUND",
                        color = secondaryText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.1.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val bgRows = listOf(
                        PROFILE_BANNER_THEMES.subList(0, 4),
                        PROFILE_BANNER_THEMES.subList(4, 8)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        bgRows.forEach { rowThemes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowThemes.forEach { bg ->
                                    val isSelected = (bg.id == bannerBgId)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(13.dp))
                                            .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 13.dp) {
                                                settingsManager.playClickSound()
                                                onBannerBgChanged(bg.id)
                                            }
                                            .background(cardSurface)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) selectedBorderColor else tileBorderUnselected,
                                                shape = RoundedCornerShape(13.dp)
                                            )
                                            .padding(5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        ) {
                                            drawRect(
                                                brush = Brush.linearGradient(
                                                    colors = listOf(bg.startColor, bg.midColor, bg.endColor),
                                                    start = Offset.Zero,
                                                    end = Offset(size.width, size.height)
                                                ),
                                                size = size
                                            )
                                            val cell = size.height / 2f
                                            drawRect(
                                                color = bg.checkerColor.copy(alpha = 0.18f),
                                                topLeft = Offset(0f, 0f),
                                                size = Size(cell, cell)
                                            )
                                            drawRect(
                                                color = bg.checkerColor.copy(alpha = 0.18f),
                                                topLeft = Offset(cell, cell),
                                                size = Size(cell, cell)
                                            )
                                            drawCircle(
                                                color = bg.glowColor.copy(alpha = 0.65f),
                                                radius = size.height * 0.22f,
                                                center = Offset(size.width * 0.78f, size.height * 0.5f)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = bg.label,
                                            color = if (isSelected) primaryText else secondaryText,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFamily = fontFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // ---------------------------------------------------------
                    // 2. PIECE ON BANNER (6 pieces + White / Black toggle)
                    // ---------------------------------------------------------
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PIECE ON BANNER",
                            color = secondaryText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 1.1.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(true to "White", false to "Black").forEach { (isWhiteOpt, label) ->
                                val active = (bannerPieceWhite == isWhiteOpt)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50.dp))
                                        .liquidBouncyClick(pressedScale = 0.92f, highlightCornerRadius = 50.dp) {
                                            settingsManager.playClickSound()
                                            onBannerPieceWhiteChanged(isWhiteOpt)
                                        }
                                        .background(
                                            if (active) selectedBorderColor.copy(alpha = 0.22f)
                                            else cardSurface
                                        )
                                        .border(
                                            width = if (active) 1.4.dp else 1.dp,
                                            color = if (active) selectedBorderColor else tileBorderUnselected,
                                            shape = RoundedCornerShape(50.dp)
                                        )
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(
                                                if (isWhiteOpt) Color(0xFFFDFBF5) else Color(0xFF18181D),
                                                CircleShape
                                            )
                                            .border(
                                                0.9.dp,
                                                if (isWhiteOpt) Color(0xFF44444C) else Color(0xFFD0D0D8),
                                                CircleShape
                                            )
                                    )
                                    Text(
                                        text = label,
                                        color = if (active) primaryText else secondaryText,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontFamily = fontFamily,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val pieceRows = listOf(
                        PROFILE_BANNER_PIECES.subList(0, 3),
                        PROFILE_BANNER_PIECES.subList(3, 6)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pieceRows.forEach { rowPieces ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPieces.forEach { piece ->
                                    val isSelected = (piece.id == bannerPieceId)
                                    val pChar = piece.charForColor(bannerPieceWhite)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 14.dp) {
                                                settingsManager.playClickSound()
                                                onBannerPieceChanged(piece.id)
                                            }
                                            .background(
                                                if (bannerPieceWhite) cardSurface
                                                else Color.White.copy(alpha = if (isNothingLight) 0.72f else 0.18f)
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) selectedBorderColor else tileBorderUnselected,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Canvas(modifier = Modifier.size(34.dp)) {
                                            ChessPieceVectorRenderer.drawPiece(
                                                drawContext.canvas.nativeCanvas,
                                                pChar,
                                                0f,
                                                0f,
                                                size.minDimension,
                                                bannerPieceStyle,
                                                0f,
                                                false
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = piece.label,
                                            color = if (isSelected) primaryText else secondaryText,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFamily = fontFamily,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // ---------------------------------------------------------
                    // 3. PIECE STYLE ON BANNER (all 9 vector styles in 3x3 grid)
                    // ---------------------------------------------------------
                    Text(
                        text = "PIECE STYLE",
                        color = secondaryText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        letterSpacing = 1.1.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val styleRows = listOf(
                        listOf(0, 1, 2),
                        listOf(3, 4, 5),
                        listOf(6, 7, 8)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        styleRows.forEach { rowStyles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowStyles.forEach { styleIdx ->
                                    val isSelected = (styleIdx == bannerPieceStyle)
                                    val styleName = ChessPieceVectorRenderer.getPieceStyleName(styleIdx)
                                    val styleSub = ChessPieceVectorRenderer.getPieceStyleSubtitle(styleIdx)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 14.dp) {
                                                settingsManager.playClickSound()
                                                onBannerPieceStyleChanged(styleIdx)
                                            }
                                            .background(cardSurface)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) selectedBorderColor else tileBorderUnselected,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .padding(vertical = 8.dp, horizontal = 5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(activeTheme.startColor, activeTheme.endColor)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Canvas(modifier = Modifier.size(34.dp)) {
                                                if (!bannerPieceWhite) {
                                                    drawCircle(
                                                        color = Color.White.copy(alpha = 0.28f),
                                                        radius = size.minDimension * 0.48f
                                                    )
                                                }
                                                ChessPieceVectorRenderer.drawPiece(
                                                    drawContext.canvas.nativeCanvas,
                                                    activePieceChar,
                                                    0f,
                                                    0f,
                                                    size.minDimension,
                                                    styleIdx,
                                                    0f,
                                                    false
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = styleName,
                                            color = primaryText,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            fontFamily = fontFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = styleSub,
                                            color = secondaryText,
                                            fontSize = 9.sp,
                                            fontFamily = fontFamily,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Done button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                            settingsManager.playClickSound()
                            onDismiss()
                        }
                        .background(
                            if (isNothingMinimal) {
                                if (isNothingLight) Color(0xFF111114) else Color(0xFFD71921)
                            } else {
                                Color(0xFF0A84FF)
                            }
                        )
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Done",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
