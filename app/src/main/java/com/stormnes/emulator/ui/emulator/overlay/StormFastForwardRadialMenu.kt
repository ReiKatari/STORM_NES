package com.stormnes.emulator.ui.emulator.overlay

import android.os.Vibrator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val FAST_FORWARD_UNLIMITED_MULT = 16.0f
private const val RADIAL_LONG_PRESS_MS = 320L

internal data class FastForwardSpeedOption(val multiplier: Float, val label: String, val isUnlimited: Boolean = false)

internal val FAST_FORWARD_RADIAL_SPEEDS: List<FastForwardSpeedOption> = listOf(
    FastForwardSpeedOption(0.5f, "0.5x"), FastForwardSpeedOption(1.0f, "1x"),
    FastForwardSpeedOption(2.0f, "2x"), FastForwardSpeedOption(3.0f, "3x"),
    FastForwardSpeedOption(4.0f, "4x"), FastForwardSpeedOption(5.0f, "5x"),
    FastForwardSpeedOption(6.0f, "6x"), FastForwardSpeedOption(FAST_FORWARD_UNLIMITED_MULT, "MAX", isUnlimited = true),
)

internal val REWIND_RADIAL_SPEEDS: List<FastForwardSpeedOption> = listOf(
    FastForwardSpeedOption(0.5f, "0.5x"), FastForwardSpeedOption(1.0f, "1x"),
    FastForwardSpeedOption(1.5f, "1.5x"), FastForwardSpeedOption(2.0f, "2x"),
    FastForwardSpeedOption(3.0f, "3x"), FastForwardSpeedOption(4.0f, "4x"),
)

internal fun isUnlimitedFastForward(mult: Float): Boolean = mult <= 0f || mult >= 10f

internal fun formatFastForwardLabel(mult: Float, maxLabel: String = "MAX"): String = when {
    isUnlimitedFastForward(mult) -> maxLabel
    abs(mult - 0.5f) < 0.08f -> "0.5x"
    abs(mult - 1.5f) < 0.08f -> "1.5x"
    else -> "${mult.roundToInt().coerceIn(1, 8)}x"
}

internal fun formatRewindSpeedLabel(mult: Float): String = when {
    !mult.isFinite() -> "1x"
    abs(mult - 0.5f) < 0.08f -> "0.5x"
    abs(mult - 1.5f) < 0.08f -> "1.5x"
    else -> "${mult.roundToInt().coerceIn(1, 4)}x"
}

internal fun resolveClampedRadialCenter(
    anchorRoot: Offset,
    containerW: Float,
    containerH: Float,
    outerRadiusPx: Float,
    safeMarginPx: Float,
): Offset {
    val pad = outerRadiusPx + safeMarginPx
    val minX = pad.coerceAtMost(containerW * 0.5f)
    val maxX = (containerW - pad).coerceAtLeast(minX)
    val minY = pad.coerceAtMost(containerH * 0.5f)
    val maxY = (containerH - pad).coerceAtLeast(minY)
    return Offset(anchorRoot.x.coerceIn(minX, maxX), anchorRoot.y.coerceIn(minY, maxY))
}

internal fun resolveRadialSectorOffset(
    center: Offset,
    ringRadiusPx: Float,
    index: Int,
    sectorCount: Int = FAST_FORWARD_RADIAL_SPEEDS.size,
): Offset {
    val rad = Math.toRadians(-90.0 + index * (360.0 / sectorCount.coerceAtLeast(1)))
    return Offset(center.x + (cos(rad) * ringRadiusPx).toFloat(), center.y + (sin(rad) * ringRadiusPx).toFloat())
}

