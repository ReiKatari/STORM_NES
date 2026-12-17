package com.stormnes.emulator.ui.emulator.overlay

import android.os.SystemClock
import android.os.Vibrator
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

internal const val SPEED_HOTKEY_HOLD_MS = 260L
internal const val SPEED_HOTKEY_DOUBLE_TAP_MS = 450L

/**
 * Unified 3-gesture state machine for Fast Forward and Rewind hotkeys:
 * - Single short tap (< 260ms) -> Toggle ON / OFF
 * - Press-and-hold (>= 260ms) -> Momentary active while held, OFF on release
 * - Fast double-tap (2nd down <= 450ms after 1st short tap up) -> Restore pre-tap state & open speed radial wheel
 */
internal class SpeedHotkeyGestureController(
    private val isActive: () -> Boolean,
    private val onSetActive: (Boolean) -> Unit,
    private val onOpenRadialMenu: () -> Unit,
    private val onHaptic: () -> Unit = {},
) {
    var isPressed: Boolean = false
        private set

    private var downTimeMs: Long = 0L
    private var lastShortTapUpMs: Long = 0L
    private var preTapActiveState: Boolean = false
    private var holdTriggered: Boolean = false
    private var doubleTapOpened: Boolean = false

    fun isRadialDragging(): Boolean = doubleTapOpened

    fun onPointerDown(nowMs: Long): Boolean {
        val dt = nowMs - lastShortTapUpMs
        if (lastShortTapUpMs > 0L && dt in 0L..SPEED_HOTKEY_DOUBLE_TAP_MS) {
            lastShortTapUpMs = 0L
            isPressed = true
            holdTriggered = false
            doubleTapOpened = true
            onSetActive(preTapActiveState)
            onHaptic()
            onOpenRadialMenu()
            return true
        }
        isPressed = true
        downTimeMs = nowMs
        preTapActiveState = isActive()
        holdTriggered = false
        doubleTapOpened = false
        return false
    }

    fun onHoldThresholdElapsed(): Boolean {
        if (!isPressed || doubleTapOpened || holdTriggered) return false
        holdTriggered = true
        lastShortTapUpMs = 0L
        onSetActive(true)
        onHaptic()
        return true
    }

    fun onPointerUp(nowMs: Long) {
        if (!isPressed) return
        isPressed = false
        if (doubleTapOpened) {
            doubleTapOpened = false
            return
        }
        if (holdTriggered) {
            holdTriggered = false
            lastShortTapUpMs = 0L
            onSetActive(false)
            return
        }
        val elapsed = (nowMs - downTimeMs).coerceAtLeast(0L)
        if (elapsed < SPEED_HOTKEY_HOLD_MS) {
            onSetActive(!preTapActiveState)
            onHaptic()
            lastShortTapUpMs = nowMs
        } else {
            lastShortTapUpMs = 0L
            onSetActive(false)
        }
    }

    fun onPointerCancel() {
        if (!isPressed) return
        isPressed = false
        if (holdTriggered) {
            onSetActive(false)
        }
        holdTriggered = false
        doubleTapOpened = false
    }
}

@Composable
internal fun Modifier.speedHotkeyGestures(
    radialState: FastForwardRadialState,
    speeds: List<FastForwardSpeedOption>,
    vibrator: Vibrator?,
    hapticsEnabled: Boolean,
    isActive: Boolean,
    onSetActive: (Boolean) -> Unit,
    onSelectSpeed: (Float) -> Unit,
): Modifier {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val curActive by rememberUpdatedState(isActive)
    val curSetActive by rememberUpdatedState(onSetActive)
    val curSelectSpeed by rememberUpdatedState(onSelectSpeed)
    val curSpeeds by rememberUpdatedState(speeds)
    val curHaptics by rememberUpdatedState(hapticsEnabled)
    var triggerCenterRoot by remember { mutableStateOf(Offset.Zero) }
    var triggerTopLeftRoot by remember { mutableStateOf(Offset.Zero) }
    val ringRadiusPx = with(density) { 88.dp.toPx() }
    val chipRadiusPx = with(density) { 23.dp.toPx() }
    val safeMarginPx = with(density) { 14.dp.toPx() }
    val deadRadiusPx = with(density) { 30.dp.toPx() }
    val dragActivatePx = with(density) { 18.dp.toPx() }

    val controller = remember(radialState) {
        SpeedHotkeyGestureController(
            isActive = { curActive },
            onSetActive = { enabled -> curSetActive(enabled) },
            onOpenRadialMenu = { radialState.openAt(triggerCenterRoot) },
            onHaptic = { triggerHapticTick(vibrator, curHaptics) },
        )
    }

    return this
        .onGloballyPositioned { coords ->
            val b = coords.boundsInRoot()
            triggerCenterRoot = b.center
            triggerTopLeftRoot = b.topLeft
        }
        .pointerInput(radialState, controller) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val openedRadial = controller.onPointerDown(SystemClock.uptimeMillis())
                var maxDrag = 0f
                val timerJob: Job? = if (!openedRadial) {
                    scope.launch {
                        delay(SPEED_HOTKEY_HOLD_MS)
                        controller.onHoldThresholdElapsed()
                    }
                } else {
                    null
                }
                try {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val change = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull() ?: break
                        val dFromDown = hypot(change.position.x - down.position.x, change.position.y - down.position.y)
                        if (dFromDown > maxDrag) maxDrag = dFromDown
                        if (!change.pressed) {
                            timerJob?.cancel()
                            change.consume()
                            val wasRadialDrag = controller.isRadialDragging()
                            controller.onPointerUp(SystemClock.uptimeMillis())
                            if (wasRadialDrag) {
                                val chosen = radialState.hoveredSector
                                val activeSpeeds = curSpeeds
                                if (maxDrag >= dragActivatePx && chosen in activeSpeeds.indices) {
                                    triggerHapticTick(vibrator, curHaptics)
                                    curSelectSpeed(activeSpeeds[chosen].multiplier)
                                    radialState.close()
                                } else {
                                    radialState.hoveredSector = -1
                                }
                            }
                            break
                        }
                        if (!controller.isRadialDragging() && maxDrag > viewConfiguration.touchSlop * 2.5f) {
                            timerJob?.cancel()
                        } else if (controller.isRadialDragging()) {
                            change.consume()
                            val cw = radialState.containerW.coerceAtLeast(ringRadiusPx * 2.5f)
                            val ch = radialState.containerH.coerceAtLeast(ringRadiusPx * 2.5f)
                            val menuCenter = resolveClampedRadialCenter(radialState.anchorRoot, cw, ch, ringRadiusPx + chipRadiusPx, safeMarginPx)
                            val nextSector = if (maxDrag >= dragActivatePx) {
                                resolveRadialSectorIndex((triggerTopLeftRoot + change.position) - menuCenter, deadRadiusPx, curSpeeds.size) ?: -1
                            } else {
                                -1
                            }
                            if (nextSector != radialState.hoveredSector) {
                                radialState.hoveredSector = nextSector
                                if (nextSector >= 0) triggerHapticTick(vibrator, curHaptics)
                            }
                        }
                    }
                } finally {
                    timerJob?.cancel()
                    controller.onPointerCancel()
                }
            }
        }
}
