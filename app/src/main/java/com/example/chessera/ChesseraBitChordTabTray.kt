package com.example.chessera

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign

private val BITCHORD_PILL_INSET = 4.dp
private val BITCHORD_TAB_VERTICAL_PADDING = 7.dp
private val BITCHORD_PILL_GROW_HEIGHT = 9.dp
private val BITCHORD_GLASS_EDGE_WIDTH = 0.5.dp
private val BITCHORD_GLASS_EDGE_COLOR = Color.White.copy(alpha = 0.12f)
private val BITCHORD_LENS_HEIGHT = 12.dp
private val BITCHORD_LENS_AMOUNT = 14.dp
private val BITCHORD_PILL_SHADOW = Shadow(
    radius = 12.dp,
    offset = DpOffset(0.dp, 2.dp),
    color = Color.Black.copy(alpha = 0.30f)
)
private val BITCHORD_GLASS_SPRING = spring<Float>(dampingRatio = 0.72f, stiffness = 320f)

/**
 * BitChord-inspired lifted Liquid Glass selection pill physics:
 * Under-damped dual-axis lift springs + travel spring + acceleration squash/stretch +
 * smooth glass-to-flat handoff on landing.
 */
@Stable
private class BitChordGlassPillMotion(
    private val scope: CoroutineScope,
    initialIndex: Int
) {
    var position by mutableFloatStateOf(initialIndex.toFloat())
        private set
    var liftX by mutableFloatStateOf(0f)
        private set
    var liftY by mutableFloatStateOf(0f)
        private set
    var material by mutableFloatStateOf(0f)
        private set
    var deviation by mutableFloatStateOf(0f)
        private set
    var glassPresence by mutableFloatStateOf(0f)
        private set
    var isFlat by mutableStateOf(true)
        private set
    var index: Int = initialIndex
        private set
    var stepDp: Float = 0f
    var reduceMotion: Boolean = false

    private var travelPos = initialIndex.toDouble()
    private var travelVel = 0.0
    private var travelTarget = travelPos
    private var travelFrom = travelPos
    private var travelActive = false

    private var lifted = false
    private var liftXPos = 0.0
    private var liftXVel = 0.0
    private var liftYPos = 0.0
    private var liftYVel = 0.0
    private var liftPos = 0.0
    private var liftVel = 0.0

    private var dragging = false
    private var dragTarget = 0.0
    private var dragFollow = 0.0

    private var travelSign = 0.0
    private var travelSignEased = 0.0
    private var handover = 1.0
    private var squash = 0.0
    private val squashModel = BitChordPillSquashModel()
    private var running = false

    fun animateTo(next: Int) {
        if (next == index) return
        if (reduceMotion) {
            snapTo(next)
            return
        }
        index = next
        travelActive = true
        lifted = true
        travelFrom = travelPos
        travelTarget = next.toDouble()
        travelSign = signOfTravel(travelTarget - travelFrom)
        isFlat = false
        start()
    }

    fun snapTo(target: Int) {
        index = target
        travelPos = target.toDouble()
        travelTarget = travelPos
        travelFrom = travelPos
        travelVel = 0.0
        travelActive = false
        dragging = false
        lifted = false
        liftXPos = 0.0; liftXVel = 0.0
        liftYPos = 0.0; liftYVel = 0.0
        liftPos = 0.0; liftVel = 0.0
        handover = 1.0
        squash = 0.0
        squashModel.stop()
        travelSign = 0.0
        travelSignEased = 0.0
        publish()
        isFlat = true
    }

    fun startDrag() {
        dragging = true
        travelActive = false
        lifted = !reduceMotion
        travelSign = 0.0
        dragFollow = travelPos
        dragTarget = travelPos
        travelVel = 0.0
        isFlat = false
        start()
    }

    fun dragTo(pos: Float) {
        if (dragging) dragTarget = pos.toDouble()
    }

    fun release(next: Int) {
        if (!dragging) return
        val from = dragFollow
        dragging = false
        index = next
        if (reduceMotion) {
            snapTo(next)
            return
        }
        travelActive = true
        travelPos = from
        travelVel = 0.0
        travelFrom = from
        travelTarget = next.toDouble()
        travelSign = signOfTravel(travelTarget - travelFrom)
        start()
    }

    fun followExternal(extFraction: Float) {
        if (dragging) return
        travelActive = false
        travelPos = extFraction.toDouble()
        travelTarget = travelPos
        position = extFraction
    }

    private fun start() {
        if (running) return
        running = true
        scope.launch {
            var last = -1L
            try {
                while (true) {
                    val now = withFrameNanos { it }
                    val dt = if (last < 0) 0.0 else (now - last) / 1e9
                    last = now
                    if (!tick(dt, now / 1e9)) break
                }
            } finally {
                running = false
            }
        }
    }

    private fun tick(dt: Double, now: Double): Boolean {
        var travelSettled = true
        if (travelActive) {
            val r = springStep(travelPos, travelVel, travelTarget, dt, TRAVEL_STIFFNESS, TRAVEL_DAMPING)
            travelPos = r.first
            travelVel = r.second
            travelSettled = abs(travelPos - travelTarget) < 0.003 && abs(travelVel) < 0.05
            if (travelSettled) {
                travelPos = travelTarget
                travelVel = 0.0
            }
        }

        if (dragging) {
            dragFollow += if (reduceMotion) {
                dragTarget - dragFollow
            } else {
                (dragTarget - dragFollow) * (1 - exp(-dt / FOLLOW_TAU))
            }
        }

        if (!dragging && (travelSettled || travelProgress() >= HANDOVER_START)) {
            lifted = false
        }
        val liftTarget = if (lifted) 1.0 else 0.0
        stepLift(liftXPos, liftXVel, liftTarget, dt, LIFT_STIFFNESS, LIFT_DAMPING_X).let {
            liftXPos = it.first; liftXVel = it.second
        }
        stepLift(liftYPos, liftYVel, liftTarget, dt, LIFT_STIFFNESS, LIFT_DAMPING_Y).let {
            liftYPos = it.first; liftYVel = it.second
        }
        stepLift(liftPos, liftVel, liftTarget, dt, MATERIAL_STIFFNESS, MATERIAL_DAMPING).let {
            liftPos = it.first; liftVel = it.second
        }
        val liftSettled = !lifted && liftXPos == 0.0 && liftYPos == 0.0 && liftPos == 0.0

        if (travelActive && travelSettled && liftSettled && !dragging) {
            travelActive = false
        }

        val frac = if (dragging) dragFollow else travelPos
        if (stepDp > 0f) {
            if (!squashModel.isTracking) squashModel.start()
            squash = squashModel.track(frac * stepDp, now, dt)
            if (travelSignEased == 0.0) {
                travelSignEased = travelSign
            } else if (travelSignEased != travelSign) {
                travelSignEased += (travelSign - travelSignEased) * (1 - exp(-dt / SIGN_TAU))
                if (abs(travelSign - travelSignEased) < 0.01) travelSignEased = travelSign
            }
            val key = travelSignEased
            if (key != 0.0) squash = squash * (1 - abs(key)) - key * abs(squash)
        }

        val handoverTarget = if (lifted) 0.0 else 1.0
        val tau = if (handoverTarget > handover) HANDOVER_TAU else GLASS_RETURN_TAU
        handover += (handoverTarget - handover) * (1 - exp(-dt / tau))
        if (abs(handoverTarget - handover) < 0.002) handover = handoverTarget

        val settled = !travelActive && !dragging && liftSettled &&
            abs(squash) < 0.0005 && handover >= 1.0
        if (settled) {
            squashModel.stop()
            squash = 0.0
            travelSign = 0.0
            travelSignEased = 0.0
        }
        publish()
        isFlat = settled
        return !settled
    }

    private fun publish() {
        position = (if (dragging) dragFollow else travelPos).toFloat()
        liftX = liftXPos.toFloat()
        liftY = liftYPos.toFloat()
        material = liftPos.coerceIn(0.0, 1.0).toFloat()
        deviation = squash.toFloat()
        glassPresence = (1 - handover).coerceIn(0.0, 1.0).toFloat()
    }

    private fun travelProgress(): Double {
        val span = abs(travelTarget - travelFrom)
        if (span < 1e-6) return 1.0
        return (1 - abs(travelTarget - travelPos) / span).coerceIn(0.0, 1.0)
    }

    private fun signOfTravel(span: Double): Double = if (abs(span) < 1e-6) 0.0 else sign(span)

    fun liveSize(rest: Size, lifted: Size): Size {
        val w = rest.width + (lifted.width - rest.width) * liftX
        val h = rest.height + (lifted.height - rest.height) * liftY
        return Size(w * (1 + deviation), h * (1 - deviation))
    }

    private companion object {
        const val TRAVEL_STIFFNESS = 280.0
        const val TRAVEL_DAMPING = 31.4
        const val LIFT_STIFFNESS = 250.0
        const val LIFT_DAMPING_X = 19.0
        const val LIFT_DAMPING_Y = 22.1
        const val MATERIAL_STIFFNESS = 1000.0
        const val MATERIAL_DAMPING = 63.3
        const val HANDOVER_START = 0.92
        const val HANDOVER_TAU = 0.09
        const val GLASS_RETURN_TAU = 0.05
        const val FOLLOW_TAU = 0.05
        const val SIGN_TAU = 0.25

        fun springStep(
            x: Double,
            vel: Double,
            target: Double,
            dt: Double,
            stiffness: Double,
            damping: Double
        ): Pair<Double, Double> {
            var t = dt
            var px = x
            var pv = vel
            while (t > 0) {
                val step = if (t > 1 / 240.0) 1 / 240.0 else t
                val accel = -stiffness * (px - target) - damping * pv
                pv += accel * step
                px += pv * step
                t -= step
            }
            return px to pv
        }

        fun stepLift(
            x: Double,
            vel: Double,
            target: Double,
            dt: Double,
            stiffness: Double,
            damping: Double
        ): Pair<Double, Double> {
            val r = springStep(x, vel, target, dt, stiffness, damping)
            return if (abs(r.first - target) < 0.0008 && abs(r.second) < 0.01) target to 0.0 else r
        }
    }
}

