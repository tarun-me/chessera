package com.example.chessera

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/**
 * Global CompositionLocal flag for Low-Processor / Pure AMOLED UI Mode.
 * When true, all Liquid Glass surfaces bypass GPU backdrop blur/refraction shaders
 * and render lightweight pure-black AMOLED dark surfaces (#000000 / #111114).
 */
val LocalLowProcessorAmoledMode = compositionLocalOf { false }
val LocalNothingLightMode = compositionLocalOf { false }
val LocalInvertedModalGlass = compositionLocalOf { false }
val LocalReduceAnimations = compositionLocalOf { false }
val LocalReduceGlassEffect = compositionLocalOf { false }

/**
 * Authentic Apple iOS 26 Soft Clear Liquid Glass Modifier powered by `io.github.kyant0:backdrop` (2.0.x).
 * Uses pure, tint-free neutral frosted glass with creamy blur, gentle edge refraction, and crisp white specular rims.
 * Automatically switches to Nothing OS Minimal Dark or Light UI when `LocalLowProcessorAmoledMode` is enabled.
 */
fun Modifier.ios26LiquidGlass(
    backdrop: Backdrop,
    shape: Shape,
    cornerRadius: Dp = 24.dp,
    tintColor: Color = Color.White,
    surfaceAlpha: Float = 0.11f,
    blurRadius: Dp = 20.dp,
    refractionHeight: Dp = 10.dp,
    refractionAmount: Dp = 18.dp,
    isDarkModal: Boolean = false,
    isActiveLens: Boolean = false
): Modifier = composed {
    val isLowPowerAmoled = LocalLowProcessorAmoledMode.current
    val isNothingLight = isLowPowerAmoled && LocalNothingLightMode.current
    val isInsideInvertedModal = LocalInvertedModalGlass.current
    val isReducedGlass = LocalReduceGlassEffect.current

    if (isLowPowerAmoled) {
        // Nothing Phone Minimal OS Style: Pure Matte Dark (#000000/#121214) OR Light (#F2F2F5/#FFFFFF), ZERO Glass/Blur
        this
            .clip(shape)
            .drawBehind {
                val nothingSurface = if (isNothingLight) {
                    when {
                        isActiveLens -> Color(0xFFE8E8EE)
                        isDarkModal -> Color(0xFFFFFFFF)
                        else -> Color(0xFFFFFFFF)
                    }
                } else {
                    when {
                        isActiveLens -> Color(0xFF1D1D21)
                        isDarkModal -> Color(0xFF0A0A0C)
                        else -> Color(0xFF121214)
                    }
                }
                drawRect(nothingSurface)
            }
            .drawWithContent {
                drawContent()
                val strokePx = 1.dp.toPx()
                val half = strokePx / 2f
                val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                val borderColor = if (isActiveLens) {
                    Color(0xFFD71921)
                } else if (isNothingLight) {
                    Color(0xFFD8D8E0)
                } else {
                    Color(0xFF2D2D32)
                }
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(half, half),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = cr,
                    style = Stroke(width = strokePx)
                )
            }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isReducedGlass) {
        val softBlur = blurRadius.coerceIn(8.dp, 24.dp)
        val gentleRefractionHeight = minOf(refractionHeight, 12.dp)
        val gentleRefractionAmount = minOf(if (isActiveLens) refractionAmount * 1.2f else refractionAmount, 22.dp)
        val clearSurfaceAlpha = (if (isActiveLens) surfaceAlpha + 0.06f else surfaceAlpha).coerceIn(0.05f, 0.24f)
        val supportsAgslLens = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        this
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(softBlur.toPx())
                    if (supportsAgslLens) {
                        lens(
                            refractionHeight = gentleRefractionHeight.toPx(),
                            refractionAmount = gentleRefractionAmount.toPx()
                        )
                    }
                },
                highlight = { Highlight.Default },
                shadow = {
                    Shadow(
                        radius = if (isActiveLens) 22.dp else 18.dp,
                        color = Color.Black.copy(alpha = if (isDarkModal) 0.42f else if (isActiveLens) 0.26f else 0.18f)
                    )
                },
                onDrawSurface = {
                    // Inverted Popup UI:
                    // - Modal background plate (isDarkModal = true) uses bright clear frosted Apple glass (like buttons)
                    // - Buttons inside modals (!isDarkModal && isInsideInvertedModal) use darkened smoked translucent glass
                    val isDarkenedChildButton = !isDarkModal && isInsideInvertedModal
                    val baseFill = when {
                        isDarkModal -> Color.White.copy(alpha = 0.09f)
                        isDarkenedChildButton -> Color(0xFF0E0E13).copy(alpha = 0.56f)
                        else -> Color.White.copy(alpha = clearSurfaceAlpha)
                    }
                    drawRect(baseFill)

                    // Soft neutral clear-glass specular sheen (zero color tint)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(
                                    alpha = when {
                                        isActiveLens -> 0.26f
                                        isDarkModal -> 0.16f
                                        isDarkenedChildButton -> 0.11f
                                        else -> 0.18f
                                    }
                                ),
                                Color.White.copy(alpha = 0.02f),
                                Color.White.copy(
                                    alpha = when {
                                        isActiveLens -> 0.14f
                                        isDarkModal -> 0.08f
                                        isDarkenedChildButton -> 0.05f
                                        else -> 0.08f
                                    }
                                )
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                }
            )
            .specularLiquidRim(cornerRadius = cornerRadius, tintColor = Color.White, isActiveLens = isActiveLens)
    } else {
        // Fallback for Android 11 (API 30) and below (no RenderEffect blur) or Reduce Glass Effect mode:
        // Layered smoked-frosted backing + top-edge liquid lens gloss + diagonal specular sheen + liquid rim.
        val clearSurfaceAlpha = (if (isActiveLens) surfaceAlpha + 0.12f else surfaceAlpha + 0.08f).coerceIn(0.14f, 0.34f)
        val isDarkenedChildButton = !isDarkModal && isInsideInvertedModal
        this
            .clip(shape)
            .drawBehind {
                // Subtle frosted depth backing so glass remains legible without hardware backdrop blur
                val backingScrim = when {
                    isDarkenedChildButton -> Color(0xFF0E0E13).copy(alpha = 0.72f)
                    isDarkModal -> Color(0xFF14161D).copy(alpha = 0.58f)
                    isActiveLens -> Color(0xFF1A1D26).copy(alpha = 0.42f)
                    else -> Color(0xFF14161D).copy(alpha = 0.34f)
                }
                drawRect(backingScrim)

                val baseFill = when {
                    isDarkModal -> Color.White.copy(alpha = 0.16f)
                    isDarkenedChildButton -> Color.White.copy(alpha = 0.04f)
                    else -> Color.White.copy(alpha = clearSurfaceAlpha)
                }
                drawRect(baseFill)

                // Top-edge liquid lens specular gloss
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDarkenedChildButton) 0.14f else if (isActiveLens) 0.30f else 0.22f),
                            Color.White.copy(alpha = 0.02f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.55f
                    )
                )

                // Diagonal clear-glass specular sheen
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDarkenedChildButton) 0.10f else 0.20f),
                            Color.White.copy(alpha = 0.02f),
                            Color.White.copy(alpha = if (isDarkenedChildButton) 0.06f else 0.12f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
            }
            .specularLiquidRim(cornerRadius = cornerRadius, tintColor = Color.White, isActiveLens = isActiveLens)
    }
}

