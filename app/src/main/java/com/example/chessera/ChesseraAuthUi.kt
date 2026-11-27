package com.example.chessera

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.launch

/**
 * Pre-allocated primitive particle buffer for the Telegram / iMessage "Delete Message"
 * disintegration effect on login. Allocates zero objects during animation frames.
 */
@Stable
private class MessageDeleteParticleBuffer(seed: Int = 0xC4E55) {
    companion object {
        const val PARTICLE_COUNT = 380
        const val STRIP_COUNT = 28
        const val WAVE_END_FRACTION = 0.72f
    }

    val normX = FloatArray(PARTICLE_COUNT)
    val normY = FloatArray(PARTICLE_COUNT)
    val velXDp = FloatArray(PARTICLE_COUNT)
    val velYDp = FloatArray(PARTICLE_COUNT)
    val accelYDp = FloatArray(PARTICLE_COUNT)
    val swayAmpDp = FloatArray(PARTICLE_COUNT)
    val swayPhase = FloatArray(PARTICLE_COUNT)
    val radiusDp = FloatArray(PARTICLE_COUNT)
    val triggerAt = FloatArray(PARTICLE_COUNT)
    val lifeSpan = FloatArray(PARTICLE_COUNT)
    val baseAlpha = FloatArray(PARTICLE_COUNT)
    val colorKind = IntArray(PARTICLE_COUNT)
    val hasHalo = BooleanArray(PARTICLE_COUNT)
    val stripJitter = FloatArray(STRIP_COUNT)

    init {
        val rng = Random(seed)
        for (s in 0 until STRIP_COUNT) {
            stripJitter[s] = (rng.nextFloat() - 0.5f) * 0.065f
        }
        for (i in 0 until PARTICLE_COUNT) {
            val nx = 0.03f + rng.nextFloat() * 0.94f
            val ny = 0.04f + rng.nextFloat() * 0.92f
            normX[i] = nx
            normY[i] = ny

            val sIdx = (nx * (STRIP_COUNT - 1)).toInt().coerceIn(0, STRIP_COUNT - 1)
            val delay = nx * 0.44f + stripJitter[sIdx]
            // Coupled to the exact millisecond the diagonal DstOut erosion front hits (nx, ny)
            val exactWaveHit = (delay + (1f - ny) * 0.54f) * WAVE_END_FRACTION
            triggerAt[i] = (exactWaveHit + (rng.nextFloat() - 0.5f) * 0.022f)
                .coerceIn(0.005f, WAVE_END_FRACTION - 0.01f)
            lifeSpan[i] = 0.34f + rng.nextFloat() * 0.20f

            val angle = -1.88f + rng.nextFloat() * 1.48f
            val speed = 38f + rng.nextFloat() * 102f
            velXDp[i] = cos(angle) * speed + 20f
            velYDp[i] = sin(angle) * speed - 24f
            accelYDp[i] = -42f - rng.nextFloat() * 82f
            swayAmpDp[i] = 4f + rng.nextFloat() * 12f
            swayPhase[i] = rng.nextFloat() * 6.283185f

            val rRoll = rng.nextFloat()
            radiusDp[i] = when {
                rRoll < 0.56f -> 1.4f + rng.nextFloat() * 1.3f
                rRoll < 0.87f -> 2.7f + rng.nextFloat() * 1.6f
                else -> 4.3f + rng.nextFloat() * 1.9f
            }
            hasHalo[i] = rRoll >= 0.80f
            baseAlpha[i] = 0.76f + rng.nextFloat() * 0.24f

            val cRoll = rng.nextFloat()
            colorKind[i] = when {
                cRoll < 0.44f -> 0
                cRoll < 0.70f -> 1
                cRoll < 0.90f -> 2
                else -> 3
            }
        }
    }
}

// Smooth, crisp pacing curve for the login card dissolve + particle drift
private val MessageDeleteDissolveEasing = CubicBezierEasing(0.25f, 0.10f, 0.25f, 1.0f)
private const val MESSAGE_DELETE_DISSOLVE_DURATION_MS = 720
private const val MESSAGE_DELETE_DISSOLVE_REDUCED_DURATION_MS = 360

/**
 * Hardware-friendly smooth fade/scale/lift dissolve modifier that stays 100% compatible
 * with `ios26LiquidGlass` backdrop RenderNodes (never uses `CompositingStrategy.Offscreen`
 * or `BlendMode.DstOut`, which can tear or slice glass shaders on Android).
 * Pair with [MessageDeleteParticleBurstOverlay] for the floating dust particles on top.
 */
@Composable
fun Modifier.messageDeleteParticleDissolve(
    progressProvider: () -> Float,
    accentColor: Color,
    isNothingMinimal: Boolean,
    isNothingLight: Boolean
): Modifier {
    return this.graphicsLayer {
        val p = progressProvider().coerceIn(0f, 1f)
        if (p > 0.0005f) {
            val fadeProgress = (p / 0.56f).coerceIn(0f, 1f)
            val smoothFade = 1f - fadeProgress
            alpha = smoothFade * smoothFade
            val easeP = p * (2f - p)
            scaleX = 1f - 0.045f * easeP
            scaleY = 1f - 0.045f * easeP
            translationY = -14f * density * easeP
        } else {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
            translationY = 0f
        }
    }
}

/**
 * Lightweight sibling particle burst Canvas rendered at full brightness above a dissolving
 * login/auth card without touching the card's `ios26LiquidGlass` backdrop layer.
 */
