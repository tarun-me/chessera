package com.example.chessera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

/**
 * Live 8x4 chess board preview card rendered with the exact same `ChessPieceVectorRenderer`
 * used during gameplay. Updates instantaneously whenever Board Style, Piece Style, or
 * Nothing Dark/Light mode changes.
 */
@Composable
fun LiveBoardStylePreviewCard(
    boardStyle: Int,
    pieceStyle: Int,
    lowProcessorAmoledMode: Boolean,
    nothingLightMode: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val boardLabel = if (lowProcessorAmoledMode) {
        if (nothingLightMode) "Nothing Light" else "Nothing Dark"
    } else {
        ChessPieceVectorRenderer.getBoardStyleName(boardStyle)
    }
    val pieceLabel = ChessPieceVectorRenderer.getPieceStyleName(pieceStyle)
    val pieceSub = ChessPieceVectorRenderer.getPieceStyleSubtitle(pieceStyle)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = if (lowProcessorAmoledMode) {
                    if (nothingLightMode) Color(0xFFF6F6F9) else Color(0xFF141417)
                } else {
                    Color.Black.copy(alpha = 0.22f)
                },
                shape = RoundedCornerShape(18.dp)
            )
            .border(
                width = 1.dp,
                color = if (lowProcessorAmoledMode) {
                    if (nothingLightMode) Color(0xFFDCDCE4) else Color(0xFF28282E)
                } else {
                    Color.White.copy(alpha = 0.16f)
                },
                shape = RoundedCornerShape(18.dp)
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE BOARD PREVIEW",
                color = secondaryText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                letterSpacing = 1.1.sp
            )
            Box(
                modifier = Modifier
                    .background(
                        color = accentColor.copy(alpha = if (lowProcessorAmoledMode && nothingLightMode) 0.14f else 0.22f),
                        shape = RoundedCornerShape(50.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(50.dp)
                    )
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "$boardLabel • $pieceLabel ($pieceSub)",
                    color = primaryText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.94f)
                .clip(RoundedCornerShape(12.dp))
        ) {
            ChessPieceVectorRenderer.drawLiveBoardPreview(
                drawContext.canvas.nativeCanvas,
                size.width,
                size.height,
                boardStyle,
                pieceStyle,
                lowProcessorAmoledMode,
                nothingLightMode
            )
        }
    }
}

/**
 * 4x2 visual swatch grid of all 8 board finishes (Walnut, Rosewood, Ebony, Tournament Green,
 * Lichess Brown, Ocean Blue, Emerald Marble, Midnight Slate).
 */
