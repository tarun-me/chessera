package com.example.chessera

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MedalTier(
    val label: String,
    val xpReward: Int,
    val ringPrimary: Color,
    val ringSecondary: Color,
    val fillInner: Color,
    val fillOuter: Color,
    val iconTint: Color
) {
    BRONZE(
        label = "BRONZE",
        xpReward = 50,
        ringPrimary = Color(0xFFF0A868),
        ringSecondary = Color(0xFF8C491C),
        fillInner = Color(0xFF6B3614),
        fillOuter = Color(0xFF2B1406),
        iconTint = Color(0xFFFFDFC0)
    ),
    SILVER(
        label = "SILVER",
        xpReward = 120,
        ringPrimary = Color(0xFFF1F5F9),
        ringSecondary = Color(0xFF64748B),
        fillInner = Color(0xFF3E4C63),
        fillOuter = Color(0xFF171E2B),
        iconTint = Color(0xFFF8FAFC)
    ),
    GOLD(
        label = "GOLD",
        xpReward = 220,
        ringPrimary = Color(0xFFFFE57F),
        ringSecondary = Color(0xFFB45309),
        fillInner = Color(0xFF804606),
        fillOuter = Color(0xFF2F1802),
        iconTint = Color(0xFFFFF4C2)
    ),
    PLATINUM(
        label = "PLATINUM",
        xpReward = 350,
        ringPrimary = Color(0xFF7DD3FC),
        ringSecondary = Color(0xFF4F46E5),
        fillInner = Color(0xFF1E3A8A),
        fillOuter = Color(0xFF0F172A),
        iconTint = Color(0xFFE0F2FE)
    )
}

enum class MedalIconKind {
    STOPWATCH,
    HOURGLASS,
    CHESS_PAWN,
    ROUTE_MOVES,
    CENTURION,
    VICTORY_CUP,
    STREAK_FLAME,
    ELO_SHIELD,
    SHIELD_CLEAN,
    CUBE_3D,
    GLOBE_ARENA
}

data class AchievementMedalProgress(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val tier: MedalTier,
    val iconKind: MedalIconKind,
    val xpReward: Int,
    val currentValue: Long,
    val targetValue: Long,
    val unlocked: Boolean,
    val progressText: String
) {
    val fraction: Float
        get() = if (targetValue <= 0L) 1f else (currentValue.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f)
}

data class PlayerProgressionSnapshot(
    val level: Int,
    val levelTitle: String,
    val nextLevelTitle: String,
    val totalXp: Int,
    val xpInCurrentLevel: Int,
    val xpRequiredForNextLevel: Int,
    val levelProgressFraction: Float,
    val totalPlaySeconds: Long,
    val totalMovesPlayed: Int,
    val unlockedCount: Int,
    val totalMedalsCount: Int,
    val medals: List<AchievementMedalProgress>
)

data class AchievementToastBanner(
    val title: String,
    val subtitle: String,
    val tier: MedalTier? = null,
    val iconKind: MedalIconKind? = null,
    val isLevelUp: Boolean = false
)

object ChesseraProgressionEngine {
    private val LEVEL_TITLES = listOf(
        "Pawn Initiate",
        "Board Explorer",
        "Tactical Apprentice",
        "Knight Errant",
        "Bishop Scholar",
        "Rook Bastion",
        "Royal Tactician",
        "Endgame Strategist",
        "Grand Arbiter",
        "Sovereign Crown"
    )

    @JvmStatic
    fun resolveLevelTitle(level: Int): String {
        val idx = (level - 1).coerceIn(0, LEVEL_TITLES.lastIndex)
        return LEVEL_TITLES[idx]
    }

    @JvmStatic
    fun xpStepForNextLevel(level: Int): Int {
        val safeLevel = level.coerceAtLeast(1)
        return 80 + (safeLevel - 1) * 70
    }

    @JvmStatic
    fun formatPlayDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return when {
            hours > 0L -> "${hours}h ${mins}m"
            mins > 0L -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }

    @JvmStatic
    fun evaluate(
        localProfile: LocalProfileManager.ProfileSnapshot,
        settingsManager: SoundAndSettingsManager
    ): PlayerProgressionSnapshot {
        val playSeconds = localProfile.totalPlaySeconds
        val movesPlayed = localProfile.totalMovesPlayed
        val moves3D = localProfile.moves3DPlayed
        val noUndoWins = localProfile.noUndoAiWins

        val settingsGames = settingsManager.gamesPlayed
        val localGames = localProfile.totalGames()
        val totalGames = maxOf(settingsGames, localGames)

        val totalWins = maxOf(settingsManager.gamesWon, localProfile.totalWins())
        val totalDraws = maxOf(settingsManager.gamesDrawn, localProfile.totalDraws())
        val bestStreak = maxOf(settingsManager.winStreak, localProfile.bestWinStreak)
        val playerElo = settingsManager.playerElo
        val lichessGames = localProfile.lichessStats.totalGames()

        var maxEngineRank = 1
        for (spec in EngineDownloader.getEngineCatalog()) {
            val rank = settingsManager.getMaxUnlockedLevel(spec.id)
            if (rank > maxEngineRank) maxEngineRank = rank
        }
        val cleanWinsCount = maxOf(noUndoWins, if (maxEngineRank > 1) 1 else 0)

        fun buildMedal(
            id: String,
            name: String,
            desc: String,
            category: String,
            tier: MedalTier,
            icon: MedalIconKind,
            xp: Int,
            current: Long,
            target: Long,
            unitFormatter: (Long, Long) -> String = { cur, tgt -> "$cur / $tgt" }
        ): AchievementMedalProgress {
            val unlocked = current >= target
            val clamped = current.coerceIn(0L, target)
            return AchievementMedalProgress(
                id = id,
                name = name,
                description = desc,
                category = category,
                tier = tier,
                iconKind = icon,
                xpReward = xp,
                currentValue = clamped,
                targetValue = target,
                unlocked = unlocked,
                progressText = if (unlocked) "Unlocked • +$xp XP" else unitFormatter(clamped, target)
            )
        }

        val medals = listOf(
            // Time & Dedication Medals
            buildMedal(
                id = "minute_spark",
                name = "Minute Spark",
                desc = "Play active chess for at least 1 minute.",
                category = "Time",
                tier = MedalTier.BRONZE,
                icon = MedalIconKind.STOPWATCH,
                xp = 50,
                current = playSeconds,
                target = 60L,
                unitFormatter = { cur, _ -> "${cur}s / 1m" }
            ),
            buildMedal(
                id = "ten_min_tactician",
                name = "Ten-Min Tactician",
                desc = "Spend 10 minutes actively playing matches.",
                category = "Time",
                tier = MedalTier.SILVER,
                icon = MedalIconKind.HOURGLASS,
                xp = 120,
                current = playSeconds,
                target = 600L,
                unitFormatter = { cur, _ -> "${formatPlayDuration(cur)} / 10m" }
            ),
            buildMedal(
                id = "hourglass_keeper",
                name = "Hourglass Keeper",
                desc = "Accumulate 1 full hour of active chess play.",
                category = "Time",
                tier = MedalTier.GOLD,
                icon = MedalIconKind.HOURGLASS,
                xp = 220,
                current = playSeconds,
                target = 3600L,
                unitFormatter = { cur, _ -> "${formatPlayDuration(cur)} / 1h" }
            ),

            // Moves & Activity Medals
            buildMedal(
                id = "first_opening",
                name = "First Opening",
                desc = "Play 20 legal moves across any game mode.",
                category = "Moves",
                tier = MedalTier.BRONZE,
                icon = MedalIconKind.CHESS_PAWN,
                xp = 50,
                current = movesPlayed.toLong(),
                target = 20L,
                unitFormatter = { cur, tgt -> "$cur / $tgt moves" }
            ),
            buildMedal(
                id = "move_veteran",
                name = "Move Veteran",
                desc = "Play 250 moves on the board.",
                category = "Moves",
                tier = MedalTier.SILVER,
                icon = MedalIconKind.ROUTE_MOVES,
                xp = 120,
                current = movesPlayed.toLong(),
                target = 250L,
                unitFormatter = { cur, tgt -> "$cur / $tgt moves" }
            ),
            buildMedal(
                id = "quarter_centurion",
                name = "Quarter Centurion",
                desc = "Complete 25 full matches across offline or online modes.",
                category = "Matches",
                tier = MedalTier.GOLD,
                icon = MedalIconKind.CENTURION,
                xp = 220,
                current = totalGames.toLong(),
                target = 25L,
                unitFormatter = { cur, tgt -> "$cur / $tgt games" }
            ),

            // Victory & Skill Medals
            buildMedal(
                id = "first_victory",
                name = "First Victory",
                desc = "Win your first chess match.",
                category = "Victory",
                tier = MedalTier.BRONZE,
                icon = MedalIconKind.VICTORY_CUP,
                xp = 60,
                current = totalWins.toLong(),
                target = 1L,
                unitFormatter = { cur, tgt -> "$cur / $tgt win" }
            ),
            buildMedal(
                id = "hat_trick_hero",
                name = "Hat-Trick Hero",
                desc = "Achieve a 3-game winning streak.",
                category = "Streak",
                tier = MedalTier.SILVER,
                icon = MedalIconKind.STREAK_FLAME,
                xp = 140,
                current = bestStreak.toLong(),
                target = 3L,
                unitFormatter = { cur, tgt -> "$cur / $tgt streak" }
            ),
            buildMedal(
                id = "unbroken_streak",
                name = "Unbroken Streak",
                desc = "Reach a 5-game winning streak.",
                category = "Streak",
                tier = MedalTier.GOLD,
                icon = MedalIconKind.STREAK_FLAME,
                xp = 240,
                current = bestStreak.toLong(),
                target = 5L,
                unitFormatter = { cur, tgt -> "$cur / $tgt streak" }
            ),
            buildMedal(
                id = "club_victor",
                name = "Club Victor",
                desc = "Win 10 completed chess matches.",
                category = "Victory",
                tier = MedalTier.SILVER,
                icon = MedalIconKind.VICTORY_CUP,
                xp = 150,
                current = totalWins.toLong(),
                target = 10L,
                unitFormatter = { cur, tgt -> "$cur / $tgt wins" }
            ),
            buildMedal(
                id = "rising_contender",
                name = "Rising Contender",
                desc = "Climb to an ELO rating of 1350 or higher.",
                category = "Rating",
                tier = MedalTier.PLATINUM,
                icon = MedalIconKind.ELO_SHIELD,
                xp = 350,
                current = playerElo.toLong(),
                target = 1350L,
                unitFormatter = { cur, tgt -> "$cur / $tgt ELO" }
            ),
            buildMedal(
                id = "clean_strategist",
                name = "Clean Strategist",
                desc = "Defeat a chess engine without using Undo.",
                category = "Skill",
                tier = MedalTier.GOLD,
                icon = MedalIconKind.SHIELD_CLEAN,
                xp = 220,
                current = cleanWinsCount.toLong(),
                target = 1L,
                unitFormatter = { cur, tgt -> "$cur / $tgt clean win" }
            ),

            // Modes & Arena Medals
            buildMedal(
                id = "three_dimensional",
                name = "3D Tactician",
                desc = "Play at least 10 moves in 3D chess view.",
                category = "Modes",
                tier = MedalTier.SILVER,
                icon = MedalIconKind.CUBE_3D,
                xp = 120,
                current = moves3D.toLong(),
                target = 10L,
                unitFormatter = { cur, tgt -> "$cur / $tgt moves" }
            ),
            buildMedal(
                id = "world_arena",
                name = "Online Challenger",
                desc = "Complete an online match on Lichess.",
                category = "Arena",
                tier = MedalTier.GOLD,
                icon = MedalIconKind.GLOBE_ARENA,
                xp = 220,
                current = lichessGames.toLong(),
                target = 1L,
                unitFormatter = { cur, tgt -> "$cur / $tgt match" }
            )
        )

        val unlockedMedals = medals.filter { it.unlocked }
        val medalBonusXp = unlockedMedals.sumOf { it.xpReward }
        val gameplayXp = (movesPlayed * 2) +
            (totalGames * 15) +
            (totalWins * 25) +
            (totalDraws * 10) +
            ((playSeconds / 30L).toInt() * 2)

        val totalXp = (gameplayXp + medalBonusXp).coerceAtLeast(0)

        var level = 1
        var remainingXp = totalXp
        var stepNeed = xpStepForNextLevel(level)
        while (remainingXp >= stepNeed) {
            remainingXp -= stepNeed
            level++
            stepNeed = xpStepForNextLevel(level)
        }

        val levelFraction = if (stepNeed <= 0) 1f else (remainingXp.toFloat() / stepNeed.toFloat()).coerceIn(0f, 1f)

        return PlayerProgressionSnapshot(
            level = level,
            levelTitle = resolveLevelTitle(level),
            nextLevelTitle = resolveLevelTitle(level + 1),
            totalXp = totalXp,
            xpInCurrentLevel = remainingXp,
            xpRequiredForNextLevel = stepNeed,
            levelProgressFraction = levelFraction,
            totalPlaySeconds = playSeconds,
            totalMovesPlayed = movesPlayed,
            unlockedCount = unlockedMedals.size,
            totalMedalsCount = medals.size,
            medals = medals
        )
    }
}