@Composable
fun MessageDeleteParticleBurstOverlay(
    progressProvider: () -> Float,
    accentColor: Color,
    isNothingMinimal: Boolean,
    isNothingLight: Boolean,
    modifier: Modifier = Modifier
) {
    val particleBuffer = remember { MessageDeleteParticleBuffer() }
    val c0 = if (isNothingLight) Color(0xFF141418) else Color.White
    val c1 = if (isNothingLight) Color(0xFF5A5A66) else Color(0xFFC8D8EE)
    val c2 = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF)
    val c3 = if (isNothingMinimal) Color(0xFFFF6B6B) else accentColor

    Canvas(modifier = modifier) {
        val p = progressProvider().coerceIn(0f, 1f)
        if (p <= 0.0005f || p >= 0.998f) return@Canvas

        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val d = density
        val count = MessageDeleteParticleBuffer.PARTICLE_COUNT
        for (i in 0 until count) {
            val trig = particleBuffer.triggerAt[i] * 0.52f
            if (p <= trig) continue
            val life = (particleBuffer.lifeSpan[i] * 1.15f).coerceAtMost(1f - trig)
            if (life <= 0.01f) continue
            val localT = (p - trig) / life
            if (localT >= 1f) continue

            val sway = particleBuffer.swayAmpDp[i] * d *
                sin(localT * 6.283185f + particleBuffer.swayPhase[i])
            val dx = particleBuffer.velXDp[i] * d * localT + sway
            val dy = (particleBuffer.velYDp[i] * localT +
                0.5f * particleBuffer.accelYDp[i] * localT * localT) * d

            val px = particleBuffer.normX[i] * w + dx
            val py = particleBuffer.normY[i] * h + dy

            val sizeScale = if (localT < 0.14f) {
                0.45f + 0.55f * (localT / 0.14f)
            } else {
                1f - ((localT - 0.14f) / 0.86f) * 0.82f
            }
            val rPx = particleBuffer.radiusDp[i] * d * sizeScale
            if (rPx <= 0.3f) continue

            val rawAlpha = if (localT < 0.12f) {
                localT / 0.12f
            } else {
                val fade = 1f - ((localT - 0.12f) / 0.88f)
                fade * fade
            }
            val alpha = (rawAlpha * particleBuffer.baseAlpha[i]).coerceIn(0f, 1f)
            if (alpha <= 0.01f) continue

            val baseColor = when (particleBuffer.colorKind[i]) {
                0 -> c0
                1 -> c1
                2 -> c2
                else -> c3
            }

            if (particleBuffer.hasHalo[i]) {
                drawCircle(
                    color = baseColor.copy(alpha = alpha * 0.24f),
                    radius = rPx * 2.0f,
                    center = Offset(px, py)
                )
            }
            drawCircle(
                color = baseColor.copy(alpha = alpha),
                radius = rPx,
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Compact account status & Manage Profile / Sign In / Sign Out action strip embedded inside the Profile Hero Card.
 */
@Composable
fun ProfileAccountActionSection(
    authUser: ChesseraAuthUser?,
    isBusy: Boolean,
    accentColor: Color,
    fontFamily: FontFamily,
    onOpenManageProfile: () -> Unit,
    onOpenFriends: () -> Unit = {},
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()

    Spacer(modifier = Modifier.height(10.dp))

    if (authUser != null) {
        val badgeColor = when {
            authUser.isAnonymous -> Color(0xFFFF9F0A)
            authUser.providerLabel == "Google" -> Color(0xFF4AA8FF)
            else -> Color(0xFF30D158)
        }
        val subtitleLine = buildString {
            append(authUser.providerLabel)
            if (!authUser.username.isNullOrBlank()) {
                append("  •  @")
                append(authUser.username)
            }
            if (!authUser.email.isNullOrBlank()) {
                append("  •  ")
                append(authUser.email)
            } else if (authUser.isAnonymous) {
                append("  •  Local session")
            }
        }

        Row(
            modifier = Modifier
                .background(
                    color = badgeColor.copy(alpha = if (isNothingLight) 0.14f else 0.18f),
                    shape = RoundedCornerShape(50.dp)
                )
                .border(
                    width = 1.dp,
                    color = badgeColor.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(50.dp)
                )
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(badgeColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = subtitleLine,
                color = primaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Primary Manage Profile + Friends & Online Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                        if (!isBusy) onOpenManageProfile()
                    }
                    .background(
                        color = if (isNothingMinimal) {
                            if (isNothingLight) Color(0xFF111114) else Color.White
                        } else {
                            Color(0xFF0A84FF)
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(vertical = 11.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Manage Profile",
                    color = if (isNothingMinimal && !isNothingLight) Color(0xFF111114) else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                        if (!isBusy) onOpenFriends()
                    }
                    .background(
                        color = Color(0xFF30D158).copy(alpha = if (isNothingLight) 0.16f else 0.22f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = Color(0xFF30D158).copy(alpha = 0.60f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(vertical = 11.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Friends & Online",
                    color = if (isNothingLight) Color(0xFF127A30) else Color(0xFF8EF0A4),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (authUser.isAnonymous) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidBouncyClick(pressedScale = 0.95f) {
                            if (!isBusy) onOpenSignIn()
                        }
                        .background(
                            color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF).copy(alpha = 0.22f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF4AA8FF).copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Link Account",
                        color = if (isNothingMinimal) Color.White else primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.95f) {
                        if (!isBusy) onSignOut()
                    }
                    .background(
                        color = if (isNothingLight) Color(0xFFECECF2) else Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = Color(0xFFFF453A).copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFFFF453A)
                    )
                } else {
                    Text(
                        text = "Sign Out",
                        color = if (isNothingLight) Color(0xFFD71921) else Color(0xFFFF6961),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }
        }
    } else {
        Text(
            text = "Sign in with Google, Email / @username, or Guest",
            color = secondaryText,
            fontSize = 12.sp,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidBouncyClick(pressedScale = 0.96f) {
                    if (!isBusy) onOpenSignIn()
                }
                .background(
                    color = if (isNothingMinimal) {
                        if (isNothingLight) Color(0xFF111114) else Color.White
                    } else {
                        Color(0xFF0A84FF)
                    },
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Sign In / Create Account",
                color = if (isNothingMinimal && !isNothingLight) Color(0xFF111114) else Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
        }
    }
}

/**
 * Full-screen or Sub-Page Manage Profile View inside the Profile Tab:
 * - Allows editing Display Name (unlimited changes)
 * - Allows editing @username (strictly limited to 3 changes after initial creation)
 * - Displays remaining username changes (e.g. 3/3 left, 2/3 left, 1/3 left, 0/3 Locked)
 */
@Composable
fun ManageProfileSubPageContent(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    lowProcessorAmoledMode: Boolean,
    authUser: ChesseraAuthUser?,
    onBackToProfile: () -> Unit,
    onProfileUpdated: (ChesseraAuthUser, String) -> Unit,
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
        usernameChangeCount = 0,
        isAnonymous = true,
        providerLabel = "Guest"
    )

    var nameInput by remember(effectiveUser.uid, effectiveUser.displayName) {
        mutableStateOf(effectiveUser.displayName)
    }
    var usernameInput by remember(effectiveUser.uid, effectiveUser.username) {
        mutableStateOf(effectiveUser.username.orEmpty())
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val isGuestMode = effectiveUser.isAnonymous
    val usedChanges = effectiveUser.usernameChangeCount.coerceIn(0, ChesseraAuthManager.MAX_USERNAME_CHANGES)
    val remainingChanges = (ChesseraAuthManager.MAX_USERNAME_CHANGES - usedChanges).coerceAtLeast(0)
    val currentCleanUsername = if (isGuestMode) "" else effectiveUser.username?.trim()?.removePrefix("@").orEmpty()
    val typedCleanUsername = usernameInput.trim().removePrefix("@")
    val isInitialUsernameCreation = currentCleanUsername.isEmpty()
    val canEditUsername = !isGuestMode && (isInitialUsernameCreation || remainingChanges > 0)
    val isUsernameModified = !isGuestMode && (typedCleanUsername != currentCleanUsername)
    val isNameModified = nameInput.trim() != effectiveUser.displayName.trim()
    val hasUnsavedChanges = isNameModified || (canEditUsername && isUsernameModified)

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
        disabledTextColor = secondaryText,
        focusedContainerColor = fieldBg,
        unfocusedContainerColor = fieldBg,
        disabledContainerColor = fieldBg.copy(alpha = 0.45f),
        focusedBorderColor = focusedBorder,
        unfocusedBorderColor = fieldBorder,
        disabledBorderColor = fieldBorder.copy(alpha = 0.35f),
        focusedLabelColor = focusedBorder,
        unfocusedLabelColor = secondaryText,
        disabledLabelColor = secondaryText.copy(alpha = 0.6f),
        cursorColor = focusedBorder
    )

    val saveProfileChanges: () -> Unit = {
        if (!isSaving) {
            settingsManager.playClickSound()
            errorMessage = null
            successMessage = null
            isSaving = true
            scope.launch {
                val res = ChesseraAuthManager.updateUserProfile(
                    context = context,
                    currentUser = effectiveUser,
                    newDisplayNameRaw = nameInput,
                    newUsernameRaw = usernameInput
                )
                isSaving = false
                when (res) {
                    is AuthActionResult.Success -> {
                        errorMessage = null
                        successMessage = res.message
                        nameInput = res.user.displayName
                        usernameInput = res.user.username.orEmpty()
                        onProfileUpdated(res.user, res.message)
                    }
                    is AuthActionResult.Info -> {
                        errorMessage = null
                        successMessage = res.message
                    }
                    is AuthActionResult.Error -> {
                        successMessage = null
                        errorMessage = res.message
                    }
                }
            }
        }
    }

    // Apple iOS 26 Style Navigation Header (< Profile + Manage Profile)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 50.dp) {
                    if (!isSaving) {
                        settingsManager.playClickSound()
                        onBackToProfile()
                    }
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
            text = "Manage Profile",
            color = primaryText,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = fontFamily,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
    }

    // 1. CURRENT PROFILE & USERNAME QUOTA SUMMARY CARD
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
                    .size(54.dp)
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        shape = CircleShape,
                        cornerRadius = 27.dp,
                        tintColor = accentColor,
                        surfaceAlpha = 0.26f
                    ),
                contentAlignment = Alignment.Center
            ) {
                AndroidSymbolIcon(
                    symbolName = AppleSymbolView.SYM_PROFILE,
                    size = 28.dp,
                    iconColor = uiIconColorInt()
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = effectiveUser.displayName,
                    color = primaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        isGuestMode -> "Guest Session (No @username in Guest mode)"
                        currentCleanUsername.isNotEmpty() -> "@$currentCleanUsername  •  ${effectiveUser.providerLabel}"
                        else -> "No @username set  •  ${effectiveUser.providerLabel}"
                    },
                    color = secondaryText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
                if (!effectiveUser.email.isNullOrBlank()) {
                    Text(
                        text = effectiveUser.email,
                        color = secondaryText.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!isGuestMode) {
            Spacer(modifier = Modifier.height(14.dp))

            // Visual Username Change Quota Strip (3 changes total)
            val quotaColor = when {
                remainingChanges >= 2 -> Color(0xFF30D158)
                remainingChanges == 1 -> Color(0xFFFF9F0A)
                else -> Color(0xFFFF453A)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(quotaColor.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .border(1.dp, quotaColor.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (remainingChanges > 0) {
                            "Username Changes: $remainingChanges of ${ChesseraAuthManager.MAX_USERNAME_CHANGES} remaining"
                        } else {
                            "Username Changes: 0 of ${ChesseraAuthManager.MAX_USERNAME_CHANGES} remaining (Locked)"
                        },
                        color = primaryText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Used $usedChanges of ${ChesseraAuthManager.MAX_USERNAME_CHANGES} lifetime username changes",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontFamily = fontFamily
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                // 3 indicator pills representing the 3 allowed changes
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (slot in 0 until ChesseraAuthManager.MAX_USERNAME_CHANGES) {
                        val isRemainingSlot = slot >= usedChanges
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 8.dp)
                                .background(
                                    color = if (isRemainingSlot) quotaColor else secondaryText.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(4.dp)
                                )
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))
    LiquidSectionLabel(text = "EDIT PROFILE DETAILS", fontFamily = fontFamily)

    // 2. EDIT NAME & USERNAME FORM CARD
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
        // DISPLAY NAME FIELD (UNLIMITED EDITS)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Display Name",
                color = primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            Text(
                text = "Unlimited changes",
                color = Color(0xFF30D158),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = nameInput,
            onValueChange = {
                nameInput = it
                errorMessage = null
                successMessage = null
            },
            label = { Text("Your Name", fontFamily = fontFamily, fontSize = 12.5.sp) },
            singleLine = true,
            enabled = !isSaving,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = if (canEditUsername) ImeAction.Next else ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (!canEditUsername) saveProfileChanges()
                }
            ),
            shape = RoundedCornerShape(14.dp),
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Shown on your Profile header and match history.",
            color = secondaryText,
            fontSize = 11.5.sp,
            fontFamily = fontFamily
        )

        if (!isGuestMode) {
            Spacer(modifier = Modifier.height(18.dp))

            // USERNAME FIELD (MAX 3 CHANGES — ONLY FOR SIGNED-IN ACCOUNTS, NOT GUEST MODE)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Username (@handle)",
                    color = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
                Text(
                    text = if (canEditUsername) {
                        "$remainingChanges / ${ChesseraAuthManager.MAX_USERNAME_CHANGES} changes left"
                    } else {
                        "Limit reached (3/3 used)"
                    },
                    color = when {
                        !canEditUsername -> Color(0xFFFF453A)
                        remainingChanges == 1 -> Color(0xFFFF9F0A)
                        else -> Color(0xFF4AA8FF)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = usernameInput,
                onValueChange = {
                    if (canEditUsername) {
                        usernameInput = it
                        errorMessage = null
                        successMessage = null
                    }
                },
                label = {
                    Text(
                        text = if (canEditUsername) {
                            "Username (3–20 letters, numbers, _)"
                        } else {
                            "Username locked (3/3 changes used)"
                        },
                        fontFamily = fontFamily,
                        fontSize = 12.5.sp
                    )
                },
                prefix = {
                    Text(
                        text = "@",
                        color = focusedBorder,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                },
                singleLine = true,
                enabled = canEditUsername && !isSaving,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { saveProfileChanges() }),
                shape = RoundedCornerShape(14.dp),
                colors = textFieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (!canEditUsername) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFF453A).copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFFF453A).copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "You have used all 3 username changes. Your username @$currentCleanUsername can no longer be changed, but you can still edit your Display Name above anytime.",
                        color = if (isNothingLight) Color(0xFFB41C15) else Color(0xFFFF9A94),
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily,
                        lineHeight = 16.sp
                    )
                }
            } else if (!isInitialUsernameCreation && isUsernameModified && typedCleanUsername.isNotEmpty()) {
                val afterRemaining = (remainingChanges - 1).coerceAtLeast(0)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFF9F0A).copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFFF9F0A).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "Changing @$currentCleanUsername → @$typedCleanUsername will use 1 username change ($afterRemaining of ${ChesseraAuthManager.MAX_USERNAME_CHANGES} will remain after saving).",
                        color = if (isNothingLight) Color(0xFF8C5300) else Color(0xFFFFD48A),
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily,
                        lineHeight = 16.sp
                    )
                }
            } else {
                Text(
                    text = "Unique 3–20 character handle (letters, numbers, underscores). You can change your username up to 3 times.",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    lineHeight = 16.sp
                )
            }
        }

        // Inline Error / Success Feedback Banners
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
        } else if (!successMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF30D158).copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF30D158).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = successMessage!!,
                    color = if (isNothingLight) Color(0xFF127A30) else Color(0xFF8EF0A4),
                    fontSize = 12.sp,
                    fontFamily = fontFamily,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Save Changes & Reset Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (hasUnsavedChanges && !isSaving) {
                Box(
                    modifier = Modifier
                        .weight(0.38f)
                        .liquidBouncyClick(pressedScale = 0.95f, highlightCornerRadius = 16.dp) {
                            settingsManager.playClickSound()
                            nameInput = effectiveUser.displayName
                            usernameInput = effectiveUser.username.orEmpty()
                            errorMessage = null
                            successMessage = null
                        }
                        .background(uiChipBg(), RoundedCornerShape(16.dp))
                        .border(1.dp, fieldBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset",
                        color = primaryText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                        saveProfileChanges()
                    }
                    .background(
                        color = if (lowProcessorAmoledMode) Color(0xFFD71921) else Color(0xFF0A84FF),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isSaving) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Saving Profile...",
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }
                } else {
                    Text(
                        text = "Save Profile Changes",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }
            }
        }
    }

    if (effectiveUser.isAnonymous) {
        Spacer(modifier = Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(cardRadius),
                    cornerRadius = cardRadius,
                    tintColor = accentColor,
                    surfaceAlpha = 0.14f
                )
                .padding(16.dp)
        ) {
            Text(
                text = "Guest Profile Session",
                color = primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Link your account with Google or Email to sync your @username and profile across devices.",
                color = secondaryText,
                fontSize = 12.sp,
                fontFamily = fontFamily,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 14.dp) {
                        settingsManager.playClickSound()
                        onOpenSignIn()
                    }
                    .background(uiChipBg(), RoundedCornerShape(14.dp))
                    .border(1.dp, focusedBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Link Google or Email Account",
                    color = primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

/**
 * Compulsory First-Time Username Creation Modal / Gate.
 * Shown automatically whenever a user signs up / signs in for the first time (such as first-time
 * Google Sign-In) and does not have a @username yet. Cannot be skipped without creating a valid @username.
 */
@Composable
fun CompulsoryFirstTimeUsernameSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    currentUser: ChesseraAuthUser,
    onPreCompleteDissolveStart: (ChesseraAuthUser) -> Unit = {},
    onCompleted: (ChesseraAuthUser, String) -> Unit,
    onSignOutInstead: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    val reduceAnimations = LocalReduceAnimations.current
    val useInvertedGlass = !isNothingMinimal

    var nameInput by remember(currentUser.uid) {
        mutableStateOf(currentUser.displayName)
    }
    var usernameInput by remember(currentUser.uid) {
        mutableStateOf("")
    }
    var isLoading by remember { mutableStateOf(false) }
    var isDissolving by remember { mutableStateOf(false) }
    val dissolveProgress = remember { Animatable(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val submitInitialUsername: () -> Unit = {
        if (!isLoading && !isDissolving) {
            settingsManager.playClickSound()
            errorMessage = null
            isLoading = true
            scope.launch {
                val res = ChesseraAuthManager.completeInitialUsernameSetup(
                    context = context,
                    currentUser = currentUser,
                    displayNameRaw = nameInput,
                    usernameRaw = usernameInput
                )
                isLoading = false
                when (res) {
                    is AuthActionResult.Success -> {
                        isDissolving = true
                        onPreCompleteDissolveStart(res.user)
                        settingsManager.vibrate(14)
                        withFrameNanos { }
                        val useReducedMotion = reduceAnimations || settingsManager.isReduceAnimations
                        dissolveProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = if (useReducedMotion) {
                                    MESSAGE_DELETE_DISSOLVE_REDUCED_DURATION_MS
                                } else {
                                    MESSAGE_DELETE_DISSOLVE_DURATION_MS
                                },
                                easing = MessageDeleteDissolveEasing
                            )
                        )
                        onCompleted(res.user, res.message)
                    }
                    is AuthActionResult.Error -> {
                        errorMessage = res.message
                    }
                    is AuthActionResult.Info -> {
                        errorMessage = res.message
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (1f - dissolveProgress.value * 0.92f).coerceIn(0f, 1f)
            }
            .background(Color.Black.copy(alpha = 0.52f))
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
                    .messageDeleteParticleDissolve(
                        progressProvider = { dissolveProgress.value },
                        accentColor = accentColor,
                        isNothingMinimal = isNothingMinimal,
                        isNothingLight = isNothingLight
                    )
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
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(focusedBorder.copy(alpha = 0.18f), CircleShape)
                        .border(1.dp, focusedBorder.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidSymbolIcon(
                        symbolName = AppleSymbolView.SYM_PROFILE,
                        size = 28.dp,
                        iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Create Your Username",
                    color = primaryText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Creating a unique @username is compulsory when signing up for the first time. You can change your username only 3 times later in Profile → Manage Profile.",
                    color = secondaryText,
                    fontSize = 12.5.sp,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        errorMessage = null
                    },
                    label = { Text("Your Name", fontFamily = fontFamily, fontSize = 12.5.sp) },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = {
                        usernameInput = it
                        errorMessage = null
                    },
                    label = {
                        Text(
                            text = "Username * (Compulsory, 3–20 chars)",
                            fontFamily = fontFamily,
                            fontSize = 12.5.sp
                        )
                    },
                    prefix = {
                        Text(
                            text = "@",
                            color = focusedBorder,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitInitialUsername() }),
                    shape = RoundedCornerShape(14.dp),
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Use 3–20 letters, numbers, or underscores (e.g. grandmaster_1).",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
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
                            fontFamily = fontFamily,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                            submitInitialUsername()
                        }
                        .background(
                            color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Reserving @username...",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily
                            )
                        }
                    } else {
                        Text(
                            text = "Save Username & Continue",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Sign out and choose a different account",
                    color = secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                    modifier = Modifier
                        .liquidBouncyClick(pressedScale = 0.94f) {
                            if (!isLoading) {
                                settingsManager.playClickSound()
                                onSignOutInstead()
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        MessageDeleteParticleBurstOverlay(
            progressProvider = { dissolveProgress.value },
            accentColor = accentColor,
            isNothingMinimal = isNothingMinimal,
            isNothingLight = isNothingLight,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Full-featured Liquid Glass / Nothing Minimal authentication modal supporting:
 * 1. Google Sign-In via Jetpack Credential Manager (R.string.default_web_client_id)
 * 2. Sign In with Email OR @username + Password (Firestore username resolution)
 * 3. Create Account with compulsory unique @username + Name + Email + Password
 * 4. Continue as Guest (Firebase Anonymous Auth)
 */
@Composable
fun AccountAuthLiquidGlassSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    currentUser: ChesseraAuthUser?,
    onSettingsChanged: () -> Unit = {},
    onAuthSuccess: (ChesseraAuthUser, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    val reduceAnimations = LocalReduceAnimations.current
    val useInvertedGlass = !isNothingMinimal

    var authTab by remember { mutableIntStateOf(0) } // 0 = Sign In, 1 = Create Account
    var identifierInput by remember { mutableStateOf("") } // Email or @username
    var signUpDisplayName by remember { mutableStateOf("") }
    var signUpUsername by remember { mutableStateOf("") }
    var signUpEmail by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showLoginSettingsSheet by remember { mutableStateOf(false) }

    var pendingFirstTimeUser by remember { mutableStateOf<ChesseraAuthUser?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var isDissolving by remember { mutableStateOf(false) }
    val dissolveProgress = remember { Animatable(0f) }
    var loadingLabel by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    if (pendingFirstTimeUser != null) {
        CompulsoryFirstTimeUsernameSheet(
            backdrop = backdrop,
            settingsManager = settingsManager,
            accentColor = accentColor,
            fontFamily = fontFamily,
            currentUser = pendingFirstTimeUser!!,
            onCompleted = { completedUser, msg ->
                pendingFirstTimeUser = null
                onAuthSuccess(completedUser, msg)
            },
            onSignOutInstead = {
                scope.launch {
                    ChesseraAuthManager.signOut(context)
                    pendingFirstTimeUser = null
                }
            }
        )
        return
    }

    val handleResult: (AuthActionResult) -> Unit = { res ->
        isLoading = false
        loadingLabel = ""
        when (res) {
            is AuthActionResult.Success -> {
                errorMessage = null
                infoMessage = null
                if (!res.user.isAnonymous) {
                    ChesseraAuthManager.clearOfflineGuestFlag(context)
                }
                if (!res.user.isAnonymous && res.user.needsInitialUsername) {
                    pendingFirstTimeUser = res.user
                } else if (!isDissolving) {
                    isDissolving = true
                    scope.launch {
                        settingsManager.vibrate(14)
                        withFrameNanos { }
                        val useReducedMotion = reduceAnimations || settingsManager.isReduceAnimations
                        dissolveProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = if (useReducedMotion) {
                                    MESSAGE_DELETE_DISSOLVE_REDUCED_DURATION_MS
                                } else {
                                    MESSAGE_DELETE_DISSOLVE_DURATION_MS
                                },
                                easing = MessageDeleteDissolveEasing
                            )
                        )
                        onAuthSuccess(res.user, res.message)
                    }
                }
            }
            is AuthActionResult.Info -> {
                errorMessage = null
                infoMessage = res.message
            }
            is AuthActionResult.Error -> {
                infoMessage = null
                if (!res.isCancellation) {
                    errorMessage = res.message
                }
            }
        }
    }

    val submitCredentials: () -> Unit = {
        if (!isLoading && !isDissolving) {
            settingsManager.playClickSound()
            errorMessage = null
            infoMessage = null
            isLoading = true
            loadingLabel = if (authTab == 0) "Signing in..." else "Creating account..."
            scope.launch {
                val res = if (authTab == 0) {
                    ChesseraAuthManager.signInWithEmailOrUsername(
                        identifierRaw = identifierInput,
                        password = passwordInput,
                        context = context
                    )
                } else {
                    ChesseraAuthManager.signUpWithUsernameAndEmail(
                        usernameRaw = signUpUsername,
                        emailRaw = signUpEmail,
                        password = passwordInput,
                        displayNameRaw = signUpDisplayName,
                        context = context
                    )
                }
                handleResult(res)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (1f - dissolveProgress.value * 0.92f).coerceIn(0f, 1f)
            }
            .background(Color.Black.copy(alpha = 0.44f))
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
                    .messageDeleteParticleDissolve(
                        progressProvider = { dissolveProgress.value },
                        accentColor = accentColor,
                        isNothingMinimal = isNothingMinimal,
                        isNothingLight = isNothingLight
                    )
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
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (currentUser?.isAnonymous == true) "Upgrade Guest Account" else "Chessera Account",
                            color = primaryText,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (currentUser?.isAnonymous == true) {
                                "Link Google or Email to save your progress"
                            } else {
                                "Sign in with Google, Email, or Guest"
                            },
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontFamily = fontFamily
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 17.dp) {
                                if (!isLoading && !isDissolving) {
                                    settingsManager.playClickSound()
                                    showLoginSettingsSheet = true
                                }
                            }
                            .background(uiChipBg(), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidSymbolIcon(
                            symbolName = AppleSymbolView.SYM_GEAR,
                            size = 16.dp,
                            iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .liquidBouncyClick(pressedScale = 0.90f, highlightCornerRadius = 17.dp) {
                                if (!isLoading && !isDissolving) {
                                    settingsManager.playClickSound()
                                    onDismiss()
                                }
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

                Spacer(modifier = Modifier.height(18.dp))

                // 1. CONTINUE WITH GOOGLE (Jetpack Credential Manager)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                            if (!isLoading && !isDissolving) {
                                settingsManager.playClickSound()
                                errorMessage = null
                                infoMessage = null
                                isLoading = true
                                loadingLabel = "Opening Google Sign-In..."
                                scope.launch {
                                    val res = ChesseraAuthManager.signInWithGoogle(context)
                                    handleResult(res)
                                }
                            }
                        }
                        .background(
                            color = if (isNothingLight) Color(0xFF111114) else Color.White,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 13.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GoogleColoredLogoIcon(modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Continue with Google",
                        color = if (isNothingLight) Color.White else Color(0xFF111114),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Divider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(secondaryText.copy(alpha = 0.25f))
                    )
                    Text(
                        text = "  or email / @username  ",
                        color = secondaryText,
                        fontSize = 11.5.sp,
                        fontFamily = fontFamily
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(secondaryText.copy(alpha = 0.25f))
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. SIGN IN / CREATE ACCOUNT SEGMENTED SWITCH
                LiquidSegmentedPicker(
                    backdrop = backdrop,
                    options = listOf("Sign In", "Create Account"),
                    selectedIndex = authTab,
                    accentColor = accentColor,
                    fontFamily = fontFamily,
                    onSelect = { idx ->
                        if (!isLoading) {
                            settingsManager.playClickSound()
                            authTab = idx
                            errorMessage = null
                            infoMessage = null
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (authTab == 0) {
                    OutlinedTextField(
                        value = identifierInput,
                        onValueChange = { identifierInput = it },
                        label = { Text("Email or @username", fontFamily = fontFamily, fontSize = 12.5.sp) },
                        singleLine = true,
                        enabled = !isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = signUpDisplayName,
                        onValueChange = { signUpDisplayName = it },
                        label = { Text("Your Name (e.g. Magnus)", fontFamily = fontFamily, fontSize = 12.5.sp) },
                        singleLine = true,
                        enabled = !isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = signUpUsername,
                        onValueChange = { signUpUsername = it },
                        label = { Text("Username * (Compulsory, e.g. grandmaster_1)", fontFamily = fontFamily, fontSize = 12.5.sp) },
                        prefix = {
                            Text(
                                text = "@",
                                color = focusedBorder,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        },
                        singleLine = true,
                        enabled = !isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Compulsory on first sign-up • Can only be changed 3 times later",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontFamily = fontFamily,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = signUpEmail,
                        onValueChange = { signUpEmail = it },
                        label = { Text("Email address", fontFamily = fontFamily, fontSize = 12.5.sp) },
                        singleLine = true,
                        enabled = !isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Password (min 6 chars)", fontFamily = fontFamily, fontSize = 12.5.sp) },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            text = if (showPassword) "Hide" else "Show",
                            color = focusedBorder,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily,
                            modifier = Modifier
                                .liquidBouncyClick(pressedScale = 0.92f) { showPassword = !showPassword }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitCredentials() }),
                    shape = RoundedCornerShape(14.dp),
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                if (authTab == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Forgot password?",
                            color = focusedBorder,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily,
                            modifier = Modifier
                                .liquidBouncyClick(pressedScale = 0.94f) {
                                    if (!isLoading) {
                                        settingsManager.playClickSound()
                                        errorMessage = null
                                        infoMessage = null
                                        isLoading = true
                                        loadingLabel = "Sending reset link..."
                                        scope.launch {
                                            handleResult(ChesseraAuthManager.sendPasswordReset(identifierInput))
                                        }
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                }

                // Inline feedback banners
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
                            fontFamily = fontFamily,
                            lineHeight = 16.sp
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
                            fontFamily = fontFamily,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Primary Submit Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                            submitCredentials()
                        }
                        .background(
                            color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = loadingLabel.ifBlank { "Please wait..." },
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily
                            )
                        }
                    } else {
                        Text(
                            text = if (authTab == 0) "Sign In" else "Create Account",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }

                // 3. CONTINUE AS GUEST (Anonymous Auth — hidden if already Guest)
                if (currentUser == null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                if (!isLoading && !isDissolving) {
                                    settingsManager.playClickSound()
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    loadingLabel = "Starting Guest session..."
                                    scope.launch {
                                        handleResult(ChesseraAuthManager.signInAsGuest(context))
                                    }
                                }
                            }
                            .background(uiChipBg(), RoundedCornerShape(16.dp))
                            .border(1.dp, fieldBorder, RoundedCornerShape(16.dp))
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Continue as Guest",
                            color = primaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }
                }
            }
        }

        if (showLoginSettingsSheet) {
            LoginQuickSettingsLiquidGlassSheet(
                backdrop = backdrop,
                settingsManager = settingsManager,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSettingsChanged = onSettingsChanged,
                onDismiss = { showLoginSettingsSheet = false }
            )
        }

        MessageDeleteParticleBurstOverlay(
            progressProvider = { dissolveProgress.value },
            accentColor = accentColor,
            isNothingMinimal = isNothingMinimal,
            isNothingLight = isNothingLight,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Full-screen compulsory First-Launch Login Page shown whenever no session is active
 * (first launch or after Sign Out). Users must sign in using one method:
 * - Continue with Google (Jetpack Credential Manager — prompts compulsory @username creation on first sign-up)
 * - Email / @username + Password (Sign In or Create Account with compulsory @username)
 * - Continue as Guest (Firebase Anonymous Auth fallback when no account method is chosen)
 *
 * Includes a top-right Settings gear icon so users can toggle Reduce Animations,
 * Reduce Glass Effect, Pause Ambient Lighting, Nothing Minimal Mode, and Sound/Haptics
 * directly on the login screen before signing in.
 */
@Composable
fun ChesseraFirstLaunchLoginScreen(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    topInset: Dp,
    bottomInset: Dp,
    onSettingsChanged: () -> Unit = {},
    onLoginDissolveStart: (ChesseraAuthUser) -> Unit = {},
    onLoginSuccess: (ChesseraAuthUser, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    val reduceAnimations = LocalReduceAnimations.current
    val reduceGlassEffect = LocalReduceGlassEffect.current
    val useInvertedGlass = !isNothingMinimal

    var authTab by remember { mutableIntStateOf(0) } // 0 = Sign In, 1 = Create Account
    var identifierInput by remember { mutableStateOf("") }
    var signUpDisplayName by remember { mutableStateOf("") }
    var signUpUsername by remember { mutableStateOf("") }
    var signUpEmail by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showLoginSettingsSheet by remember { mutableStateOf(false) }

    var pendingFirstTimeUser by remember { mutableStateOf<ChesseraAuthUser?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var isDissolving by remember { mutableStateOf(false) }
    val dissolveProgress = remember { Animatable(0f) }
    var loadingLabel by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    if (pendingFirstTimeUser != null) {
        CompulsoryFirstTimeUsernameSheet(
            backdrop = backdrop,
            settingsManager = settingsManager,
            accentColor = accentColor,
            fontFamily = fontFamily,
            currentUser = pendingFirstTimeUser!!,
            onPreCompleteDissolveStart = { completedUser ->
                onLoginDissolveStart(completedUser)
            },
            onCompleted = { completedUser, msg ->
                pendingFirstTimeUser = null
                onLoginSuccess(completedUser, msg)
            },
            onSignOutInstead = {
                scope.launch {
                    ChesseraAuthManager.signOut(context)
                    pendingFirstTimeUser = null
                }
            }
        )
        return
    }

    val handleResult: (AuthActionResult) -> Unit = { res ->
        isLoading = false
        loadingLabel = ""
        when (res) {
            is AuthActionResult.Success -> {
                errorMessage = null
                infoMessage = null
                if (!res.user.isAnonymous) {
                    ChesseraAuthManager.clearOfflineGuestFlag(context)
                }
                if (!res.user.isAnonymous && res.user.needsInitialUsername) {
                    pendingFirstTimeUser = res.user
                } else if (!isDissolving) {
                    isDissolving = true
                    scope.launch {
                        // Pre-mount the Home Screen underneath for 1 frame while login card is still intact
                        onLoginDissolveStart(res.user)
                        settingsManager.vibrate(14)
                        withFrameNanos { }
                        val useReducedMotion = reduceAnimations || settingsManager.isReduceAnimations
                        // Play zero-allocation GPU "Delete Message" particle disintegration
                        dissolveProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = if (useReducedMotion) {
                                    MESSAGE_DELETE_DISSOLVE_REDUCED_DURATION_MS
                                } else {
                                    MESSAGE_DELETE_DISSOLVE_DURATION_MS
                                },
                                easing = MessageDeleteDissolveEasing
                            )
                        )
                        onLoginSuccess(res.user, res.message)
                    }
                }
            }
            is AuthActionResult.Info -> {
                errorMessage = null
                infoMessage = res.message
            }
            is AuthActionResult.Error -> {
                infoMessage = null
                if (!res.isCancellation) {
                    errorMessage = res.message
                }
            }
        }
    }

    val submitCredentials: () -> Unit = {
        if (!isLoading && !isDissolving) {
            settingsManager.playClickSound()
            errorMessage = null
            infoMessage = null
            isLoading = true
            loadingLabel = if (authTab == 0) "Signing in..." else "Creating account..."
            scope.launch {
                val res = if (authTab == 0) {
                    ChesseraAuthManager.signInWithEmailOrUsername(
                        identifierRaw = identifierInput,
                        password = passwordInput,
                        context = context
                    )
                } else {
                    ChesseraAuthManager.signUpWithUsernameAndEmail(
                        usernameRaw = signUpUsername,
                        emailRaw = signUpEmail,
                        password = passwordInput,
                        displayNameRaw = signUpDisplayName,
                        context = context
                    )
                }
                handleResult(res)
            }
        }
    }

    val outerPrimary = uiPrimaryText()
    val outerSecondary = uiSecondaryText()
    val anyPerfBoostOn = reduceAnimations || reduceGlassEffect || isNothingMinimal || settingsManager.isPauseAmbientLighting

    Box(
        modifier = Modifier
            .fillMaxSize()
            .blockBackgroundTouches()
            .imePadding()
            .padding(
                top = topInset + 14.dp,
                bottom = bottomInset + 18.dp,
                start = 20.dp,
                end = 20.dp
            )
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .messageDeleteParticleDissolve(
                    progressProvider = { dissolveProgress.value },
                    accentColor = accentColor,
                    isNothingMinimal = isNothingMinimal,
                    isNothingLight = isNothingLight
                )
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top-Right Login Page Settings Gear Button (dissolves along with the login page!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .liquidBouncyClick(pressedScale = 0.92f, highlightCornerRadius = 50.dp) {
                            if (!isLoading && !isDissolving) {
                                settingsManager.playClickSound()
                                showLoginSettingsSheet = true
                            }
                        }
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(50.dp),
                            cornerRadius = 50.dp,
                            tintColor = accentColor,
                            surfaceAlpha = 0.22f,
                            blurRadius = 14.dp,
                            refractionHeight = 8.dp,
                            refractionAmount = 16.dp
                        )
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AndroidSymbolIcon(
                        symbolName = AppleSymbolView.SYM_GEAR,
                        size = 16.dp,
                        iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Settings",
                        color = outerPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily
                    )
                    if (anyPerfBoostOn) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF30D158),
                                    CircleShape
                                )
                        )
                    }
                }
            }
            // Hero Brand Header (Uses customizable Banner-style Chessera App Logo!)
            ChesseraBrandLogoEmblem(
                logoBgId = settingsManager.effectiveAppLogoBg,
                logoPieceId = settingsManager.effectiveAppLogoPiece,
                logoPieceWhite = settingsManager.isEffectiveAppLogoPieceWhite,
                logoPieceStyle = settingsManager.effectiveAppLogoPieceStyle,
                size = 76.dp,
                cornerRadius = 22.dp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (isNothingMinimal) "CHESSERA" else "Welcome to Chessera",
                color = outerPrimary,
                fontSize = if (isNothingMinimal) 24.sp else 27.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                letterSpacing = if (isNothingMinimal) 1.5.sp else (-0.6).sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Sign in or continue as Guest",
                color = outerSecondary,
                fontSize = 13.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Main Frosted Liquid Glass Auth Card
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
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Method 1: Continue with Google (Jetpack Credential Manager)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                if (!isLoading && !isDissolving) {
                                    settingsManager.playClickSound()
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    loadingLabel = "Opening Google Sign-In..."
                                    scope.launch {
                                        handleResult(ChesseraAuthManager.signInWithGoogle(context))
                                    }
                                }
                            }
                            .background(
                                color = if (isNothingLight) Color(0xFF111114) else Color.White,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 13.5.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GoogleColoredLogoIcon(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            color = if (isNothingLight) Color.White else Color(0xFF111114),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Divider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(secondaryText.copy(alpha = 0.25f))
                        )
                        Text(
                            text = "  or email / @username  ",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(secondaryText.copy(alpha = 0.25f))
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Method 2: Sign In / Create Account with Email or @username
                    LiquidSegmentedPicker(
                        backdrop = backdrop,
                        options = listOf("Sign In", "Create Account"),
                        selectedIndex = authTab,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        onSelect = { idx ->
                            if (!isLoading) {
                                settingsManager.playClickSound()
                                authTab = idx
                                errorMessage = null
                                infoMessage = null
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (authTab == 0) {
                        OutlinedTextField(
                            value = identifierInput,
                            onValueChange = { identifierInput = it },
                            label = { Text("Email or @username", fontFamily = fontFamily, fontSize = 12.5.sp) },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = signUpDisplayName,
                            onValueChange = { signUpDisplayName = it },
                            label = { Text("Your Name (e.g. Magnus)", fontFamily = fontFamily, fontSize = 12.5.sp) },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = signUpUsername,
                            onValueChange = { signUpUsername = it },
                            label = { Text("Username * (Compulsory, e.g. grandmaster_1)", fontFamily = fontFamily, fontSize = 12.5.sp) },
                            prefix = {
                                Text(
                                    text = "@",
                                    color = focusedBorder,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = fontFamily
                                )
                            },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Compulsory on first sign-up • Can only be changed 3 times later",
                            color = secondaryText,
                            fontSize = 11.sp,
                            fontFamily = fontFamily,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = signUpEmail,
                            onValueChange = { signUpEmail = it },
                            label = { Text("Email address", fontFamily = fontFamily, fontSize = 12.5.sp) },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = textFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password (min 6 chars)", fontFamily = fontFamily, fontSize = 12.5.sp) },
                        singleLine = true,
                        enabled = !isLoading,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Text(
                                text = if (showPassword) "Hide" else "Show",
                                color = focusedBorder,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily,
                                modifier = Modifier
                                    .liquidBouncyClick(pressedScale = 0.92f) { showPassword = !showPassword }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitCredentials() }),
                        shape = RoundedCornerShape(14.dp),
                        colors = textFieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (authTab == 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "Forgot password?",
                                color = focusedBorder,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = fontFamily,
                                modifier = Modifier
                                    .liquidBouncyClick(pressedScale = 0.94f) {
                                        if (!isLoading) {
                                            settingsManager.playClickSound()
                                            errorMessage = null
                                            infoMessage = null
                                            isLoading = true
                                            loadingLabel = "Sending reset link..."
                                            scope.launch {
                                                handleResult(ChesseraAuthManager.sendPasswordReset(identifierInput))
                                            }
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }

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
                                fontFamily = fontFamily,
                                lineHeight = 16.sp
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
                                fontFamily = fontFamily,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                submitCredentials()
                            }
                            .background(
                                color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = loadingLabel.ifBlank { "Please wait..." },
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = fontFamily
                                )
                            }
                        } else {
                            Text(
                                text = if (authTab == 0) "Sign In" else "Create Account",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = fontFamily
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Method 3: Continue as Guest (fallback method if user doesn't choose Google or Email)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidBouncyClick(pressedScale = 0.96f, highlightCornerRadius = 16.dp) {
                                if (!isLoading && !isDissolving) {
                                    settingsManager.playClickSound()
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    loadingLabel = "Starting Guest session..."
                                    scope.launch {
                                        handleResult(ChesseraAuthManager.signInAsGuest(context))
                                    }
                                }
                            }
                            .background(uiChipBg(), RoundedCornerShape(16.dp))
                            .border(1.dp, fieldBorder, RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Continue as Guest",
                            color = primaryText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "You can link Google or Email anytime later from Profile.",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontFamily = fontFamily,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (showLoginSettingsSheet) {
            LoginQuickSettingsLiquidGlassSheet(
                backdrop = backdrop,
                settingsManager = settingsManager,
                accentColor = accentColor,
                fontFamily = fontFamily,
                onSettingsChanged = onSettingsChanged,
                onDismiss = { showLoginSettingsSheet = false }
            )
        }

        MessageDeleteParticleBurstOverlay(
            progressProvider = { dissolveProgress.value },
            accentColor = accentColor,
            isNothingMinimal = isNothingMinimal,
            isNothingLight = isNothingLight,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Quick Performance, Animation & UI Mode Settings modal opened from the Settings gear icon
 * on the Login Page (or Account Auth Sheet).
 */
@Composable
fun LoginQuickSettingsLiquidGlassSheet(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    accentColor: Color,
    fontFamily: FontFamily,
    onSettingsChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = LocalNothingLightMode.current
    val useInvertedGlass = !isNothingMinimal

    var reduceAnimations by remember { mutableStateOf(settingsManager.isReduceAnimations) }
    var reduceGlassEffect by remember { mutableStateOf(settingsManager.isReduceGlassEffect) }
    var pauseAmbientLighting by remember { mutableStateOf(settingsManager.isPauseAmbientLighting) }
    var lowProcessorAmoled by remember { mutableStateOf(settingsManager.isLowProcessorAmoledMode) }
    var nothingLight by remember { mutableStateOf(settingsManager.isNothingLightMode) }
    var soundEnabled by remember { mutableStateOf(settingsManager.isSoundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(settingsManager.isVibrationEnabled) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .blockBackgroundTouches()
            .padding(horizontal = 18.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalInvertedModalGlass provides useInvertedGlass) {
            val primaryText = uiPrimaryText()
            val secondaryText = uiSecondaryText()
            val dividerColor = if (isNothingLight) Color(0xFFDCDCE4) else Color.White.copy(alpha = 0.14f)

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
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(uiChipBg(), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidSymbolIcon(
                            symbolName = AppleSymbolView.SYM_GEAR,
                            size = 19.dp,
                            iconColor = if (isNothingLight) android.graphics.Color.parseColor("#111114") else android.graphics.Color.WHITE
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Animation & Performance",
                            color = primaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                        Text(
                            text = "Optimize animations, glass shaders & UI mode",
                            color = secondaryText,
                            fontSize = 11.5.sp,
                            fontFamily = fontFamily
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

                Spacer(modifier = Modifier.height(16.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "OPTIMIZATION & ANIMATIONS",
                    color = secondaryText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    letterSpacing = 1.1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                LiquidSwitchRow(
                    label = "Reduce Animations",
                    checked = reduceAnimations,
                    accentColor = accentColor,
                    fontFamily = fontFamily
                ) { enabled ->
                    reduceAnimations = enabled
                    settingsManager.isReduceAnimations = enabled
                    settingsManager.playClickSound()
                    onSettingsChanged()
                }
                Text(
                    text = "Speeds up login particle dissolve and disables spring bounces, switch stretch & piece slide animations for instant response.",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                LiquidSwitchRow(
                    label = "Reduce Glass Effect",
                    checked = reduceGlassEffect,
                    accentColor = accentColor,
                    fontFamily = fontFamily
                ) { enabled ->
                    reduceGlassEffect = enabled
                    settingsManager.isReduceGlassEffect = enabled
                    settingsManager.playClickSound()
                    onSettingsChanged()
                }
                Text(
                    text = "Replaces heavy GPU blur & refraction shaders with lightweight frosted glass for higher FPS.",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                LiquidSwitchRow(
                    label = "Pause Ambient Lighting",
                    checked = pauseAmbientLighting,
                    accentColor = accentColor,
                    fontFamily = fontFamily
                ) { enabled ->
                    pauseAmbientLighting = enabled
                    settingsManager.isPauseAmbientLighting = enabled
                    settingsManager.playClickSound()
                    onSettingsChanged()
                }
                Text(
                    text = "Freezes continuous 3D table lamp glow drift to reduce idle GPU & battery usage.",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    lineHeight = 15.sp
                )

                Spacer(modifier = Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(dividerColor))
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "MINIMAL UI & AUDIO",
                    color = secondaryText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    letterSpacing = 1.1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                LiquidSwitchRow(
                    label = "Minimal Mode",
                    checked = lowProcessorAmoled,
                    accentColor = if (lowProcessorAmoled) Color(0xFFD71921) else Color(0xFF30D158),
                    fontFamily = fontFamily
                ) { enabled ->
                    lowProcessorAmoled = enabled
                    settingsManager.isLowProcessorAmoledMode = enabled
                    settingsManager.playClickSound()
                    onSettingsChanged()
                }
                Text(
                    text = "Matte theme with glass blur and animations turned off for maximum speed.",
                    color = secondaryText,
                    fontSize = 11.5.sp,
                    fontFamily = fontFamily,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                if (lowProcessorAmoled) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LiquidSegmentedPicker(
                        backdrop = backdrop,
                        options = listOf("Dark Mode", "Light Mode"),
                        selectedIndex = if (nothingLight) 1 else 0,
                        accentColor = accentColor,
                        fontFamily = fontFamily,
                        onSelect = { idx ->
                            val isLight = (idx == 1)
                            nothingLight = isLight
                            settingsManager.isNothingLightMode = isLight
                            settingsManager.playClickSound()
                            onSettingsChanged()
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                LiquidSwitchRow(
                    label = "Sound Effects",
                    checked = soundEnabled,
                    accentColor = accentColor,
                    fontFamily = fontFamily
                ) { enabled ->
                    soundEnabled = enabled
                    settingsManager.isSoundEnabled = enabled
                    if (enabled) settingsManager.playClickSound()
                    onSettingsChanged()
                }

                LiquidSwitchRow(
                    label = "System Haptics",
                    checked = vibrationEnabled,
                    accentColor = accentColor,
                    fontFamily = fontFamily
                ) { enabled ->
                    vibrationEnabled = enabled
                    settingsManager.isVibrationEnabled = enabled
                    if (enabled) settingsManager.vibrate(20)
                    onSettingsChanged()
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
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
 * Crisp 4-color Google "G" mark drawn with Compose Canvas (zero external drawable assets required).
 */
@Composable
private fun GoogleColoredLogoIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.21f
        val inset = strokeW / 2f
        val arcSize = Size(size.width - strokeW, size.height - strokeW)
        val topLeft = Offset(inset, inset)

        // Red (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 35f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        // Blue (right arc + horizontal bar)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -12f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width * 0.94f, size.height * 0.50f),
            strokeWidth = strokeW,
            cap = StrokeCap.Butt
        )
    }
}