private class BitChordPillSquashModel {
    private val history = ArrayList<Pair<Double, Double>>()
    var isTracking = false
        private set
    private var value = 0.0

    fun start() {
        history.clear()
        value = 0.0
        isTracking = true
    }

    fun stop() {
        isTracking = false
        history.clear()
        value = 0.0
    }

    fun track(x: Double, now: Double, dt: Double): Double {
        if (!isTracking) return value
        history.add(x to now)
        val cutoff = now - SAMPLE_WINDOW
        history.removeAll { it.second < cutoff }
        val raw = (averageAcceleration() * SENSITIVITY).coerceIn(-MAX_DEFORMATION, MAX_DEFORMATION)
        val ease = (dt / RESPONSE_TIME).coerceIn(0.0, 1.0)
        value += (raw - value) * ease
        return value
    }

    private fun averageAcceleration(): Double {
        if (history.size < 3) return 0.0
        val velocities = ArrayList<Pair<Double, Double>>(history.size)
        for (i in 1 until history.size) {
            val dt = history[i].second - history[i - 1].second
            if (dt <= 0) continue
            velocities.add(
                (history[i].first - history[i - 1].first) / dt to
                    (history[i].second + history[i - 1].second) / 2
            )
        }
        if (velocities.size < 2) return 0.0
        var total = 0.0
        var count = 0
        for (i in 1 until velocities.size) {
            val dt = velocities[i].second - velocities[i - 1].second
            if (dt <= 0) continue
            total += (velocities[i].first - velocities[i - 1].first) / dt
            count++
        }
        return if (count == 0) 0.0 else total / count
    }