internal fun resolveRadialSectorIndex(
    delta: Offset,
    deadRadiusPx: Float,
    sectorCount: Int = FAST_FORWARD_RADIAL_SPEEDS.size,
): Int? {
    if (hypot(delta.x, delta.y) < deadRadiusPx || sectorCount <= 0) return null
    val stepDeg = 360.0 / sectorCount
    val rawDeg = (Math.toDegrees(atan2(delta.y.toDouble(), delta.x.toDouble())) + 90.0 + 360.0) % 360.0
    return (((rawDeg + stepDeg * 0.5) % 360.0) / stepDeg).toInt().coerceIn(0, sectorCount - 1)
}

internal class FastForwardRadialState {
    var isOpen by mutableStateOf(false)
    var anchorRoot by mutableStateOf(Offset.Zero)
    var hoveredSector by mutableIntStateOf(-1)
    var containerW by mutableStateOf(0f)
    var containerH by mutableStateOf(0f)

    fun openAt(anchor: Offset) { anchorRoot = anchor; hoveredSector = -1; isOpen = true }
    fun close() { isOpen = false; hoveredSector = -1 }
}

@Composable
internal fun rememberFastForwardRadialState(): FastForwardRadialState = remember { FastForwardRadialState() }

@Composable
internal fun Modifier.fastForwardTriggerGestures(
    radialState: FastForwardRadialState,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
    onShortTap: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
): Modifier = radialSpeedTriggerGestures(
    radialState = radialState,
    speeds = FAST_FORWARD_RADIAL_SPEEDS,
    vibrator = vibrator,
    hapticsEnabled = hapticsEnabled,
    onPressStateChanged = null,
    onShortTap = onShortTap,
    onSelectSpeed = onSelectSpeed,
)

@Composable
internal fun Modifier.rewindTriggerGestures(
    radialState: FastForwardRadialState,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
    onPressStateChanged: (Boolean) -> Unit,
    onShortTap: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
): Modifier = radialSpeedTriggerGestures(
    radialState = radialState,
    speeds = REWIND_RADIAL_SPEEDS,
    vibrator = vibrator,
    hapticsEnabled = hapticsEnabled,
    onPressStateChanged = onPressStateChanged,
    onShortTap = onShortTap,
    onSelectSpeed = onSelectSpeed,
)

@Composable
private fun Modifier.radialSpeedTriggerGestures(
    radialState: FastForwardRadialState,
    speeds: List<FastForwardSpeedOption>,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
    onPressStateChanged: ((Boolean) -> Unit)?,
    onShortTap: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
): Modifier {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val curShortTap by rememberUpdatedState(onShortTap)
    val curSelectSpeed by rememberUpdatedState(onSelectSpeed)
    val curPressState by rememberUpdatedState(onPressStateChanged)
    val curHaptics by rememberUpdatedState(hapticsEnabled)
    var triggerCenterRoot by remember { mutableStateOf(Offset.Zero) }
    var triggerTopLeftRoot by remember { mutableStateOf(Offset.Zero) }
    val ringRadiusPx = with(density) { 88.dp.toPx() }
    val chipRadiusPx = with(density) { 23.dp.toPx() }
    val safeMarginPx = with(density) { 14.dp.toPx() }
    val deadRadiusPx = with(density) { 30.dp.toPx() }
    val dragActivatePx = with(density) { 18.dp.toPx() }

    return this
        .onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            triggerCenterRoot = b.center; triggerTopLeftRoot = b.topLeft
        }
        .pointerInput(radialState, speeds) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                curPressState?.invoke(true)
                var openedHere = false
                var maxDrag = 0f
                val timerJob: Job = scope.launch {
                    delay(RADIAL_LONG_PRESS_MS)
                    openedHere = true
                    triggerHapticTick(vibrator, curHaptics)
                    radialState.openAt(triggerCenterRoot)
                }
                try {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val change = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull() ?: break
                        val dFromDown = hypot(change.position.x - down.position.x, change.position.y - down.position.y)
                        if (dFromDown > maxDrag) maxDrag = dFromDown
                        if (!change.pressed) {
                            timerJob.cancel(); change.consume()
                            if (!openedHere) {
                                curShortTap()
                            } else {
                                val chosen = radialState.hoveredSector
                                if (maxDrag >= dragActivatePx && chosen in speeds.indices) {
                                    triggerHapticTick(vibrator, curHaptics)
                                    curSelectSpeed(speeds[chosen].multiplier)
                                    radialState.close()
                                } else {
                                    radialState.hoveredSector = -1
                                }
                            }
                            break
                        }
                        if (!openedHere && maxDrag > viewConfiguration.touchSlop) {
                            timerJob.cancel()
                        } else if (openedHere) {
                            change.consume()
                            val cw = radialState.containerW.coerceAtLeast(ringRadiusPx * 2.5f)
                            val ch = radialState.containerH.coerceAtLeast(ringRadiusPx * 2.5f)
                            val menuCenter = resolveClampedRadialCenter(radialState.anchorRoot, cw, ch, ringRadiusPx + chipRadiusPx, safeMarginPx)
                            val nextSector = if (maxDrag >= dragActivatePx) {
                                resolveRadialSectorIndex((triggerTopLeftRoot + change.position) - menuCenter, deadRadiusPx, speeds.size) ?: -1
                            } else -1
                            if (nextSector != radialState.hoveredSector) {
                                radialState.hoveredSector = nextSector
                                if (nextSector >= 0) triggerHapticTick(vibrator, curHaptics)
                            }
                        }
                    }
                } finally {
                    timerJob.cancel()
                    curPressState?.invoke(false)
                }
            }
        }
}