/**
 * Reddit-style layered hexagonal collectible medal badge rendered on Canvas with metallic bevels,
 * inner vector artwork, optional lock indicator, and folded tier ribbon banner.
 */
@Composable
fun CollectibleAchievementMedalBadge(
    tier: MedalTier,
    iconKind: MedalIconKind,
    unlocked: Boolean,
    size: Dp,
    lowProcessorAmoledMode: Boolean = false,
    nothingLightMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hexPath = remember { Path() }
    val innerHexPath = remember { Path() }
    val sheenPath = remember { Path() }

    val lockedOuter = when {
        lowProcessorAmoledMode && nothingLightMode -> Color(0xFFD0D2DC)
        lowProcessorAmoledMode -> Color(0xFF2D2E36)
        else -> Color(0xFF474B58)
    }
    val lockedInnerTop = when {
        lowProcessorAmoledMode && nothingLightMode -> Color(0xFFEAECF2)
        else -> Color(0xFF242731)
    }
    val lockedInnerBottom = when {
        lowProcessorAmoledMode && nothingLightMode -> Color(0xFFDADCE6)
        else -> Color(0xFF15171E)
    }
    val lockedIconColor = when {
        lowProcessorAmoledMode && nothingLightMode -> Color(0xFF8C90A0)
        else -> Color(0xFF6B7080)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.47f
            val outerR = minOf(w, h) * 0.44f
            val innerR = outerR * 0.85f

            fun buildHex(target: Path, radius: Float) {
                target.reset()
                for (i in 0 until 6) {
                    val angle = (-90.0 + i * 60.0) * (PI / 180.0)
                    val px = cx + (cos(angle) * radius).toFloat()
                    val py = cy + (sin(angle) * radius).toFloat()
                    if (i == 0) target.moveTo(px, py) else target.lineTo(px, py)
                }
                target.close()
            }

            buildHex(hexPath, outerR)
            buildHex(innerHexPath, innerR)

            // Soft tier aura glow when unlocked (omitted in Minimal mode for crisp flat lines)
            if (unlocked && !lowProcessorAmoledMode) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tier.ringPrimary.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = outerR * 1.25f
                    ),
                    radius = outerR * 1.25f,
                    center = Offset(cx, cy)
                )
            }

            // Outer metallic beveled hexagon shell
            if (unlocked) {
                drawPath(
                    path = hexPath,
                    brush = Brush.linearGradient(
                        colors = listOf(tier.ringPrimary, tier.ringSecondary),
                        start = Offset(cx - outerR * 0.6f, cy - outerR),
                        end = Offset(cx + outerR * 0.6f, cy + outerR)
                    )
                )
            } else {
                drawPath(path = hexPath, color = lockedOuter)
            }

            // Inner radial medallion core
            if (unlocked) {
                drawPath(
                    path = innerHexPath,
                    brush = Brush.radialGradient(
                        colors = listOf(tier.fillInner, tier.fillOuter),
                        center = Offset(cx - innerR * 0.18f, cy - innerR * 0.22f),
                        radius = innerR * 1.15f
                    )
                )
                drawPath(
                    path = innerHexPath,
                    color = tier.ringPrimary.copy(alpha = 0.65f),
                    style = Stroke(width = maxOf(1.4f, w * 0.022f), join = StrokeJoin.Round)
                )
            } else {
                drawPath(
                    path = innerHexPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lockedInnerTop, lockedInnerBottom)
                    )
                )
                drawPath(
                    path = innerHexPath,
                    color = lockedOuter.copy(alpha = 0.55f),
                    style = Stroke(width = maxOf(1.2f, w * 0.018f), join = StrokeJoin.Round)
                )
            }

            // Glossy diagonal specular crescent when unlocked
            if (unlocked && !lowProcessorAmoledMode) {
                sheenPath.reset()
                sheenPath.moveTo(cx, cy - innerR * 0.94f)
                sheenPath.lineTo(cx + innerR * 0.80f, cy - innerR * 0.44f)
                sheenPath.quadraticTo(
                    cx + innerR * 0.15f,
                    cy - innerR * 0.18f,
                    cx - innerR * 0.82f,
                    cy - innerR * 0.28f
                )
                sheenPath.lineTo(cx - innerR * 0.82f, cy - innerR * 0.45f)
                sheenPath.close()
                drawPath(
                    path = sheenPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent)
                    )
                )
            }

            // Custom vector emblem centered in the medallion
            val iconColor = if (unlocked) tier.iconTint else lockedIconColor
            drawMedalArtworkIcon(
                kind = iconKind,
                cx = cx,
                cy = cy - h * 0.01f,
                iconRadius = innerR * 0.52f,
                tint = iconColor
            )
        }

        // Compact Lock Badge at top-right if locked
        if (!unlocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = (size.value * 0.04f).dp, top = (size.value * 0.03f).dp)
                    .size((size.value * 0.25f).coerceIn(14f, 26f).dp)
                    .background(
                        color = if (lowProcessorAmoledMode && nothingLightMode) Color(0xFF525460) else Color(0xFF1F222C),
                        shape = CircleShape
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize(0.56f)) {
                    val lw = this.size.width
                    val lh = this.size.height
                    drawArc(
                        color = Color.White,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(lw * 0.22f, lh * 0.08f),
                        size = Size(lw * 0.56f, lh * 0.50f),
                        style = Stroke(width = maxOf(1.4f, lw * 0.15f), cap = StrokeCap.Round)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(lw * 0.16f, lh * 0.44f),
                        size = Size(lw * 0.68f, lh * 0.46f),
                        cornerRadius = CornerRadius(lw * 0.14f, lw * 0.14f)
                    )
                }
            }
        }

        // Folded Tier Ribbon Pill anchored at bottom bevel
        val ribbonBg = when {
            !unlocked && lowProcessorAmoledMode && nothingLightMode -> Color(0xFFBCBECB)
            !unlocked -> Color(0xFF282B36)
            else -> tier.ringSecondary
        }
        val ribbonBorder = if (unlocked) tier.ringPrimary else Color.White.copy(alpha = 0.24f)
        val ribbonFontSize = (size.value * 0.115f).coerceIn(6.5f, 11.5f).sp
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .background(ribbonBg, RoundedCornerShape(50.dp))
                .border(1.dp, ribbonBorder, RoundedCornerShape(50.dp))
                .padding(horizontal = (size.value * 0.09f).dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tier.label,
                color = if (unlocked) Color.White else Color.White.copy(alpha = 0.68f),
                fontSize = ribbonFontSize,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
        }
    }
}

