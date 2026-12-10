package com.example.chessera

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

const val CHESSERA_DEVELOPER_HANDLE = "tarun-me"
const val CHESSERA_DEVELOPER_GITHUB_URL = "https://github.com/tarun-me"
const val CHESSERA_REPO_GITHUB_URL = "https://github.com/tarun-me/chessera"

/**
 * Safely opens strictly validated HTTPS external links in the user's browser.
 */
fun openSafeExternalHttpsUrl(context: Context, url: String) {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://")) return
    val parsed = Uri.parse(trimmed)
    if (parsed.scheme != "https" || parsed.host.isNullOrBlank()) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser app found to open link", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Reads the installed app versionName & versionCode from PackageManager so UI version labels
 * always match `app/build.gradle.kts`.
 */
fun resolveAppVersionInfo(context: Context): Pair<String, Long> {
    return try {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        val vName = pkgInfo.versionName?.takeIf { it.isNotBlank() } ?: "2.7"
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        vName to vCode
    } catch (_: Exception) {
        "2.7" to 4L
    }
}

/**
 * Customizable Chessera App Logo squircle/emblem built from the exact same visual elements
 * as `ProfileBannerArtwork` (8 diagonal gradient themes, subtle chessboard grid, Nothing dot accent,
 * radial spotlight halo, frosted medallion ring, and 9 vector chess piece styles).
 */
@Composable
fun ChesseraBrandLogoEmblem(
    logoBgId: Int,
    logoPieceId: Int,
    logoPieceWhite: Boolean,
    logoPieceStyle: Int,
    size: Dp = 72.dp,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val theme = resolveBannerTheme(logoBgId)
    val pieceChar = resolveBannerPiece(logoPieceId).charForColor(logoPieceWhite)
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.liquidBouncyClick(pressedScale = 0.92f, highlightCornerRadius = cornerRadius) {
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .border(
                width = if (size >= 56.dp) 1.4.dp else 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.62f),
                        theme.glowColor.copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.24f)
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w * 0.5f, h * 0.52f)
            val minDim = this.size.minDimension

            // 1. Diagonal gradient backdrop
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(theme.startColor, theme.midColor, theme.endColor),
                    start = Offset.Zero,
                    end = Offset(w, h)
                ),
                size = this.size
            )

            // 2. Subtle decorative chessboard checker grid fading toward center
            val sq = (minDim / 4.0f).coerceAtLeast(6f)
            val cols = (w / sq).toInt() + 1
            val rows = (h / sq).toInt() + 1
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if ((r + c) % 2 == 0) {
                        val cx = (c + 0.5f) * sq
                        val edgeFactor = (abs(cx - w * 0.5f) / (w * 0.5f)).coerceIn(0f, 1f)
                        drawRect(
                            color = theme.checkerColor.copy(alpha = 0.04f + edgeFactor * 0.07f),
                            topLeft = Offset(c * sq, r * sq),
                            size = Size(sq, sq)
                        )
                    }
                }
            }

            if (theme.dotAccent && minDim >= 44f) {
                val dotGap = sq * 0.65f
                var y = dotGap * 0.5f
                while (y < h) {
                    var x = dotGap * 0.5f
                    while (x < w) {
                        if (x < w * 0.26f || x > w * 0.74f) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.12f),
                                radius = 1.3f,
                                center = Offset(x, y)
                            )
                        }
                        x += dotGap
                    }
                    y += dotGap
                }
            }

            // 3. Radial spotlight glow
            val haloRadius = minDim * 0.56f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (logoPieceWhite) {
                        listOf(
                            theme.glowColor.copy(alpha = 0.44f),
                            theme.glowColor.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.50f),
                            theme.glowColor.copy(alpha = 0.24f),
                            Color.Transparent
                        )
                    },
                    center = center,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = center
            )

            // 4. Frosted medallion ring
            val ringRadius = minDim * 0.36f
            drawCircle(
                color = if (logoPieceWhite) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.28f),
                radius = ringRadius,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = (minDim * 0.025f).coerceAtLeast(1.2f))
            )

            // 5. Featured Chess Piece in chosen style
            val pieceSize = minDim * 0.66f
            ChessPieceVectorRenderer.drawPiece(
                drawContext.canvas.nativeCanvas,
                pieceChar,
                center.x - pieceSize * 0.5f,
                center.y - pieceSize * 0.52f,
                pieceSize,
                logoPieceStyle,
                0.24f,
                false
            )

            // 6. Top lens specular gloss
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = h * 0.44f
                ),
                size = Size(w, h * 0.44f),
                cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            )
        }
    }
}

/**
 * Full-screen Opening Splash Animation built from the exact same customizable Banner elements:
 * Diagonal theme backdrop + chessboard checker shimmer + spotlight halo + medallion ring +
 * spring-scaled ChessPieceVectorRenderer emblem + clean typography reveal, then smooth dissolve.
 */