@Composable
internal fun StormFastForwardRadialMenuOverlay(
    state: FastForwardRadialState,
    currentMultiplier: Float,
    glowColor: Color,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val maxWord = stringResource(R.string.ff_speed_unlimited)
    val titleText = stringResource(R.string.ff_speed_menu_title)
    StormSpeedRadialMenuOverlay(
        state = state,
        speeds = FAST_FORWARD_RADIAL_SPEEDS,
        currentValueLabel = formatFastForwardLabel(currentMultiplier, maxWord),
        hubTitleText = titleText,
        maxWord = maxWord,
        isSelectedOption = { opt ->
            if (opt.isUnlimited) isUnlimitedFastForward(currentMultiplier)
            else abs(currentMultiplier - opt.multiplier) < 0.08f
        },
        primaryGlowColor = glowColor,
        secondaryGlowColor = glowColor,
        vibrator = vibrator,
        hapticsEnabled = hapticsEnabled,
        onSelectSpeed = onSelectSpeed,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun StormRewindRadialMenuOverlay(
    state: FastForwardRadialState,
    currentMultiplier: Float,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val titleText = stringResource(R.string.rewind_speed_menu_title)
    StormSpeedRadialMenuOverlay(
        state = state,
        speeds = REWIND_RADIAL_SPEEDS,
        currentValueLabel = formatRewindSpeedLabel(currentMultiplier),
        hubTitleText = titleText,
        maxWord = "",
        isSelectedOption = { opt -> abs(currentMultiplier - opt.multiplier) < 0.08f },
        primaryGlowColor = Color(0xFFA855F7),
        secondaryGlowColor = Color(0xFF00E5FF),
        vibrator = vibrator,
        hapticsEnabled = hapticsEnabled,
        onSelectSpeed = onSelectSpeed,
        onDismiss = onDismiss,
    )
}

@Composable
private fun StormSpeedRadialMenuOverlay(
    state: FastForwardRadialState,
    speeds: List<FastForwardSpeedOption>,
    currentValueLabel: String,
    hubTitleText: String,
    maxWord: String,
    isSelectedOption: (FastForwardSpeedOption) -> Boolean,
    primaryGlowColor: Color,
    secondaryGlowColor: Color,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val openAnim by animateFloatAsState(if (state.isOpen) 1f else 0f, tween(170), label = "radialSpeedOpen")
    if (!state.isOpen && openAnim <= 0.01f) return
    val density = LocalDensity.current
    val ringRadiusPx = with(density) { 88.dp.toPx() }
    val chipRadiusPx = with(density) { 23.dp.toPx() }
    val safeMarginPx = with(density) { 14.dp.toPx() }
    val hubRadiusPx = with(density) { 36.dp.toPx() }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().alpha(openAnim).background(Color(0x6604070E))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        val cw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val ch = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val center = resolveClampedRadialCenter(state.anchorRoot, cw, ch, ringRadiusPx + chipRadiusPx, safeMarginPx)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerR = (ringRadiusPx + chipRadiusPx + 8f) * (0.85f + 0.15f * openAnim)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xF00B101E), primaryGlowColor.copy(alpha = 0.14f), Color(0xE0090D18), Color.Transparent),
                    center,
                    outerR * 1.12f,
                ),
                outerR * 1.12f,
                center,
            )
            drawCircle(
                Brush.sweepGradient(listOf(primaryGlowColor.copy(alpha = 0.45f), secondaryGlowColor.copy(alpha = 0.50f), primaryGlowColor.copy(alpha = 0.45f)), center),
                ringRadiusPx,
                center,
                style = Stroke(1.8.dp.toPx()),
            )
            if (state.hoveredSector in speeds.indices) {
                drawLine(
                    secondaryGlowColor.copy(alpha = 0.88f),
                    center,
                    resolveRadialSectorOffset(center, ringRadiusPx, state.hoveredSector, speeds.size),
                    2.6.dp.toPx(),
                    StrokeCap.Round,
                )
            }
        }
        Box(
            modifier = Modifier.offset { IntOffset((center.x - hubRadiusPx).roundToInt(), (center.y - hubRadiusPx).roundToInt()) }
                .size(72.dp).graphicsLayer { val s = 0.85f + 0.15f * openAnim; scaleX = s; scaleY = s }
                .clip(CircleShape).background(Color(0xF2111827))
                .border(1.4.dp, Brush.linearGradient(listOf(primaryGlowColor.copy(alpha = 0.82f), secondaryGlowColor.copy(alpha = 0.82f))), CircleShape)
                .clickable { onDismiss() }.padding(3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(currentValueLabel, color = secondaryGlowColor, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                Text(hubTitleText, color = Color(0xFF94A3B8), fontFamily = SpaceGrotesk, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
            }
        }
        speeds.forEachIndexed { idx, opt ->
            val pos = resolveRadialSectorOffset(center, ringRadiusPx * (0.78f + 0.22f * openAnim), idx, speeds.size)
            val isHovered = state.hoveredSector == idx
            val isSelected = isSelectedOption(opt)
            val chipLabel = if (opt.isUnlimited && maxWord.isNotBlank()) maxWord else opt.label
            val chipAccent = if (idx % 2 == 0) primaryGlowColor else secondaryGlowColor
            val chipScale by animateFloatAsState(if (isHovered) 1.18f else if (isSelected) 1.06f else 1.0f, label = "speedChip_$idx")
            Box(
                modifier = Modifier.offset { IntOffset((pos.x - chipRadiusPx).roundToInt(), (pos.y - chipRadiusPx).roundToInt()) }
                    .size(46.dp).graphicsLayer { scaleX = chipScale; scaleY = chipScale }.clip(CircleShape)
                    .background(when { isHovered -> chipAccent; isSelected -> chipAccent.copy(alpha = 0.30f); else -> Color(0xEB151D2E) })
                    .border(if (isHovered || isSelected) 1.8.dp else 1.1.dp, if (isHovered || isSelected) chipAccent else chipAccent.copy(alpha = 0.45f), CircleShape)
                    .clickable { triggerHapticTick(vibrator, hapticsEnabled); onSelectSpeed(opt.multiplier); onDismiss() },
                contentAlignment = Alignment.Center,
            ) {
                Text(chipLabel, color = if (isHovered) Color(0xFF050810) else if (isSelected) chipAccent else Color.White, fontFamily = WatermelonMono, fontSize = if (chipLabel.length >= 4) 10.sp else 11.5.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}