@Composable
fun BoardStyleSwatchPicker(
    selectedBoardStyle: Int,
    accentColor: Color,
    fontFamily: FontFamily,
    onSelectBoardStyle: (Int) -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = isNothingMinimal && LocalNothingLightMode.current

    val rows = listOf(
        listOf(0, 1, 2, 3),
        listOf(4, 5, 6, 7)
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { rowIndices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowIndices.forEach { idx ->
                    val isSelected = (idx == selectedBoardStyle)
                    val palette = ChessPieceVectorRenderer.getBoardPalette(idx)
                    val frameColor = Color(palette[0])
                    val lightSq = Color(palette[4])
                    val darkSq = Color(palette[6])
                    val name = ChessPieceVectorRenderer.getBoardStyleName(idx)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 14.dp) {
                                onSelectBoardStyle(idx)
                            }
                            .background(
                                color = if (isSelected) {
                                    accentColor.copy(alpha = if (isNothingLight) 0.16f else 0.24f)
                                } else {
                                    if (isNothingLight) Color(0xFFF2F2F6) else Color.White.copy(alpha = 0.08f)
                                },
                                shape = RoundedCornerShape(14.dp)
                            )
                            .border(
                                width = if (isSelected) 1.6.dp else 1.dp,
                                color = if (isSelected) {
                                    accentColor
                                } else {
                                    if (isNothingLight) Color(0xFFD8D8E0) else Color.White.copy(alpha = 0.14f)
                                },
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Crisp 2x2 board swatch with real frame rim
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.25f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(2.dp, frameColor, RoundedCornerShape(8.dp))
                        ) {
                            val halfW = size.width / 2f
                            val halfH = size.height / 2f
                            drawRect(lightSq, topLeft = Offset(0f, 0f), size = Size(halfW, halfH))
                            drawRect(darkSq, topLeft = Offset(halfW, 0f), size = Size(halfW, halfH))
                            drawRect(darkSq, topLeft = Offset(0f, halfH), size = Size(halfW, halfH))
                            drawRect(lightSq, topLeft = Offset(halfW, halfH), size = Size(halfW, halfH))
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = name,
                            color = if (isSelected) primaryText else secondaryText,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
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
}

/**
 * 3x3 visual piece showcase picker featuring all 9 chess piece designs (Chess.com Neo,
 * Lichess CBurnett, Classic Merida, 3D Wood, Chess Prince Royal Gold, Alpha, Crystal Glass,
 * Minimal Mono, and Chessera Wood Disc). Each card previews live White Knight + Black King pieces.
 */
@Composable
fun PieceStyleShowcasePicker(
    selectedPieceStyle: Int,
    boardStyle: Int,
    lowProcessorAmoledMode: Boolean,
    nothingLightMode: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    onSelectPieceStyle: (Int) -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val isNothingLight = lowProcessorAmoledMode && nothingLightMode

    val palette = ChessPieceVectorRenderer.getBoardPalette(boardStyle)
    val lightSq = if (lowProcessorAmoledMode) {
        Color(if (nothingLightMode) 0xFFF0F0F4 else 0xFF2A2A2F)
    } else {
        Color(palette[4])
    }
    val darkSq = if (lowProcessorAmoledMode) {
        Color(if (nothingLightMode) 0xFFC5C5CE else 0xFF141417)
    } else {
        Color(palette[6])
    }

    val rows = listOf(
        listOf(0, 1, 2),
        listOf(3, 4, 5),
        listOf(6, 7, 8)
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { rowIndices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowIndices.forEach { styleIdx ->
                    val isSelected = (styleIdx == selectedPieceStyle)
                    val title = ChessPieceVectorRenderer.getPieceStyleName(styleIdx)
                    val subtitle = ChessPieceVectorRenderer.getPieceStyleSubtitle(styleIdx)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 15.dp) {
                                onSelectPieceStyle(styleIdx)
                            }
                            .background(
                                color = if (isSelected) {
                                    accentColor.copy(alpha = if (isNothingLight) 0.16f else 0.24f)
                                } else {
                                    if (isNothingLight) Color(0xFFF2F2F6) else Color.White.copy(alpha = 0.08f)
                                },
                                shape = RoundedCornerShape(15.dp)
                            )
                            .border(
                                width = if (isSelected) 1.6.dp else 1.dp,
                                color = if (isSelected) {
                                    accentColor
                                } else {
                                    if (isNothingLight) Color(0xFFD8D8E0) else Color.White.copy(alpha = 0.14f)
                                },
                                shape = RoundedCornerShape(15.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Miniature 2-square live preview: White Knight on dark square + Black King on light square
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(9.dp))
                        ) {
                            val halfW = size.width / 2f
                            drawRect(darkSq, topLeft = Offset(0f, 0f), size = Size(halfW, size.height))
                            drawRect(lightSq, topLeft = Offset(halfW, 0f), size = Size(halfW, size.height))

                            val pieceSize = minOf(halfW, size.height) * 0.94f
                            val yOff = (size.height - pieceSize) / 2f
                            val leftX = (halfW - pieceSize) / 2f
                            val rightX = halfW + (halfW - pieceSize) / 2f

                            val native = drawContext.canvas.nativeCanvas
                            ChessPieceVectorRenderer.drawPiece(native, 'N', leftX, yOff, pieceSize, styleIdx, 0f, false)
                            ChessPieceVectorRenderer.drawPiece(native, 'k', rightX, yOff, pieceSize, styleIdx, 0f, false)
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = title,
                            color = primaryText,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = subtitle,
                            color = if (isSelected) accentColor else secondaryText,
                            fontSize = 9.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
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
}

/**
 * Snapshot of taken (captured) pieces for both sides plus net material advantage,
 * shown live during 2D, 3D, PvP, Vs Bot, Online Multiplayer, and Post-Game Review.
 */
data class CapturedPiecesSnapshot(
    val takenByWhite: List<Char>, // Black pieces (lowercase) captured by White
    val takenByBlack: List<Char>, // White pieces (uppercase) captured by Black
    val whiteAdvantage: Int       // > 0 means White ahead, < 0 means Black ahead
)

private fun pieceSortRank(piece: Char): Int = when (piece.lowercaseChar()) {
    'q' -> 0
    'r' -> 1
    'b' -> 2
    'n' -> 3
    'p' -> 4
    else -> 5
}

/**
 * Computes sorted taken pieces and material advantage without modifying `chessGame.java`.
 * Supports live play, resumed auto-saved matches (fallback diff against standard start counts),
 * and historical move-by-move review scrubbing.
 */
fun computeCapturedPiecesSnapshot(
    game: chessGame,
    isInHistoricalReview: Boolean,
    isViewingStartOfGame: Boolean,
    reviewRecords: List<chessGame.MoveAnalysisRecord>,
    currentReviewPlyIndex: Int
): CapturedPiecesSnapshot {
    if (isInHistoricalReview) {
        if (isViewingStartOfGame) {
            return CapturedPiecesSnapshot(emptyList(), emptyList(), 0)
        }
        val rec = reviewRecords.getOrNull(currentReviewPlyIndex)
        if (rec != null && !rec.afterStateSerialized.isNullOrEmpty()) {
            val snapGame = chessGame()
            if (snapGame.deserializeState(rec.afterStateSerialized)) {
                return computeMissingFromStandardBoard(snapGame)
            }
        }
    }

    val liveTakenByWhite = game.blackCaptured.sortedBy { pieceSortRank(it) }
    val liveTakenByBlack = game.whiteCaptured.sortedBy { pieceSortRank(it) }
    val adv = game.materialAdvantage

    if (liveTakenByWhite.isNotEmpty() || liveTakenByBlack.isNotEmpty() || game.isFreestyleMode) {
        return CapturedPiecesSnapshot(
            takenByWhite = liveTakenByWhite,
            takenByBlack = liveTakenByBlack,
            whiteAdvantage = adv
        )
    }

    // Fallback for resumed auto-saved games where deserializeState resets the capture lists
    return computeMissingFromStandardBoard(game)
}

private fun computeMissingFromStandardBoard(boardGame: chessGame): CapturedPiecesSnapshot {
    val startWhite = intArrayOf(1, 2, 2, 2, 8) // Q, R, B, N, P
    val startBlack = intArrayOf(1, 2, 2, 2, 8)
    val onBoardWhite = IntArray(5)
    val onBoardBlack = IntArray(5)

    for (r in 0..7) {
        for (c in 0..7) {
            val p = boardGame.getPieceAt(r, c)
            if (p == '.') continue
            val idx = pieceSortRank(p)
            if (idx in 0..4) {
                if (p.isUpperCase()) onBoardWhite[idx]++ else onBoardBlack[idx]++
            }
        }
    }

    val whiteChars = charArrayOf('Q', 'R', 'B', 'N', 'P')
    val blackChars = charArrayOf('q', 'r', 'b', 'n', 'p')
    val takenByWhite = mutableListOf<Char>()
    val takenByBlack = mutableListOf<Char>()

    for (i in 0..4) {
        val missingBlack = (startBlack[i] - onBoardBlack[i]).coerceAtLeast(0)
        repeat(missingBlack) { takenByWhite.add(blackChars[i]) }
        val missingWhite = (startWhite[i] - onBoardWhite[i]).coerceAtLeast(0)
        repeat(missingWhite) { takenByBlack.add(whiteChars[i]) }
    }

    return CapturedPiecesSnapshot(
        takenByWhite = takenByWhite,
        takenByBlack = takenByBlack,
        whiteAdvantage = boardGame.materialAdvantage
    )
}

/**
 * Sleek Liquid Glass / Nothing Minimal captured-pieces HUD pill rendered in BOTH 2D and 3D gameplay.
 * Draws each taken piece using `ChessPieceVectorRenderer` matching the player's selected piece style,
 * with tight Chess.com-style grouping for duplicate pieces and a live material advantage (+N) chip.
 */
@Composable
fun CapturedPiecesStripPill(
    backdrop: Backdrop,
    sideLabel: String,
    isWhiteSideOwner: Boolean,
    capturedPieces: List<Char>,
    materialAhead: Int,
    pieceStyle: Int,
    accentColor: Color,
    fontFamily: FontFamily,
    compactLandscape: Boolean = false,
    showProfileIcon: Boolean = false,
    avatarStyle: ProfileAvatarStyle? = null,
    showOnlineDot: Boolean = false,
    onProfileIconClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = isNothingMinimal && LocalNothingLightMode.current
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()

    val iconSizeDp = if (compactLandscape) 18.dp else 20.dp
    val hasVisualAvatar = avatarStyle != null || showProfileIcon

    Row(
        modifier = modifier
            .then(
                if (onProfileIconClick != null) {
                    Modifier.liquidBouncyClick(pressedScale = 0.95f, highlightCornerRadius = 50.dp) {
                        onProfileIconClick()
                    }
                } else {
                    Modifier
                }
            )
            .ios26LiquidGlass(
                backdrop = backdrop,
                shape = RoundedCornerShape(50.dp),
                cornerRadius = 50.dp,
                tintColor = accentColor,
                surfaceAlpha = if (compactLandscape) 0.20f else 0.14f,
                blurRadius = 12.dp,
                refractionHeight = 8.dp,
                refractionAmount = 14.dp
            )
            .padding(
                horizontal = if (compactLandscape) 9.dp else 11.dp,
                vertical = if (compactLandscape) 4.dp else 5.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (avatarStyle != null) {
            ProfileBannerAvatarIcon(
                avatarStyle = avatarStyle,
                size = if (compactLandscape) 23.dp else 26.dp,
                showOnlineDot = showOnlineDot
            )
        } else if (showProfileIcon) {
            // Fallback Profile Icon Avatar with live green Online indicator dot
            Box(contentAlignment = Alignment.BottomEnd) {
                Box(
                    modifier = Modifier
                        .size(if (compactLandscape) 22.dp else 24.dp)
                        .background(Color(0xFF30D158).copy(alpha = 0.22f), CircleShape)
                        .border(1.dp, Color(0xFF30D158).copy(alpha = 0.70f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidSymbolIcon(
                        symbolName = AppleSymbolView.SYM_PROFILE,
                        size = if (compactLandscape) 14.dp else 15.dp,
                        iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                    )
                }
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(Color(0xFF30D158), CircleShape)
                        .border(1.dp, Color.Black, CircleShape)
                )
            }
        }

        // Side color dot + label
        Box(
            modifier = Modifier
                .size(8.5.dp)
                .background(
                    color = if (isWhiteSideOwner) Color(0xFFFDFBF5) else Color(0xFF1A1A1F),
                    shape = CircleShape
                )
                .border(
                    width = 1.dp,
                    color = if (isWhiteSideOwner) Color(0xFF3A3A40) else Color(0xFFD0D0D8),
                    shape = CircleShape
                )
        )

        Text(
            text = sideLabel,
            color = if (hasVisualAvatar) primaryText else secondaryText,
            fontSize = if (compactLandscape) 10.5.sp else 11.5.sp,
            fontWeight = if (hasVisualAvatar) FontWeight.Bold else FontWeight.SemiBold,
            fontFamily = fontFamily,
            maxLines = 1,
            softWrap = false
        )

        if (capturedPieces.isEmpty()) {
            Text(
                text = "—",
                color = secondaryText.copy(alpha = 0.55f),
                fontSize = 11.sp,
                fontFamily = fontFamily
            )
        } else {
            // Compute tight Chess.com-style horizontal layout (same piece types overlap tightly)
            val stepOffsets = buildList {
                var xUnits = 0f
                for (i in capturedPieces.indices) {
                    if (i > 0) {
                        val sameType = capturedPieces[i].lowercaseChar() == capturedPieces[i - 1].lowercaseChar()
                        xUnits += if (sameType) 0.46f else 0.80f
                    }
                    add(xUnits)
                }
            }
            val totalWidthUnits = (stepOffsets.lastOrNull() ?: 0f) + 1.0f
            val canvasWidthDp = (iconSizeDp * totalWidthUnits).coerceAtMost(if (compactLandscape) 140.dp else 210.dp)
            val hasBlackPieces = capturedPieces.any { it.isLowerCase() }
            val pieceTrayBg = when {
                isNothingLight -> Color.Black.copy(alpha = 0.06f)
                hasBlackPieces -> Color.White.copy(alpha = 0.24f)
                else -> Color.White.copy(alpha = 0.08f)
            }

            Box(
                modifier = Modifier
                    .background(pieceTrayBg, RoundedCornerShape(50.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .width(canvasWidthDp)
                        .height(iconSizeDp)
                ) {
                    val piecePx = size.height
                    val rawFullWidth = totalWidthUnits * piecePx
                    val compressScale = if (rawFullWidth > size.width && rawFullWidth > 0f) {
                        (size.width - piecePx) / (rawFullWidth - piecePx).coerceAtLeast(1f)
                    } else {
                        1f
                    }
                    val native = drawContext.canvas.nativeCanvas
                    for (i in capturedPieces.indices) {
                        val x = (stepOffsets[i] * piecePx * compressScale).coerceIn(0f, (size.width - piecePx).coerceAtLeast(0f))
                        ChessPieceVectorRenderer.drawPiece(
                            native,
                            capturedPieces[i],
                            x,
                            0f,
                            piecePx,
                            pieceStyle,
                            0f,
                            false
                        )
                    }
                }
            }
        }

        if (materialAhead > 0) {
            Box(
                modifier = Modifier
                    .background(
                        color = Color(0xFF30D158).copy(alpha = if (isNothingLight) 0.16f else 0.24f),
                        shape = RoundedCornerShape(50.dp)
                    )
                    .border(
                        width = 0.8.dp,
                        color = Color(0xFF30D158).copy(alpha = 0.55f),
                        shape = RoundedCornerShape(50.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = "+$materialAhead",
                    color = if (isNothingLight) Color(0xFF127A30) else Color(0xFF8EF0A4),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1
                )
            }
        }
    }
}