    private companion object {
        const val SAMPLE_WINDOW = 0.3
        const val SENSITIVITY = 0.00007
        const val MAX_DEFORMATION = 0.12
        const val RESPONSE_TIME = 0.18
    }
}

private fun Modifier.bitChordPillPlacement(center: () -> Offset, size: () -> Size): Modifier =
    layout { measurable, constraints ->
        val s = size()
        val w = s.width.roundToInt().coerceAtLeast(1)
        val h = s.height.roundToInt().coerceAtLeast(1)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        layout(constraints.minWidth, constraints.minHeight) {
            val c = center()
            placeable.place((c.x - w / 2f).roundToInt(), (c.y - h / 2f).roundToInt())
        }
    }

private fun bitChordRimOf(presence: Float): Float = ((presence - 0.45f) / 0.55f).coerceIn(0f, 1f)

/**
 * Composites the page backdrop, the bar's tint/fill, and the tab icons/labels so the
 * lifted BitChord selection lens refracts everything sitting underneath it.
 */
private class BitChordSelectionPillBackdrop(
    private val page: Backdrop,
    private val tabs: Backdrop,
    private val barTint: Color,
    private val fill: () -> Color
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        with(page) { drawBackdrop(density, coordinates, layerBlock) }
        drawRect(
            color = barTint,
            topLeft = Offset(-size.width, -size.height),
            size = Size(size.width * 3, size.height * 3)
        )
        val color = fill()
        if (color.alpha > 0f) {
            drawRect(
                color = color,
                topLeft = Offset(-size.width, -size.height),
                size = Size(size.width * 3, size.height * 3)
            )
        }
        with(tabs) { drawBackdrop(density, coordinates, layerBlock) }
    }
}