@Composable
fun ChesseraOpeningAnimationOverlay(
    logoBgId: Int,
    logoPieceId: Int,
    logoPieceWhite: Boolean,
    logoPieceStyle: Int,
    fontFamily: FontFamily,
    lowProcessorMode: Boolean,
    nothingLightMode: Boolean,
    reduceAnimations: Boolean,
    onAnimationFinished: () -> Unit
) {
    val theme = resolveBannerTheme(logoBgId)
    val pieceChar = resolveBannerPiece(logoPieceId).charForColor(logoPieceWhite)
    val fastMode = lowProcessorMode || reduceAnimations

    val emblemScale = remember { Animatable(if (fastMode) 0.94f else 0.58f) }
    val emblemAlpha = remember { Animatable(0f) }
    val ringSweep = remember { Animatable(if (fastMode) 1f else 0f) }
    val textSlide = remember { Animatable(if (fastMode) 0f else 18f) }
    val textAlpha = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }
    val overlayExitScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        if (fastMode) {
            emblemAlpha.animateTo(1f, tween(140, easing = LinearOutSlowInEasing))
            textAlpha.animateTo(1f, tween(120, easing = LinearOutSlowInEasing))
            delay(150L)
            overlayAlpha.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
            onAnimationFinished()
        } else {
            val emblemJob = launch {
                emblemAlpha.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
            }
            val springJob = launch {
                emblemScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            val ringJob = launch {
                ringSweep.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            }
            delay(140L)
            val txtA = launch {
                textAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
            }
            val txtY = launch {
                textSlide.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            }
            emblemJob.join()
            ringJob.join()
            txtA.join()
            txtY.join()
            springJob.cancel()
            delay(260L)
            val fadeOut = launch {
                overlayAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            }
            val zoomOut = launch {
                overlayExitScale.animateTo(1.06f, tween(320, easing = FastOutSlowInEasing))
            }
            fadeOut.join()
            zoomOut.join()
            onAnimationFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha.value
                scaleX = overlayExitScale.value
                scaleY = overlayExitScale.value
            }
            .blockBackgroundTouches(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (lowProcessorMode) {
                drawRect(
                    color = if (nothingLightMode) Color(0xFFF2F2F5) else Color.Black,
                    size = size
                )
            } else {
                // 1. Same diagonal gradient backdrop as Profile Banner
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(theme.startColor, theme.midColor, theme.endColor),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    ),
                    size = size
                )

                // 2. Subtle decorative chessboard checker grid fading toward center
                val sq = (size.minDimension / 6.5f).coerceAtLeast(36f)
                val cols = (w / sq).toInt() + 2
                val rows = (h / sq).toInt() + 2
                val gridReveal = ringSweep.value
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        if ((r + c) % 2 == 0) {
                            val cx = (c + 0.5f) * sq
                            val cy = (r + 0.5f) * sq
                            val dx = abs(cx - w * 0.5f) / (w * 0.5f)
                            val dy = abs(cy - h * 0.5f) / (h * 0.5f)
                            val edgeFactor = maxOf(dx, dy).coerceIn(0f, 1f)
                            val alpha = (0.025f + edgeFactor * 0.055f) * gridReveal
                            drawRect(
                                color = theme.checkerColor.copy(alpha = alpha),
                                topLeft = Offset(c * sq, r * sq),
                                size = Size(sq, sq)
                            )
                        }
                    }
                }

                // 3. Expanding radial spotlight behind emblem
                val center = Offset(w * 0.5f, h * 0.45f)
                val spotRadius = size.minDimension * (0.34f + 0.22f * ringSweep.value)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            theme.glowColor.copy(alpha = 0.34f * emblemAlpha.value),
                            theme.glowColor.copy(alpha = 0.10f * emblemAlpha.value),
                            Color.Transparent
                        ),
                        center = center,
                        radius = spotRadius.coerceAtLeast(10f)
                    ),
                    radius = spotRadius,
                    center = center
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            // Animated Banner-Style Medallion & Featured Chess Piece
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .graphicsLayer {
                        scaleX = emblemScale.value
                        scaleY = emblemScale.value
                        alpha = emblemAlpha.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w * 0.5f, h * 0.5f)
                    val outerRadius = size.minDimension * 0.46f

                    // Squircle/medallion plate
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                theme.startColor.copy(alpha = 0.92f),
                                theme.midColor.copy(alpha = 0.95f),
                                theme.endColor.copy(alpha = 0.92f)
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        ),
                        radius = outerRadius,
                        center = center
                    )

                    // Inner contrast halo for crisp White or Black piece legibility
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = if (logoPieceWhite) {
                                listOf(theme.glowColor.copy(alpha = 0.42f), Color.Transparent)
                            } else {
                                listOf(Color.White.copy(alpha = 0.54f), theme.glowColor.copy(alpha = 0.22f), Color.Transparent)
                            },
                            center = center,
                            radius = outerRadius * 0.90f
                        ),
                        radius = outerRadius * 0.90f,
                        center = center
                    )

                    // Animated specular medallion arc sweep
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.78f),
                                theme.glowColor.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.28f)
                            )
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * ringSweep.value,
                        useCenter = false,
                        topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                        size = Size(outerRadius * 2f, outerRadius * 2f),
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )

                    // Featured Chess Piece drawn with exact Banner / Gameplay vector renderer
                    val pieceSize = size.minDimension * 0.62f
                    ChessPieceVectorRenderer.drawPiece(
                        drawContext.canvas.nativeCanvas,
                        pieceChar,
                        center.x - pieceSize * 0.5f,
                        center.y - pieceSize * 0.52f,
                        pieceSize,
                        logoPieceStyle,
                        0.28f,
                        false
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val titleColor = if (lowProcessorMode && nothingLightMode) Color(0xFF111114) else Color.White
            val subColor = if (lowProcessorMode && nothingLightMode) {
                Color(0xFF555560)
            } else {
                Color.White.copy(alpha = 0.78f)
            }

            Text(
                text = if (lowProcessorMode) "CHESSERA" else "Chessera",
                color = titleColor,
                fontSize = if (lowProcessorMode) 28.sp else 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                letterSpacing = if (lowProcessorMode) 2.2.sp else (-0.8).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textSlide.value
                }
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = "Classic 2D & 3D Strategy • FIDE Chess",
                color = subColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = fontFamily,
                letterSpacing = 0.3.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textSlide.value
                }
            )
        }
    }
}