/**
 * Renders the authentic Apple iOS 26 tint-free 1.dp frosted white inner specular border
 * with a soft top-left highlight and delicate bottom-right glass bounce.
 */
fun Modifier.specularLiquidRim(
    cornerRadius: Dp,
    tintColor: Color = Color.White,
    isActiveLens: Boolean = false
): Modifier = this.drawWithContent {
    drawContent()
    val strokePx = if (isActiveLens) 1.3.dp.toPx() else 1.dp.toPx()
    val halfStroke = strokePx / 2f
    val cr = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())

    // 1. Subtle 1.dp Neutral White Inner Hairline Border
    drawRoundRect(
        color = Color.White.copy(alpha = if (isActiveLens) 0.26f else 0.14f),
        topLeft = Offset(halfStroke, halfStroke),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = cr,
        style = Stroke(width = strokePx)
    )

    // 2. Soft Pure-White Specular Edge Light (Zero Amber/Color Tint)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isActiveLens) 0.78f else 0.52f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = if (isActiveLens) 0.42f else 0.24f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        ),
        topLeft = Offset(halfStroke, halfStroke),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = cr,
        style = Stroke(width = strokePx)
    )
}

/**
 * Apple-grade Liquid Press button physics: compresses to 0.92f and brightens the glass border
 * on ACTION_DOWN, then springs back with DampingRatioLowBouncy & StiffnessMediumLow on release.
 */
fun Modifier.liquidBouncyClick(
    pressedScale: Float = 0.92f,
    highlightCornerRadius: Dp = 24.dp,
    onClick: () -> Unit
): Modifier = composed {
    val isLowPowerAmoled = LocalLowProcessorAmoledMode.current
    val isReducedMotion = LocalReduceAnimations.current
    if (isLowPowerAmoled || isReducedMotion) {
        // Nothing Minimal Mode or Reduce Animations: Zero spring animations, instant zero-overhead tap
        return@composed this.clickable(onClick = onClick)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquidGlassPressSpringScale"
    )

    val borderBoostAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.58f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquidGlassPressBorderGlow"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (borderBoostAlpha > 0.01f) {
                val strokePx = 1.6.dp.toPx()
                val half = strokePx / 2f
                val cr = CornerRadius(highlightCornerRadius.toPx(), highlightCornerRadius.toPx())
                drawRoundRect(
                    color = Color.White.copy(alpha = borderBoostAlpha),
                    topLeft = Offset(half, half),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = cr,
                    style = Stroke(width = strokePx)
                )
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}