private fun DrawScope.drawMedalArtworkIcon(
    kind: MedalIconKind,
    cx: Float,
    cy: Float,
    iconRadius: Float,
    tint: Color
) {
    val sw = maxOf(2f, iconRadius * 0.16f)
    when (kind) {
        MedalIconKind.STOPWATCH -> {
            val r = iconRadius * 0.82f
            drawCircle(tint, radius = r, center = Offset(cx, cy + r * 0.12f), style = Stroke(sw))
            drawLine(
                tint,
                Offset(cx - r * 0.26f, cy - r * 0.92f),
                Offset(cx + r * 0.26f, cy - r * 0.92f),
                strokeWidth = sw * 1.1f,
                cap = StrokeCap.Round
            )
            drawLine(
                tint,
                Offset(cx, cy + r * 0.12f),
                Offset(cx, cy - r * 0.38f),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
            drawLine(
                tint,
                Offset(cx, cy + r * 0.12f),
                Offset(cx + r * 0.36f, cy + r * 0.18f),
                strokeWidth = sw * 0.85f,
                cap = StrokeCap.Round
            )
        }

        MedalIconKind.HOURGLASS -> {
            val w = iconRadius * 0.72f
            val h = iconRadius * 0.90f
            drawLine(tint, Offset(cx - w, cy - h), Offset(cx + w, cy - h), sw, StrokeCap.Round)
            drawLine(tint, Offset(cx - w, cy + h), Offset(cx + w, cy + h), sw, StrokeCap.Round)
            val glass = Path().apply {
                moveTo(cx - w * 0.78f, cy - h)
                lineTo(cx + w * 0.78f, cy - h)
                lineTo(cx + w * 0.14f, cy)
                lineTo(cx + w * 0.78f, cy + h)
                lineTo(cx - w * 0.78f, cy + h)
                lineTo(cx - w * 0.14f, cy)
                close()
            }
            drawPath(glass, tint, style = Stroke(sw * 0.85f, join = StrokeJoin.Round))
            val sand = Path().apply {
                moveTo(cx - w * 0.48f, cy + h * 0.84f)
                lineTo(cx + w * 0.48f, cy + h * 0.84f)
                lineTo(cx, cy + h * 0.34f)
                close()
            }
            drawPath(sand, tint)
        }

        MedalIconKind.CHESS_PAWN -> {
            val r = iconRadius * 0.88f
            drawCircle(tint, radius = r * 0.34f, center = Offset(cx, cy - r * 0.45f))
            val body = Path().apply {
                moveTo(cx - r * 0.28f, cy - r * 0.14f)
                lineTo(cx + r * 0.28f, cy - r * 0.14f)
                lineTo(cx + r * 0.46f, cy + r * 0.56f)
                lineTo(cx - r * 0.46f, cy + r * 0.56f)
                close()
            }
            drawPath(body, tint)
            drawRoundRect(
                color = tint,
                topLeft = Offset(cx - r * 0.62f, cy + r * 0.60f),
                size = Size(r * 1.24f, r * 0.24f),
                cornerRadius = CornerRadius(r * 0.12f, r * 0.12f)
            )
        }

        MedalIconKind.ROUTE_MOVES -> {
            val r = iconRadius * 0.85f
            val p1 = Offset(cx - r * 0.65f, cy + r * 0.55f)
            val p2 = Offset(cx - r * 0.12f, cy - r * 0.48f)
            val p3 = Offset(cx + r * 0.65f, cy + r * 0.12f)
            drawLine(tint, p1, p2, strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawLine(tint, p2, p3, strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            drawCircle(tint, radius = r * 0.20f, center = p1)
            drawCircle(tint, radius = r * 0.20f, center = p2)
            drawCircle(tint, radius = r * 0.26f, center = p3)
        }

        MedalIconKind.CENTURION -> {
            val r = iconRadius * 0.86f
            val crown = Path().apply {
                moveTo(cx - r * 0.72f, cy + r * 0.52f)
                lineTo(cx - r * 0.78f, cy - r * 0.34f)
                lineTo(cx - r * 0.34f, cy + r * 0.02f)
                lineTo(cx, cy - r * 0.68f)
                lineTo(cx + r * 0.34f, cy + r * 0.02f)
                lineTo(cx + r * 0.78f, cy - r * 0.34f)
                lineTo(cx + r * 0.72f, cy + r * 0.52f)
                close()
            }
            drawPath(crown, tint, style = Stroke(sw, join = StrokeJoin.Round))
            drawLine(tint, Offset(cx - r * 0.66f, cy + r * 0.76f), Offset(cx + r * 0.66f, cy + r * 0.76f), sw, StrokeCap.Round)
        }

        MedalIconKind.VICTORY_CUP -> {
            val r = iconRadius * 0.88f
            val cup = Path().apply {
                moveTo(cx - r * 0.62f, cy - r * 0.68f)
                lineTo(cx + r * 0.62f, cy - r * 0.68f)
                lineTo(cx + r * 0.42f, cy + r * 0.12f)
                quadraticTo(cx, cy + r * 0.36f, cx - r * 0.42f, cy + r * 0.12f)
                close()
            }
            drawPath(cup, tint)
            drawLine(tint, Offset(cx, cy + r * 0.18f), Offset(cx, cy + r * 0.64f), sw * 1.15f, StrokeCap.Round)
            drawRoundRect(
                color = tint,
                topLeft = Offset(cx - r * 0.48f, cy + r * 0.62f),
                size = Size(r * 0.96f, r * 0.22f),
                cornerRadius = CornerRadius(r * 0.11f, r * 0.11f)
            )
            drawArc(
                color = tint,
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.88f, cy - r * 0.52f),
                size = Size(r * 0.40f, r * 0.48f),
                style = Stroke(sw * 0.8f, cap = StrokeCap.Round)
            )
            drawArc(
                color = tint,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx + r * 0.48f, cy - r * 0.52f),
                size = Size(r * 0.40f, r * 0.48f),
                style = Stroke(sw * 0.8f, cap = StrokeCap.Round)
            )
        }

        MedalIconKind.STREAK_FLAME -> {
            val r = iconRadius * 0.92f
            val flame = Path().apply {
                moveTo(cx + r * 0.05f, cy - r * 0.86f)
                quadraticTo(cx + r * 0.72f, cy - r * 0.15f, cx + r * 0.52f, cy + r * 0.46f)
                quadraticTo(cx + r * 0.25f, cy + r * 0.84f, cx, cy + r * 0.84f)
                quadraticTo(cx - r * 0.58f, cy + r * 0.78f, cx - r * 0.56f, cy + r * 0.22f)
                quadraticTo(cx - r * 0.52f, cy - r * 0.24f, cx - r * 0.14f, cy - r * 0.42f)
                quadraticTo(cx - r * 0.18f, cy - r * 0.08f, cx + r * 0.04f, cy - r * 0.22f)
                quadraticTo(cx + r * 0.18f, cy - r * 0.50f, cx + r * 0.05f, cy - r * 0.86f)
                close()
            }
            drawPath(flame, tint)
        }

        MedalIconKind.ELO_SHIELD -> {
            val r = iconRadius * 0.88f
            val shield = Path().apply {
                moveTo(cx, cy - r * 0.82f)
                lineTo(cx + r * 0.72f, cy - r * 0.48f)
                lineTo(cx + r * 0.62f, cy + r * 0.24f)
                lineTo(cx, cy + r * 0.82f)
                lineTo(cx - r * 0.62f, cy + r * 0.24f)
                lineTo(cx - r * 0.72f, cy - r * 0.48f)
                close()
            }
            drawPath(shield, tint, style = Stroke(sw, join = StrokeJoin.Round))
            val chev = Path().apply {
                moveTo(cx - r * 0.36f, cy + r * 0.14f)
                lineTo(cx, cy - r * 0.24f)
                lineTo(cx + r * 0.36f, cy + r * 0.14f)
            }
            drawPath(chev, tint, style = Stroke(sw * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        MedalIconKind.SHIELD_CLEAN -> {
            val r = iconRadius * 0.88f
            val shield = Path().apply {
                moveTo(cx, cy - r * 0.80f)
                lineTo(cx + r * 0.68f, cy - r * 0.48f)
                lineTo(cx + r * 0.58f, cy + r * 0.24f)
                lineTo(cx, cy + r * 0.80f)
                lineTo(cx - r * 0.58f, cy + r * 0.24f)
                lineTo(cx - r * 0.68f, cy - r * 0.48f)
                close()
            }
            drawPath(shield, tint, style = Stroke(sw, join = StrokeJoin.Round))
            val check = Path().apply {
                moveTo(cx - r * 0.32f, cy + r * 0.02f)
                lineTo(cx - r * 0.06f, cy + r * 0.28f)
                lineTo(cx + r * 0.38f, cy - r * 0.22f)
            }
            drawPath(check, tint, style = Stroke(sw * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        MedalIconKind.CUBE_3D -> {
            val r = iconRadius * 0.84f
            val top = Offset(cx, cy - r * 0.85f)
            val leftTop = Offset(cx - r * 0.74f, cy - r * 0.42f)
            val rightTop = Offset(cx + r * 0.74f, cy - r * 0.42f)
            val mid = Offset(cx, cy + r * 0.02f)
            val leftBot = Offset(cx - r * 0.74f, cy + r * 0.44f)
            val rightBot = Offset(cx + r * 0.74f, cy + r * 0.44f)
            val bot = Offset(cx, cy + r * 0.86f)

            val outline = Path().apply {
                moveTo(top.x, top.y)
                lineTo(rightTop.x, rightTop.y)
                lineTo(rightBot.x, rightBot.y)
                lineTo(bot.x, bot.y)
                lineTo(leftBot.x, leftBot.y)
                lineTo(leftTop.x, leftTop.y)
                close()
            }
            drawPath(outline, tint, style = Stroke(sw, join = StrokeJoin.Round))
            drawLine(tint, leftTop, mid, sw * 0.85f, StrokeCap.Round)
            drawLine(tint, rightTop, mid, sw * 0.85f, StrokeCap.Round)
            drawLine(tint, mid, bot, sw * 0.85f, StrokeCap.Round)
        }

        MedalIconKind.GLOBE_ARENA -> {
            val r = iconRadius * 0.84f
            drawCircle(tint, radius = r, center = Offset(cx, cy), style = Stroke(sw))
            drawLine(tint, Offset(cx - r, cy), Offset(cx + r, cy), sw * 0.8f)
            drawOval(
                color = tint,
                topLeft = Offset(cx - r * 0.46f, cy - r),
                size = Size(r * 0.92f, r * 2f),
                style = Stroke(sw * 0.8f)
            )
        }
    }
}

@Composable
fun ProfileLevelAndAchievementsSection(
    backdrop: Backdrop,
    settingsManager: SoundAndSettingsManager,
    progression: PlayerProgressionSnapshot,
    accentColor: Color,
    fontFamily: FontFamily,
    lowProcessorAmoledMode: Boolean,
    nothingLightMode: Boolean,
    onSelectMedal: (AchievementMedalProgress) -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val cardRadius = if (lowProcessorAmoledMode) 20.dp else 24.dp
    val reduceMotion = LocalReduceAnimations.current

    var filterMode by remember { mutableIntStateOf(0) } // 0 = All, 1 = Unlocked, 2 = Locked
    var showAllMedals by remember { mutableStateOf(false) }

    Spacer(modifier = Modifier.height(18.dp))
    LiquidSectionLabel(text = "LEVEL & PROGRESSION", fontFamily = fontFamily)

    val animatedXpFraction by animateFloatAsState(
        targetValue = progression.levelProgressFraction,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 550, easing = FastOutSlowInEasing),
        label = "xpBarFraction"
    )

    // LEVEL-UP & XP SUMMARY CARD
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
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hexagonal Level Crest Badge
            Box(
                modifier = Modifier.size(62.dp),
                contentAlignment = Alignment.Center
            ) {
                val hexPath = remember { Path() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val cy = h * 0.5f
                    val r = minOf(w, h) * 0.46f
                    hexPath.reset()
                    for (i in 0 until 6) {
                        val a = (-90.0 + i * 60.0) * (PI / 180.0)
                        val px = cx + (cos(a) * r).toFloat()
                        val py = cy + (sin(a) * r).toFloat()
                        if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                    }
                    hexPath.close()
                    drawPath(
                        path = hexPath,
                        brush = Brush.linearGradient(
                            colors = listOf(accentColor, accentColor.copy(alpha = 0.55f))
                        )
                    )
                    drawPath(
                        path = hexPath,
                        color = Color.White.copy(alpha = 0.45f),
                        style = Stroke(width = 2.2f, join = StrokeJoin.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "LV",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily
                    )
                    Text(
                        text = "${progression.level}",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = fontFamily
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = progression.levelTitle,
                        color = primaryText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .background(accentColor.copy(alpha = 0.22f), RoundedCornerShape(50.dp))
                            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(50.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${progression.totalXp} XP",
                            color = primaryText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamily
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // XP Progress Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            if (lowProcessorAmoledMode && nothingLightMode) Color(0xFFE0E2EC)
                            else Color.White.copy(alpha = 0.12f)
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedXpFraction.coerceAtLeast(0.03f))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(accentColor, Color(0xFF30D158))
                                ),
                                shape = RoundedCornerShape(50.dp)
                            )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${progression.xpInCurrentLevel} / ${progression.xpRequiredForNextLevel} XP to Level ${progression.level + 1}",
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = fontFamily
                    )
                    Text(
                        text = progression.nextLevelTitle,
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = fontFamily,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = if (lowProcessorAmoledMode && nothingLightMode) Color(0xFFF0F1F6)
                    else Color.White.copy(alpha = 0.07f),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Active Play Time: ${ChesseraProgressionEngine.formatPlayDuration(progression.totalPlaySeconds)}",
                color = primaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily
            )
            Text(
                text = "${progression.totalMovesPlayed} Moves",
                color = secondaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = fontFamily
            )
        }
    }

    Spacer(modifier = Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidSectionLabel(
            text = "ACHIEVEMENT MEDALS (${progression.unlockedCount}/${progression.totalMedalsCount})",
            fontFamily = fontFamily
        )
    }

    val filteredMedals = remember(progression.medals, filterMode) {
        val base = when (filterMode) {
            1 -> progression.medals.filter { it.unlocked }
            2 -> progression.medals.filter { !it.unlocked }
            else -> progression.medals.sortedByDescending { if (it.unlocked) 2f else it.fraction }
        }
        base
    }
    val displayedMedals = if (showAllMedals || filteredMedals.size <= 6) {
        filteredMedals
    } else {
        filteredMedals.take(6)
    }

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
            .padding(14.dp)
    ) {
        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(0, "All", progression.totalMedalsCount),
                Triple(1, "Unlocked", progression.unlockedCount),
                Triple(2, "Locked", progression.totalMedalsCount - progression.unlockedCount)
            ).forEach { (id, label, count) ->
                val selected = (filterMode == id)
                Box(
                    modifier = Modifier
                        .liquidBouncyClick(pressedScale = 0.94f) {
                            settingsManager.playClickSound()
                            filterMode = id
                        }
                        .background(
                            color = if (selected) accentColor.copy(alpha = 0.28f)
                            else if (lowProcessorAmoledMode && nothingLightMode) Color(0xFFECEEF5)
                            else Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(50.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) accentColor else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "$label ($count)",
                        color = primaryText,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = fontFamily
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (displayedMedals.isEmpty()) {
            Text(
                text = if (filterMode == 1) {
                    "Play a match or stay active for 1 minute to unlock your first medal."
                } else {
                    "All medals unlocked."
                },
                color = secondaryText,
                fontSize = 12.5.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            )
        } else {
            val rows = displayedMedals.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { rowMedals ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowMedals.forEach { medal ->
                            AchievementMedalGridTile(
                                medal = medal,
                                accentColor = accentColor,
                                fontFamily = fontFamily,
                                lowProcessorAmoledMode = lowProcessorAmoledMode,
                                nothingLightMode = nothingLightMode,
                                onClick = {
                                    settingsManager.playClickSound()
                                    onSelectMedal(medal)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowMedals.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (filteredMedals.size > 6) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.97f) {
                        settingsManager.playClickSound()
                        showAllMedals = !showAllMedals
                    }
                    .background(
                        color = if (lowProcessorAmoledMode && nothingLightMode) Color(0xFFEBEDF4)
                        else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (showAllMedals) "Show Less" else "View All ${filteredMedals.size} Medals",
                    color = primaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }
        }
    }
}

@Composable
private fun AchievementMedalGridTile(
    medal: AchievementMedalProgress,
    accentColor: Color,
    fontFamily: FontFamily,
    lowProcessorAmoledMode: Boolean,
    nothingLightMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val tileBg = when {
        medal.unlocked && lowProcessorAmoledMode && nothingLightMode -> Color(0xFFF4F5FA)
        medal.unlocked -> medal.tier.ringPrimary.copy(alpha = 0.10f)
        lowProcessorAmoledMode && nothingLightMode -> Color(0xFFEEEEF4)
        else -> Color.White.copy(alpha = 0.05f)
    }
    val tileBorder = when {
        medal.unlocked -> medal.tier.ringPrimary.copy(alpha = 0.52f)
        lowProcessorAmoledMode && nothingLightMode -> Color(0xFFD6D8E4)
        else -> Color.White.copy(alpha = 0.12f)
    }

    Column(
        modifier = modifier
            .liquidBouncyClick(pressedScale = 0.93f, highlightCornerRadius = 16.dp, onClick = onClick)
            .background(tileBg, RoundedCornerShape(16.dp))
            .border(1.dp, tileBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CollectibleAchievementMedalBadge(
            tier = medal.tier,
            iconKind = medal.iconKind,
            unlocked = medal.unlocked,
            size = 64.dp,
            lowProcessorAmoledMode = lowProcessorAmoledMode,
            nothingLightMode = nothingLightMode
        )

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = medal.name,
            color = if (medal.unlocked) primaryText else secondaryText,
            fontSize = 11.sp,
            fontWeight = if (medal.unlocked) FontWeight.Bold else FontWeight.SemiBold,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2,
            lineHeight = 13.5.sp,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(5.dp))

        if (medal.unlocked) {
            Text(
                text = "+${medal.xpReward} XP",
                color = if (lowProcessorAmoledMode && nothingLightMode) Color(0xFF15803D) else Color(0xFF30D158),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                maxLines = 1
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(medal.fraction.coerceAtLeast(0.05f))
                        .background(accentColor, RoundedCornerShape(50.dp))
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = medal.progressText,
                color = secondaryText,
                fontSize = 9.5.sp,
                fontFamily = fontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AchievementMedalDetailDialog(
    backdrop: Backdrop,
    medal: AchievementMedalProgress,
    accentColor: Color,
    fontFamily: FontFamily,
    onDismiss: () -> Unit
) {
    val primaryText = uiPrimaryText()
    val secondaryText = uiSecondaryText()
    val isNothingMinimal = LocalLowProcessorAmoledMode.current
    val isNothingLight = isNothingLightTheme()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .blockBackgroundTouches(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(28.dp),
                    cornerRadius = 28.dp,
                    tintColor = if (medal.unlocked) medal.tier.ringPrimary else accentColor,
                    surfaceAlpha = 0.24f,
                    blurRadius = 26.dp,
                    refractionHeight = 14.dp,
                    refractionAmount = 26.dp,
                    isDarkModal = !isNothingLight
                )
                .background(
                    color = when {
                        isNothingLight -> Color(0xFFF6F6FA)
                        isNothingMinimal -> Color(0xFF15151A)
                        else -> Color(0xFF1A1614).copy(alpha = 0.82f)
                    },
                    shape = RoundedCornerShape(28.dp)
                )
                .border(
                    width = 1.dp,
                    color = if (medal.unlocked) medal.tier.ringPrimary.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(28.dp)
                )
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CollectibleAchievementMedalBadge(
                tier = medal.tier,
                iconKind = medal.iconKind,
                unlocked = medal.unlocked,
                size = 118.dp,
                lowProcessorAmoledMode = isNothingMinimal,
                nothingLightMode = isNothingLight
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .background(medal.tier.ringPrimary.copy(alpha = 0.18f), RoundedCornerShape(50.dp))
                    .border(1.dp, medal.tier.ringPrimary.copy(alpha = 0.6f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${medal.category} • ${medal.tier.label} • +${medal.xpReward} XP",
                    color = primaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = medal.name,
                color = primaryText,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = medal.description,
                color = secondaryText,
                fontSize = 13.5.sp,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(medal.fraction.coerceAtLeast(0.04f))
                        .background(
                            color = if (medal.unlocked) Color(0xFF30D158) else accentColor,
                            shape = RoundedCornerShape(50.dp)
                        )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = medal.progressText,
                color = if (medal.unlocked) Color(0xFF30D158) else primaryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = fontFamily
            )

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBouncyClick(pressedScale = 0.96f, onClick = onDismiss)
                    .background(
                        color = if (isNothingMinimal) Color(0xFFD71921) else Color(0xFF0A84FF),
                        shape = RoundedCornerShape(14.dp)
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

@Composable
fun AchievementUnlockBannerOverlay(
    backdrop: Backdrop,
    toast: AchievementToastBanner?,
    accentColor: Color,
    fontFamily: FontFamily,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (toast == null) return
    val animProgress = remember { Animatable(0f) }
    val reduceMotion = LocalReduceAnimations.current

    LaunchedEffect(toast) {
        animProgress.snapTo(0f)
        animProgress.animateTo(1f, tween(if (reduceMotion) 100 else 280, easing = FastOutSlowInEasing))
        kotlinx.coroutines.delay(3000L)
        animProgress.animateTo(0f, tween(if (reduceMotion) 80 else 240, easing = FastOutSlowInEasing))
        onDismiss()
    }

    val tint = toast.tier?.ringPrimary ?: if (toast.isLevelUp) Color(0xFF30D158) else accentColor
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp, start = 18.dp, end = 18.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    val p = animProgress.value
                    alpha = p
                    translationY = (1f - p) * -28f
                    val s = 0.94f + 0.06f * p
                    scaleX = s
                    scaleY = s
                }
                .liquidBouncyClick(pressedScale = 0.96f, onClick = onDismiss)
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(50.dp),
                    cornerRadius = 50.dp,
                    tintColor = tint,
                    surfaceAlpha = 0.28f,
                    blurRadius = 18.dp,
                    refractionHeight = 12.dp,
                    refractionAmount = 22.dp
                )
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (toast.tier != null) {
                CollectibleAchievementMedalBadge(
                    tier = toast.tier,
                    iconKind = toast.iconKind ?: MedalIconKind.VICTORY_CUP,
                    unlocked = true,
                    size = 34.dp,
                    lowProcessorAmoledMode = LocalLowProcessorAmoledMode.current,
                    nothingLightMode = isNothingLightTheme()
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(tint, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "LV",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = fontFamily
                    )
                }
            }
            Column {
                Text(
                    text = toast.title,
                    color = uiPrimaryText(),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = toast.subtitle,
                    color = uiSecondaryText(),
                    fontSize = 11.sp,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