/**
 * Interactive App Logo & Opening Animation Customizer Sheet using the exact same elements
 * as the Profile Banner Customizer (8 Background Themes, White/Black toggle, 6 Pieces, 9 Piece Styles,
 * plus "Sync with Profile Banner" toggle and live "Replay Intro" preview button).
 */
@Composable
fun ChesseraAppLogoCustomizerSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    syncWithBanner: Boolean,
    effectiveBgId: Int,
    effectivePieceId: Int,
    effectivePieceWhite: Boolean,
    effectivePieceStyle: Int,
    onSyncWithBannerChanged: (Boolean) -> Unit,
    onLogoBgChanged: (Int) -> Unit,
    onLogoPieceChanged: (Int) -> Unit,
    onLogoPieceWhiteChanged: (Boolean) -> Unit,
    onLogoPieceStyleChanged: (Int) -> Unit,
    onReplayOpeningAnimation: () -> Unit,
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
    val activeTheme = resolveBannerTheme(effectiveBgId)
    val activePieceSpec = resolveBannerPiece(effectivePieceId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .blockBackgroundTouches()
            .padding(
                horizontal = if (isLandscape) 86.dp else 18.dp,
                vertical = if (isLandscape) 14.dp else 26.dp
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
                else -> Color.White.copy(alpha = 0.16f)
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
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .verticalScroll(sheetScroll)
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Logo & Intro",
                            color = primaryText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Text(
                            text = "${activeTheme.label} • ${if (effectivePieceWhite) "White" else "Black"} ${activePieceSpec.label} • ${SoundAndSettingsManager.getPieceStyleName(effectivePieceStyle)}",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LiquidGlassSymbolCircleButton(
                        backdrop = backdrop,
                        symbolName = AppleSymbolView.SYM_CLOSE,
                        tintColor = accentColor,
                        size = 34.dp,
                        onClick = {
                            settingsManager.playClickSound()
                            onDismiss()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live Banner + App Logo Preview Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                ) {
                    ProfileBannerArtwork(
                        bannerBgId = effectiveBgId,
                        bannerPieceId = effectivePieceId,
                        bannerPieceWhite = effectivePieceWhite,
                        bannerPieceStyle = effectivePieceStyle,
                        fontFamily = fontFamily,
                        badgePillText = if (syncWithBanner) "Matched with Board" else "Custom App Logo",
                        showEditButton = false,
                        bannerHeight = 122.dp,
                        cornerShape = RoundedCornerShape(20.dp)
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .liquidBouncyClick(pressedScale = 0.92f, highlightCornerRadius = 50.dp) {
                                settingsManager.playClickSound()
                                onReplayOpeningAnimation()
                            }
                            .background(Color.Black.copy(alpha = 0.48f), RoundedCornerShape(50.dp))
                            .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50.dp))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "▶ Preview Intro",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LiquidSwitchRow(
                    label = "Match Board & Pieces Style",
                    checked = syncWithBanner,
                    accentColor = accentColor,
                    fontFamily = fontFamily
                ) { enabled ->
                    settingsManager.playClickSound()
                    onSyncWithBannerChanged(enabled)
                }
                Text(
                    text = if (syncWithBanner) {
                        "App logo and opening animation automatically mirror your Board Style & Chess Pieces."
                    } else {
                        "Customizing App Logo & Opening Animation independently."
                    },
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 1. BACKGROUND THEMES (8 Banner Themes)
                Text(
                    text = "Logo & Intro Background",
                    color = primaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Spacer(modifier = Modifier.height(8.dp))

                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (colIdx in 0..3) {
                            val idx = rowIdx * 4 + colIdx
                            val spec = PROFILE_BANNER_THEMES[idx]
                            val isSelected = (effectiveBgId == spec.id)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 13.dp) {
                                        settingsManager.playClickSound()
                                        if (syncWithBanner) onSyncWithBannerChanged(false)
                                        onLogoBgChanged(spec.id)
                                    }
                                    .background(cardSurface, RoundedCornerShape(13.dp))
                                    .border(
                                        width = if (isSelected) 1.8.dp else 1.dp,
                                        color = if (isSelected) selectedBorderColor else tileBorderUnselected,
                                        shape = RoundedCornerShape(13.dp)
                                    )
                                    .padding(vertical = 7.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 40.dp, height = 22.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(spec.startColor, spec.midColor, spec.endColor)
                                            )
                                        )
                                        .border(0.8.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(7.dp))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = spec.label,
                                    color = if (isSelected) primaryText else secondaryText,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontFamily = fontFamily,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (rowIdx == 0) Spacer(modifier = Modifier.height(8.dp))
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. FEATURED CHESS PIECE & COLOR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Logo Emblem Piece",
                        color = primaryText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                    Row(
                        modifier = Modifier
                            .background(cardSurface, RoundedCornerShape(50.dp))
                            .border(1.dp, tileBorderUnselected, RoundedCornerShape(50.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(true to "White", false to "Black").forEach { (whiteOpt, label) ->
                            val active = (effectivePieceWhite == whiteOpt)
                            Box(
                                modifier = Modifier
                                    .liquidBouncyClick(pressedScale = 0.92f, highlightCornerRadius = 50.dp) {
                                        settingsManager.playClickSound()
                                        onLogoPieceWhiteChanged(whiteOpt)
                                    }
                                    .background(
                                        if (active) selectedBorderColor.copy(alpha = 0.24f) else Color.Transparent,
                                        RoundedCornerShape(50.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) primaryText else secondaryText,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PROFILE_BANNER_PIECES.forEach { pSpec ->
                        val isSelected = (effectivePieceId == pSpec.id)
                        val pChar = pSpec.charForColor(effectivePieceWhite)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 12.dp) {
                                    settingsManager.playClickSound()
                                    onLogoPieceChanged(pSpec.id)
                                }
                                .background(cardSurface, RoundedCornerShape(12.dp))
                                .border(
                                    width = if (isSelected) 1.8.dp else 1.dp,
                                    color = if (isSelected) selectedBorderColor else tileBorderUnselected,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Canvas(modifier = Modifier.size(28.dp)) {
                                ChessPieceVectorRenderer.drawPiece(
                                    drawContext.canvas.nativeCanvas,
                                    pChar,
                                    0f,
                                    0f,
                                    size.minDimension,
                                    effectivePieceStyle,
                                    0f,
                                    false
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = pSpec.label,
                                color = if (isSelected) primaryText else secondaryText,
                                fontSize = 9.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = fontFamily,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3. PIECE ART STYLE (All 9 Styles)
                Text(
                    text = "Piece Style",
                    color = primaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeChar = activePieceSpec.charForColor(effectivePieceWhite)
                    for (styleId in 0 until ChessPieceVectorRenderer.PIECE_STYLE_COUNT) {
                        val isSelected = (effectivePieceStyle == styleId)
                        Column(
                            modifier = Modifier
                                .width(68.dp)
                                .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 14.dp) {
                                    settingsManager.playClickSound()
                                    if (syncWithBanner) onSyncWithBannerChanged(false)
                                    onLogoPieceStyleChanged(styleId)
                                }
                                .background(cardSurface, RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSelected) 1.8.dp else 1.dp,
                                    color = if (isSelected) selectedBorderColor else tileBorderUnselected,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Canvas(modifier = Modifier.size(32.dp)) {
                                ChessPieceVectorRenderer.drawPiece(
                                    drawContext.canvas.nativeCanvas,
                                    activeChar,
                                    0f,
                                    0f,
                                    size.minDimension,
                                    styleId,
                                    0f,
                                    false
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = SoundAndSettingsManager.getPieceStyleName(styleId),
                                color = if (isSelected) primaryText else secondaryText,
                                fontSize = 9.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 15.dp) {
                            settingsManager.playClickSound()
                            onDismiss()
                        }
                        .background(
                            if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                            RoundedCornerShape(15.dp)
                        )
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Done",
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

/**
 * Vector Star icon drawn cleanly on Canvas for GitHub Star Repo action.
 */
@Composable
private fun GitHubStarVectorIcon(
    tint: Color,
    size: Dp = 18.dp,
    filled: Boolean = true
) {
    Canvas(modifier = Modifier.size(size)) {
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val outerR = this.size.minDimension * 0.46f
        val innerR = outerR * 0.42f
        val starPath = Path()
        for (i in 0 until 10) {
            val angleRad = Math.toRadians((-90.0 + i * 36.0))
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * cos(angleRad)).toFloat()
            val y = cy + (r * sin(angleRad)).toFloat()
            if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
        }
        starPath.close()
        if (filled) {
            drawPath(path = starPath, color = tint)
        } else {
            drawPath(
                path = starPath,
                color = tint,
                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Complete About Chessera Sub-Page Content:
 * - Customizable Banner-Style App Logo Hero + Replay Intro + Customize Logo buttons
 * - Dynamic App Version & Build info (synced with PackageInfo)
 * - Developer Info (`tarun-me`) & GitHub Star Repo button
 * - Safety & Privacy Protocols summary
 * - Expandable Terms & Conditions and Open-Source Engine Credits (zero "AI" wording)
 */
@Composable
fun ChesseraAboutSectionContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    lowProcessorAmoledMode: Boolean,
    nothingLightMode: Boolean,
    logoBgId: Int,
    logoPieceId: Int,
    logoPieceWhite: Boolean,
    logoPieceStyle: Int,
    onOpenLogoCustomizer: () -> Unit,
    onReplayIntro: () -> Unit,
    onUpdateAvailableFound: (ChesseraReleaseUpdate) -> Unit = {}
) {
    val context = LocalContext.current
    val aboutScope = rememberCoroutineScope()
    val (versionName, versionCode) = remember(context) { resolveAppVersionInfo(context) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    var updateStatusPositive by remember { mutableStateOf(true) }
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val isLight = lowProcessorAmoledMode && nothingLightMode
    val dividerColor = if (isLight) Color(0xFFDCDCE4) else Color.White.copy(alpha = 0.14f)
    val subCardBg = when {
        isLight -> Color(0xFFF3F3F7)
        lowProcessorAmoledMode -> Color(0xFF17171C)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val subCardBorder = when {
        isLight -> Color(0xFFD6D6E0)
        lowProcessorAmoledMode -> Color(0xFF2B2B33)
        else -> Color.White.copy(alpha = 0.18f)
    }

    var showTermsExpanded by remember { mutableStateOf(false) }
    var showSafetyExpanded by remember { mutableStateOf(false) }

    // 1. HERO CUSTOMIZABLE BRAND BANNER & VERSION HEADER
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, subCardBorder, RoundedCornerShape(20.dp))
    ) {
        ProfileBannerArtwork(
            bannerBgId = logoBgId,
            bannerPieceId = logoPieceId,
            bannerPieceWhite = logoPieceWhite,
            bannerPieceStyle = logoPieceStyle,
            fontFamily = fontFamily,
            badgePillText = "v$versionName (Build $versionCode)",
            showEditButton = false,
            onEditClick = onOpenLogoCustomizer,
            bannerHeight = 136.dp,
            cornerShape = RoundedCornerShape(20.dp)
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                        settingsManager.playClickSound()
                        onReplayIntro()
                    }
                    .background(Color.Black.copy(alpha = 0.46f), RoundedCornerShape(50.dp))
                    .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "▶ Intro",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }

            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                        settingsManager.playClickSound()
                        onOpenLogoCustomizer()
                    }
                    .background(Color.Black.copy(alpha = 0.46f), RoundedCornerShape(50.dp))
                    .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Customize Logo",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChesseraBrandLogoEmblem(
            logoBgId = logoBgId,
            logoPieceId = logoPieceId,
            logoPieceWhite = logoPieceWhite,
            logoPieceStyle = logoPieceStyle,
            size = 52.dp,
            cornerRadius = 15.dp,
            onClick = {
                settingsManager.playClickSound()
                onOpenLogoCustomizer()
            }
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Chessera",
                color = primaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            Text(
                text = "Version $versionName • Android 7.0+ (API 24–37)",
                color = secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "Offline and online chess featuring built-in and downloadable UCI engines, Lichess matchmaking and friend rooms, full FIDE rules, post-game move review, and customizable 2D & 3D boards.",
        color = secondaryText,
        fontSize = 12.5.sp,
        fontFamily = fontFamily,
        lineHeight = 18.sp
    )

    Spacer(modifier = Modifier.height(16.dp))
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
    Spacer(modifier = Modifier.height(14.dp))

    // 1B. IN-APP AUTO-UPDATER & MANUAL CHECK FOR UPDATES
    Text(
        text = "APP UPDATES",
        color = secondaryText,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = fontFamily,
        letterSpacing = 1.2.sp
    )
    Spacer(modifier = Modifier.height(8.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(subCardBg, RoundedCornerShape(18.dp))
            .border(1.dp, subCardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (BuildConfig.ENABLE_SELF_UPDATE) "In-App Updates" else "Updates & Distribution",
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (BuildConfig.ENABLE_SELF_UPDATE) {
                        "Installed: v$versionName • Direct GitHub OTA"
                    } else {
                        "Installed: v$versionName • Managed by F-Droid"
                    },
                    color = secondaryText,
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }

            if (BuildConfig.ENABLE_SELF_UPDATE) {
                Box(
                    modifier = Modifier
                        .liquidBouncyClick(pressedScale = 0.94f, highlightCornerRadius = 12.dp) {
                            if (!isCheckingUpdates) {
                                settingsManager.playClickSound()
                                isCheckingUpdates = true
                                updateStatusMessage = "Checking GitHub Releases..."
                                updateStatusPositive = true
                                aboutScope.launch {
                                    when (val res = ChesseraUpdateManager.checkForUpdates(context, manualCheck = true)) {
                                        is UpdateCheckOutcome.UpdateAvailable -> {
                                            isCheckingUpdates = false
                                            updateStatusMessage = "Update ${res.release.tagName} available!"
                                            updateStatusPositive = true
                                            onUpdateAvailableFound(res.release)
                                        }
                                        is UpdateCheckOutcome.SkippedForAutoCheck -> {
                                            isCheckingUpdates = false
                                            updateStatusMessage = "Update ${res.release.tagName} available!"
                                            updateStatusPositive = true
                                            onUpdateAvailableFound(res.release)
                                        }
                                        is UpdateCheckOutcome.UpToDate -> {
                                            isCheckingUpdates = false
                                            updateStatusMessage = "You're on the latest version (v${res.installedVersion})"
                                            updateStatusPositive = true
                                        }
                                        is UpdateCheckOutcome.Error -> {
                                            isCheckingUpdates = false
                                            updateStatusMessage = res.message
                                            updateStatusPositive = false
                                        }
                                    }
                                }
                            }
                        }
                        .background(
                            color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF0A84FF),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCheckingUpdates) "Checking..." else "Check Update",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }
        }

        if (!updateStatusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = updateStatusMessage!!,
                color = if (updateStatusPositive) {
                    if (isLight) Color(0xFF15803D) else Color(0xFF30D158)
                } else {
                    Color(0xFFFF453A)
                },
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 2. DEVELOPER INFO & GITHUB STAR REPO SECTION
    Text(
        text = "DEVELOPER & OPEN SOURCE",
        color = secondaryText,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = fontFamily,
        letterSpacing = 1.2.sp
    )
    Spacer(modifier = Modifier.height(8.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(subCardBg, RoundedCornerShape(18.dp))
            .border(1.dp, subCardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Developed by @$CHESSERA_DEVELOPER_HANDLE",
                    color = primaryText,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "github.com/tarun-me/chessera",
                    color = secondaryText,
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                )
            }

            Box(
                modifier = Modifier
                    .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 50.dp) {
                        settingsManager.playClickSound()
                        openSafeExternalHttpsUrl(context, CHESSERA_DEVELOPER_GITHUB_URL)
                    }
                    .background(
                        if (isLight) Color(0xFFE5E5EE) else Color.White.copy(alpha = 0.12f),
                        RoundedCornerShape(50.dp)
                    )
                    .border(1.dp, subCardBorder, RoundedCornerShape(50.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Profile ↗",
                    color = primaryText,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Prominent Star on GitHub CTA Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                    settingsManager.playClickSound()
                    settingsManager.vibrate(14)
                    openSafeExternalHttpsUrl(context, CHESSERA_REPO_GITHUB_URL)
                }
                .background(
                    brush = if (lowProcessorAmoledMode) {
                        Brush.horizontalGradient(listOf(Color(0xFFD71921), Color(0xFFB31219)))
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706)))
                    },
                    shape = RoundedCornerShape(14.dp)
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.34f),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(vertical = 11.dp, horizontal = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GitHubStarVectorIcon(tint = Color.White, size = 17.dp, filled = true)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Star Chessera Repository on GitHub",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 3. CORE CAPABILITIES (Zero "AI" terminology)
    Text(
        text = "HIGHLIGHTS",
        color = secondaryText,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = fontFamily,
        letterSpacing = 1.2.sp
    )
    Spacer(modifier = Modifier.height(8.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(subCardBg, RoundedCornerShape(18.dp))
            .border(1.dp, subCardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AboutBulletRow("Built-in offline bots plus downloadable UCI engines (Stockfish 19, Stockfish 10 Lite, and Lozza)", secondaryText, fontFamily)
        AboutBulletRow("Play online with Lichess sign-in: Rapid & Classical matchmaking, friends list, live challenges, and room codes", secondaryText, fontFamily)
        AboutBulletRow("Offline Player vs Player, Play vs Bot, Freestyle setup, and Quick Match with local game history", secondaryText, fontFamily)
        AboutBulletRow("Complete FIDE chess rules plus post-game move analysis with accuracy, move ratings, and best-move suggestions", secondaryText, fontFamily)
        AboutBulletRow("Customizable 2D & 3D boards, 8 board themes, 9 piece styles, custom App Logo & Profile Banner, and Dark/Light Minimal Mode", secondaryText, fontFamily)
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 4. EXPANDABLE SAFETY & PRIVACY PROTOCOLS
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidBouncyClick(pressedScale = 0.985f, highlightCornerRadius = 18.dp) {
                settingsManager.playClickSound()
                showSafetyExpanded = !showSafetyExpanded
            }
            .background(subCardBg, RoundedCornerShape(18.dp))
            .border(1.dp, subCardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Data Safety & Privacy",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Text(
                    text = "Encrypted connections • Private local storage • Offline-first",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily
                )
            }
            Text(
                text = if (showSafetyExpanded) "Hide ▲" else "Read ▼",
                color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }

        if (showSafetyExpanded) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "1. Encrypted Connections: All Lichess OAuth sign-in, online match sync, and optional engine, 3D board, or app update downloads strictly use HTTPS (cleartext HTTP is disabled).\n" +
                    "2. Offline-First Local Profile: Play all offline modes without signing in. Your local profile name, match stats, game history, and preferences stay inside private on-device storage.\n" +
                    "3. Lichess Account Linking: Connecting an optional Lichess account uses OAuth2 PKCE in your browser. Your Lichess access token is encrypted on-device via Android Keystore, alongside cached Lichess username and Rapid/Classical ratings, and can be disconnected anytime.\n" +
                    "4. Zero Ad Trackers: Chessera contains no third-party advertising SDKs, location trackers, or contact harvesters.",
                color = secondaryText,
                fontSize = 11.5.sp,
                fontFamily = fontFamily,
                lineHeight = 17.sp
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 5. EXPANDABLE TERMS & CONDITIONS + OPEN-SOURCE CREDITS
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidBouncyClick(pressedScale = 0.985f, highlightCornerRadius = 18.dp) {
                settingsManager.playClickSound()
                showTermsExpanded = !showTermsExpanded
            }
            .background(subCardBg, RoundedCornerShape(18.dp))
            .border(1.dp, subCardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Terms & Conditions",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Text(
                    text = "Usage terms, fair play policy & open-source notices",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily
                )
            }
            Text(
                text = if (showTermsExpanded) "Hide ▲" else "Read ▼",
                color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF4AA8FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }

        if (showTermsExpanded) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "1. Acceptance of Terms: By installing or using Chessera, you agree to these Terms & Conditions for personal recreational use.\n" +
                    "2. Online Play & Fair Play: Online matchmaking, friend challenges, and room codes operate through Lichess (lichess.org). Players must follow Lichess Fair Play rules and refrain from external engine assistance during live human games.\n" +
                    "3. Optional Downloads: Downloadable chess engines and the 3D board pack are fetched on demand over HTTPS and may be removed anytime in Settings → Downloads.\n" +
                    "4. Open-Source Acknowledgements: Stockfish is licensed under the GNU GPL v3. Lozza and Three.js are licensed under the MIT License. Backdrop glass components are licensed under Apache 2.0.\n" +
                    "5. Disclaimer of Warranty: Chessera is provided \"as is\" without warranties of any kind by developer @$CHESSERA_DEVELOPER_HANDLE.",
                color = secondaryText,
                fontSize = 11.5.sp,
                fontFamily = fontFamily,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun AboutBulletRow(
    text: String,
    textColor: Color,
    fontFamily: FontFamily
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            color = textColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontFamily = fontFamily,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Self-contained In-App Update Popup Sheet:
 * - Displays version upgrade summary & release changelog ("What's New")
 * - Downloads the signed universal APK directly in-app with progress bar & "Cancel Download"
 * - Launches the Android system Package Installer via FileProvider (no browser needed)
 * - Includes "Skip Version" and "Cancel / Later" options
 */
@Composable
fun ChesseraAppUpdatePopupSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    release: ChesseraReleaseUpdate,
    accentColor: Color,
    fontFamily: FontFamily,
    logoBgId: Int,
    logoPieceId: Int,
    logoPieceWhite: Boolean,
    logoPieceStyle: Int,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val (installedVersion, _) = remember(context) { resolveAppVersionInfo(context) }

    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = isNothingMinimal && LocalNothingLightMode.current
    val useInvertedGlass = !isNothingMinimal

    var isDownloading by remember { mutableStateOf(false) }
    var downloadFraction by remember { mutableFloatStateOf(0f) }
    var downloadLabel by remember { mutableStateOf("") }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var needsInstallPermission by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Automatically launch the APK installer when returning from Android's "Install unknown apps" toggle
    DisposableEffect(lifecycleOwner, needsInstallPermission, downloadedApkFile) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && needsInstallPermission && downloadedApkFile != null) {
                if (ChesseraUpdateManager.canInstallPackagesNow(context)) {
                    needsInstallPermission = false
                    when (val res = ChesseraUpdateManager.launchApkInstaller(context, downloadedApkFile!!)) {
                        is InstallLaunchOutcome.Launched -> onDismiss()
                        is InstallLaunchOutcome.NeedsInstallPermission -> needsInstallPermission = true
                        is InstallLaunchOutcome.Failed -> errorMessage = res.message
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.54f))
            .blockBackgroundTouches()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            val primaryText = uiPrimaryText()
            val secondaryText = uiSecondaryText()
            val boxSurface = when {
                isNothingLight -> Color(0xFFF3F3F7)
                isNothingMinimal -> Color(0xFF16161B)
                else -> Color.White.copy(alpha = 0.08f)
            }
            val boxBorder = when {
                isNothingLight -> Color(0xFFD6D6E0)
                isNothingMinimal -> Color(0xFF2C2C34)
                else -> Color.White.copy(alpha = 0.18f)
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        tintColor = accentColor,
                        blurRadius = 20.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 18.dp,
                        isDarkModal = true
                    )
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChesseraBrandLogoEmblem(
                        logoBgId = logoBgId,
                        logoPieceId = logoPieceId,
                        logoPieceWhite = logoPieceWhite,
                        logoPieceStyle = logoPieceStyle,
                        size = 50.dp,
                        cornerRadius = 15.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NEW UPDATE AVAILABLE",
                            color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF30D158),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            letterSpacing = 1.1.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = release.releaseTitle,
                            color = primaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "v$installedVersion  →  v${release.cleanVersion}  •  ${release.formattedSizeLabel}",
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "WHAT'S NEW & UPGRADES",
                    color = secondaryText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    letterSpacing = 1.1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp, max = 185.dp)
                        .background(boxSurface, RoundedCornerShape(16.dp))
                        .border(1.dp, boxBorder, RoundedCornerShape(16.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(13.dp)
                ) {
                    Text(
                        text = release.changelog,
                        color = primaryText,
                        fontSize = 12.5.sp,
                        fontFamily = fontFamily,
                        lineHeight = 18.sp
                    )
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMessage!!,
                        color = Color(0xFFFF453A),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                when {
                    isDownloading -> {
                        // Live In-App Download Progress + Cancel Download Button
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = downloadLabel.ifBlank { "Downloading update..." },
                                    color = primaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                                Text(
                                    text = "${(downloadFraction * 100).toInt()}%",
                                    color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                            Spacer(modifier = Modifier.height(7.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50.dp))
                                    .background(boxSurface)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(downloadFraction.coerceIn(0.03f, 1f))
                                        .height(8.dp)
                                        .background(
                                            if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                            RoundedCornerShape(50.dp)
                                        )
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                                        settingsManager.playClickSound()
                                        ChesseraUpdateManager.cancelActiveDownload()
                                        isDownloading = false
                                        downloadLabel = ""
                                    }
                                    .background(Color(0xFFFF453A).copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                                    .border(1.dp, Color(0xFFFF453A).copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                                    .padding(vertical = 11.5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Cancel Download",
                                    color = Color(0xFFFF453A),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    }

                    needsInstallPermission && downloadedApkFile != null -> {
                        Text(
                            text = "Update downloaded! Allow Chessera once in Android settings to install in-app updates.",
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            lineHeight = 16.5.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                                        settingsManager.playClickSound()
                                        onDismiss()
                                    }
                                    .background(boxSurface, RoundedCornerShape(14.dp))
                                    .border(1.dp, boxBorder, RoundedCornerShape(14.dp))
                                    .padding(vertical = 11.5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = primaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.4f)
                                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                                        settingsManager.playClickSound()
                                        ChesseraUpdateManager.openInstallUnknownAppsSettings(context)
                                    }
                                    .background(
                                        if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(vertical = 11.5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Allow & Install",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    }

                    else -> {
                        // Primary Update Now CTA + Skip Version / Cancel Row
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 15.dp) {
                                    settingsManager.playClickSound()
                                    ChesseraUpdateManager.clearSkippedReleaseTag(context)
                                    errorMessage = null
                                    isDownloading = true
                                    downloadFraction = 0f
                                    downloadLabel = "Connecting to GitHub..."
                                    scope.launch {
                                        val res = ChesseraUpdateManager.downloadReleaseApk(
                                            context = context,
                                            release = release,
                                            onProgress = { dlBytes, totalBytes, frac ->
                                                downloadFraction = frac
                                                val dlMb = String.format(Locale.US, "%.1f", dlBytes / (1024.0 * 1024.0))
                                                downloadLabel = if (totalBytes > 0L) {
                                                    val totMb = String.format(Locale.US, "%.1f", totalBytes / (1024.0 * 1024.0))
                                                    "Downloading $dlMb / $totMb MB"
                                                } else {
                                                    "Downloading $dlMb MB..."
                                                }
                                            }
                                        )
                                        isDownloading = false
                                        res.fold(
                                            onSuccess = { apkFile ->
                                                downloadedApkFile = apkFile
                                                when (val launchRes = ChesseraUpdateManager.launchApkInstaller(context, apkFile)) {
                                                    is InstallLaunchOutcome.Launched -> onDismiss()
                                                    is InstallLaunchOutcome.NeedsInstallPermission -> {
                                                        needsInstallPermission = true
                                                    }
                                                    is InstallLaunchOutcome.Failed -> {
                                                        errorMessage = launchRes.message
                                                    }
                                                }
                                            },
                                            onFailure = { err ->
                                                if (err !is java.util.concurrent.CancellationException) {
                                                    errorMessage = err.localizedMessage ?: "Download failed. Please try again."
                                                }
                                            }
                                        )
                                    }
                                }
                                .background(
                                    if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                    RoundedCornerShape(15.dp)
                                )
                                .padding(vertical = 12.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Update Now",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                                        settingsManager.playClickSound()
                                        onSkipVersion()
                                    }
                                    .background(boxSurface, RoundedCornerShape(14.dp))
                                    .border(1.dp, boxBorder, RoundedCornerShape(14.dp))
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Skip Version",
                                    color = secondaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                                        settingsManager.playClickSound()
                                        onDismiss()
                                    }
                                    .background(boxSurface, RoundedCornerShape(14.dp))
                                    .border(1.dp, boxBorder, RoundedCornerShape(14.dp))
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = primaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