/**
 * BitChord-style Liquid Glass Bottom Tab Tray for Chessera:
 * - Smoked Apple-matched Liquid Glass bar (`vibrancy + blur(8dp) + lens(depthEffect, chromaticAberration)`)
 * - Lifted optical glass selection pill that inflates past the bar, stretches with acceleration,
 *   refracts the tab icons underneath with chromatic aberration, and hands off smoothly to a flat
 *   raised capsule on landing.
 */
@Composable
fun BitChordLiquidGlassTabTray(
    backdrop: Backdrop,
    selectedTab: Int,
    fontFamily: FontFamily,
    bottomInset: Dp,
    externalSwipeFractionProvider: () -> Float? = { null },
    isExternalSwipeActive: Boolean = false,
    onHoldSwipingChanged: (Boolean) -> Unit = {},
    onHoverTick: () -> Unit,
    onTabCommittedOnRelease: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = remember {
        listOf(
            Triple(0, "Play", AppleSymbolView.SYM_PLAY),
            Triple(1, "History", AppleSymbolView.SYM_HISTORY),
            Triple(2, "Profile", AppleSymbolView.SYM_PROFILE),
            Triple(3, "Settings", AppleSymbolView.SYM_GEAR)
        )
    }

    val reduceAnimations = LocalReduceAnimations.current
    val reduceGlass = LocalReduceGlassEffect.current
    val supportsHardwareGlass = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !reduceGlass
    val supportsAgslLens = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !reduceGlass
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val barTintColor = remember { Color(0xFF121212).copy(alpha = 0.40f) }
    val indicatorColor = remember { Color.White.copy(alpha = 0.14f) }

    val coroutineScope = rememberCoroutineScope()
    val pill = remember { BitChordGlassPillMotion(coroutineScope, selectedTab.coerceIn(0, tabs.lastIndex)) }
    pill.reduceMotion = reduceAnimations

    val tabRowBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentOnHoverTick by rememberUpdatedState(onHoverTick)
    val currentOnTabCommitted by rememberUpdatedState(onTabCommittedOnRelease)
    val currentOnHoldChanged by rememberUpdatedState(onHoldSwipingChanged)

    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    var lastHapticTab by remember { mutableIntStateOf(selectedTab) }
    val tabCount = tabs.size
    val gapPx = with(density) { 4.dp.toPx() }
    val tabWidthPx = if (rowSize.width > 0 && tabCount > 0) {
        (rowSize.width - gapPx * (tabCount - 1)) / tabCount
    } else 0f
    val tabStepPx = if (rowSize.width > 0 && tabCount > 0) {
        (rowSize.width + gapPx) / tabCount
    } else 0f
    pill.stepDp = if (density.density > 0f) tabStepPx / density.density else 0f
    val currentTabStepPx by rememberUpdatedState(tabStepPx)

    val padPx = with(density) { BITCHORD_PILL_INSET.toPx() }
    val rowHeightPx = rowSize.height.toFloat()
    val restSize = Size(tabWidthPx, rowHeightPx)
    val liftedHeightPx = rowHeightPx + padPx * 2f + with(density) { BITCHORD_PILL_GROW_HEIGHT.toPx() }
    val liftedSize = if (rowHeightPx > 0f) {
        Size(liftedHeightPx * tabWidthPx / rowHeightPx, liftedHeightPx)
    } else restSize

    val pillCenterInRow: (Float) -> Offset = { pos ->
        Offset(pos * tabStepPx + tabWidthPx / 2f, rowHeightPx / 2f)
    }
    val pillCenterInBar: (Float) -> Offset = { pos ->
        val c = pillCenterInRow(pos)
        Offset(c.x + padPx, c.y + padPx)
    }

    LaunchedEffect(selectedTab) {
        if (!isExternalSwipeActive) {
            pill.animateTo(selectedTab.coerceIn(0, tabs.lastIndex))
        }
        lastHapticTab = selectedTab
    }

    LaunchedEffect(isExternalSwipeActive) {
        if (isExternalSwipeActive) {
            while (true) {
                withFrameNanos {
                    val ext = externalSwipeFractionProvider()
                    if (ext != null) {
                        pill.followExternal(ext.coerceIn(0f, (tabCount - 1).toFloat()))
                    }
                }
            }
        } else {
            pill.animateTo(currentSelectedTab.coerceIn(0, tabs.lastIndex))
        }
    }

    val selectionBackdrop = remember(backdrop, tabRowBackdrop, barTintColor, indicatorColor, supportsAgslLens) {
        BitChordSelectionPillBackdrop(backdrop, tabRowBackdrop, barTintColor) {
            if (!supportsAgslLens) indicatorColor
            else indicatorColor.copy(alpha = indicatorColor.alpha * (1f - pill.material))
        }
    }

    val barGlassModifier = if (supportsHardwareGlass) {
        Modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { pillShape },
                effects = {
                    vibrancy()
                    blur(8.dp.toPx())
                    if (supportsAgslLens) {
                        lens(
                            refractionHeight = 24.dp.toPx(),
                            refractionAmount = 24.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = true
                        )
                    }
                },
                highlight = { Highlight.Default },
                shadow = { Shadow.Default },
                onDrawSurface = {
                    drawRect(color = barTintColor, size = size)
                }
            )
            .border(BITCHORD_GLASS_EDGE_WIDTH, BITCHORD_GLASS_EDGE_COLOR, pillShape)
    } else {
        Modifier
            .clip(pillShape)
            .background(Color(0xFF141418).copy(alpha = 0.78f), pillShape)
            .border(BITCHORD_GLASS_EDGE_WIDTH, BITCHORD_GLASS_EDGE_COLOR, pillShape)
    }

    val showPill = tabWidthPx > 0f && rowHeightPx > 0f

    Box(
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .padding(
                bottom = bottomInset + 10.dp,
                start = 19.dp,
                end = 19.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        // Outer unclipped Box so the lifted BitChord glass lens can grow 9dp past the bar's edges!
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(barGlassModifier)
                    .padding(BITCHORD_PILL_INSET)
            ) {
                // At rest (or when glass lens is off), draw the clean flat raised capsule behind the tabs
                if (showPill && (!supportsHardwareGlass || pill.isFlat)) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .bitChordPillPlacement(
                                center = { pillCenterInRow(pill.position) },
                                size = { pill.liveSize(restSize, liftedSize) }
                            )
                            .background(indicatorColor, pillShape)
                    )
                }

                // Tab icons & labels (recorded into `tabRowBackdrop` so the lifted lens refracts them!)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { rowSize = it }
                        .layerBackdrop(tabRowBackdrop)
                        .pointerInput(tabCount) {
                            var totalDrag = 0f
                            var dragStartIndex = currentSelectedTab
                            var holding = false
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    val step = currentTabStepPx
                                    holding = step > 0f
                                    if (!holding) return@detectHorizontalDragGestures
                                    totalDrag = 0f
                                    dragStartIndex = currentSelectedTab
                                    currentOnHoldChanged(true)
                                    pill.startDrag()
                                },
                                onDragCancel = {
                                    if (holding) {
                                        pill.release(currentSelectedTab)
                                        currentOnHoldChanged(false)
                                    }
                                    holding = false
                                },
                                onDragEnd = {
                                    if (!holding) return@detectHorizontalDragGestures
                                    holding = false
                                    currentOnHoldChanged(false)
                                    val step = currentTabStepPx
                                    val newIndex = if (step > 0f) {
                                        (dragStartIndex + totalDrag / step)
                                            .coerceIn(0f, (tabCount - 1).toFloat())
                                            .roundToInt()
                                    } else currentSelectedTab
                                    pill.release(newIndex)
                                    if (newIndex != currentSelectedTab) {
                                        currentOnTabCommitted(newIndex, false)
                                    }
                                },
                                onHorizontalDrag = { _, delta ->
                                    if (!holding) return@detectHorizontalDragGestures
                                    val step = currentTabStepPx
                                    if (step <= 0f) return@detectHorizontalDragGestures
                                    totalDrag += delta
                                    val frac = (dragStartIndex + totalDrag / step)
                                        .coerceIn(0f, (tabCount - 1).toFloat())
                                    pill.dragTo(frac)
                                    val approxTab = frac.roundToInt()
                                    if (approxTab != lastHapticTab) {
                                        currentOnHoverTick()
                                        lastHapticTab = approxTab
                                    }
                                }
                            )
                        }
                ) {
                    val iconSpec = if (reduceAnimations) snap<Float>() else BITCHORD_GLASS_SPRING
                    tabs.forEach { (idx, label, symbol) ->
                        val isSelected = (idx == selectedTab)
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.08f else 1f,
                            animationSpec = iconSpec,
                            label = "bitChordTabScale"
                        )
                        val textColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.65f)
                        val iconColorInt = if (isSelected) {
                            android.graphics.Color.WHITE
                        } else {
                            android.graphics.Color.argb(166, 255, 255, 255)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (idx != currentSelectedTab) {
                                        pill.animateTo(idx)
                                        currentOnTabCommitted(idx, true)
                                    }
                                }
                                .padding(vertical = BITCHORD_TAB_VERTICAL_PADDING)
                        ) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                            ) {
                                AndroidSymbolIcon(
                                    symbolName = symbol,
                                    size = 22.dp,
                                    iconColor = iconColorInt
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                color = textColor,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontFamily = fontFamily,
                                letterSpacing = 0.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Lifted optical Liquid Glass selection pill drawn ABOVE the bar & tab row while in motion!
            if (showPill && supportsHardwareGlass && !pill.isFlat) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .bitChordPillPlacement(
                            center = { pillCenterInBar(pill.position) },
                            size = { pill.liveSize(restSize, liftedSize) }
                        )
                        .drawBackdrop(
                            backdrop = selectionBackdrop,
                            shape = { pillShape },
                            effects = {
                                if (supportsAgslLens) {
                                    lens(
                                        refractionHeight = BITCHORD_LENS_HEIGHT.toPx() * pill.glassPresence,
                                        refractionAmount = BITCHORD_LENS_AMOUNT.toPx() * pill.material,
                                        chromaticAberration = true
                                    )
                                }
                            },
                            highlight = {
                                val alpha = pill.material * bitChordRimOf(pill.glassPresence)
                                if (alpha > 0f) Highlight.Default.copy(alpha = alpha) else null
                            },
                            shadow = {
                                val alpha = pill.material * bitChordRimOf(pill.glassPresence)
                                if (alpha > 0f) BITCHORD_PILL_SHADOW.copy(alpha = alpha) else null
                            }
                        )
                )
            }
        }
    }
}
