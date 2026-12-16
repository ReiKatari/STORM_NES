package com.stormnes.emulator.ui.emulator.overlay

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInteropFilter
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.RightStickMapping
import com.stormnes.emulator.model.SystemOverlayProfile
import ru.stormgames.nes.NativeCore
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

internal fun resolveVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}.getOrNull()

internal fun triggerHapticTick(vibrator: Vibrator?, enabled: Boolean) {
    if (!enabled || vibrator == null) return
    runCatching {
        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(14L, 90))
        }
    }
}

internal class GamepadTouchState {
    var activeTouchMask by mutableIntStateOf(0)
    var activeTurboMask by mutableIntStateOf(0)
    val touchMaskProvider: () -> Int = { activeTouchMask }
    val turboMaskProvider: () -> Int = { activeTurboMask }

    val pointerButtons: MutableMap<Int, Int> = mutableMapOf()
    val pointerTurboButtons: MutableMap<Int, Int> = mutableMapOf()
    val quickBounds: SnapshotStateMap<QuickActionId, Rect> = mutableStateMapOf()
    val pointerQuickButtons: MutableMap<Int, QuickActionId> = mutableMapOf()
    val quickCallbacks: MutableMap<QuickActionId, () -> Unit> = mutableMapOf()

    var stickDx by mutableFloatStateOf(0f)
    var stickDy by mutableFloatStateOf(0f)
    var stickPointerId by mutableIntStateOf(-1)
    var floatingStickOrigin by mutableStateOf<Offset?>(null)
    val stickDxProvider: () -> Float = { stickDx }
    val stickDyProvider: () -> Float = { stickDy }

    var rightStickDx by mutableFloatStateOf(0f)
    var rightStickDy by mutableFloatStateOf(0f)
    var rightStickPointerId by mutableIntStateOf(-1)
    var rightStickHotkeyDir by mutableIntStateOf(0)
    val rightStickDxProvider: () -> Float = { rightStickDx }
    val rightStickDyProvider: () -> Float = { rightStickDy }
}

@Composable
internal fun rememberGamepadTouchState(): GamepadTouchState = remember { GamepadTouchState() }

private fun angleTo8WayMask(angleDeg: Double, rightBit: Int, downBit: Int, leftBit: Int, upBit: Int): Int {
    return when {
        angleDeg >= 337.5 || angleDeg < 22.5 -> rightBit
        angleDeg < 67.5 -> rightBit or downBit
        angleDeg < 112.5 -> downBit
        angleDeg < 157.5 -> downBit or leftBit
        angleDeg < 202.5 -> leftBit
        angleDeg < 247.5 -> leftBit or upBit
        angleDeg < 292.5 -> upBit
        else -> upBit or rightBit
    }
}

internal fun resolveDirectionalMask(
    dx: Float,
    dy: Float,
    dpadRadius: Float,
    useAnalogOrArcade: Boolean,
): Int {
    val dist = hypot(dx, dy)
    if (useAnalogOrArcade) {
        val deadzone = dpadRadius * 0.14f
        if (dist < deadzone) return 0
        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        if (angle < 0.0) angle += 360.0
        return angleTo8WayMask(
            angleDeg = angle,
            rightBit = NativeCore.KEY_RIGHT,
            downBit = NativeCore.KEY_DOWN,
            leftBit = NativeCore.KEY_LEFT,
            upBit = NativeCore.KEY_UP,
        )
    }
    val dead = dpadRadius * 0.22f
    var mask = 0
    if (dx < -dead) mask = mask or NativeCore.KEY_LEFT
    if (dx > dead) mask = mask or NativeCore.KEY_RIGHT
    if (dy < -dead) mask = mask or NativeCore.KEY_UP
    if (dy > dead) mask = mask or NativeCore.KEY_DOWN
    return mask
}

private fun clampStickDisplacement(dx: Float, dy: Float, radius: Float): Pair<Float, Float> {
    val maxTravel = radius * 0.44f
    val dist = hypot(dx, dy)
    return if (dist > maxTravel && dist > 0.001f) {
        val s = maxTravel / dist
        (dx * s) to (dy * s)
    } else {
        dx to dy
    }
}

private fun isInsideCircleArea(pt: Offset, center: Offset, radius: Float, multiplier: Float): Boolean {
    val dx = pt.x - center.x
    val dy = pt.y - center.y
    val hitR = radius * multiplier
    return dx * dx + dy * dy <= hitR * hitR
}

internal fun resolveNonDpadMaskAt(
    pt: Offset,
    rects: ResolvedControlRects,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
): Int {
    fun distSqTo(c: Offset): Float {
        val cx = pt.x - c.x
        val cy = pt.y - c.y
        return cx * cx + cy * cy
    }
    if (profile.showABButtons) {
        val hitR2A = (rects.btnARadius * 1.16f) * (rects.btnARadius * 1.16f)
        val hitR2B = (rects.btnBRadius * 1.16f) * (rects.btnBRadius * 1.16f)
        val dA = distSqTo(rects.btnACenter)
        val dB = distSqTo(rects.btnBCenter)
        if (dA <= hitR2A && dB <= hitR2B) {
            return if (dA <= dB) NativeCore.KEY_A else NativeCore.KEY_B
        }
        if (dA <= hitR2A) return NativeCore.KEY_A
        if (dB <= hitR2B) return NativeCore.KEY_B
    }
    fun insideRect(c: Offset, rw: Float, rh: Float): Boolean {
        return abs(pt.x - c.x) <= rw * 0.60f && abs(pt.y - c.y) <= rh * 0.85f
    }
    if (meta.showSelectButton && insideRect(rects.selectCenter, rects.selectW, rects.selectH)) {
        return meta.selectKeyBit
    }
    if (meta.showStartButton && insideRect(rects.startCenter, rects.startW, rects.startH)) {
        return meta.startKeyBit
    }
    if (meta.showPlatActions && meta.leftActionBit != 0 &&
        insideRect(rects.shoulderLCenter, rects.shoulderLW, rects.shoulderLH)
    ) {
        return meta.leftActionBit
    }
    if (meta.showPlatActions && meta.rightActionBit != 0 &&
        insideRect(rects.shoulderRCenter, rects.shoulderRW, rects.shoulderRH)
    ) {
        return meta.rightActionBit
    }
    return 0
}

private fun resolveTurboMaskAt(
    pt: Offset,
    rects: ResolvedControlRects,
    profile: SystemOverlayProfile,
): Int {
    if (!profile.showTurboButtons) return 0
    if (isInsideCircleArea(pt, rects.turboACenter, rects.turboARadius, 1.24f)) return NativeCore.KEY_A
    if (isInsideCircleArea(pt, rects.turboBCenter, rects.turboBRadius, 1.24f)) return NativeCore.KEY_B
    return 0
}

internal fun isInFloatingStickZone(
    pt: Offset,
    canvasWidthPx: Float,
    swapDpadAndStick: Boolean,
    isLandscape: Boolean,
    isStretchMode: Boolean,
    dockBarBottomPx: Float,
): Boolean {
    val halfOk = if (!swapDpadAndStick) pt.x < canvasWidthPx * 0.5f else pt.x >= canvasWidthPx * 0.5f
    val portraitDeckOk = isLandscape || isStretchMode || pt.y >= dockBarBottomPx
    return halfOk && portraitDeckOk
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.gamepadTouchDispatcher(
    state: GamepadTouchState,
    rects: ResolvedControlRects,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    effectiveLayout: PlayfieldLayout,
    hideGameplayControls: Boolean,
    vibrator: Vibrator?,
    onKeyMaskChanged: (Int) -> Unit,
    onTurboMaskChanged: (Int) -> Unit,
    onToggleFastForward: () -> Unit,
    onRewindTap: () -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onMicChanged: ((Boolean) -> Unit)?,
): Modifier {
    val curRects by rememberUpdatedState(rects)
    val curSystem by rememberUpdatedState(system)
    val curProfile by rememberUpdatedState(profile)
    val curMeta by rememberUpdatedState(meta)
    val curLayout by rememberUpdatedState(effectiveLayout)
    val curHide by rememberUpdatedState(hideGameplayControls)
    val curKeyMaskCb by rememberUpdatedState(onKeyMaskChanged)
    val curTurboMaskCb by rememberUpdatedState(onTurboMaskChanged)
    val curFfCb by rememberUpdatedState(onToggleFastForward)
    val curRewCb by rememberUpdatedState(onRewindTap)
    val curQsCb by rememberUpdatedState(onQuickSave)
    val curQlCb by rememberUpdatedState(onQuickLoad)
    val curMicCb by rememberUpdatedState(onMicChanged)

    return this.pointerInteropFilter { ev ->
        val r = curRects
        val prof = curProfile
        val m = curMeta
        val sys = curSystem
        val hide = curHide
        val layout = curLayout
        val leftMode = prof.effectiveLeftControlMode(sys)
        val isFloatingMode = leftMode == 2
        val useAnalogOrArcade = leftMode != 0 || m.isArcadeSystem

        fun resolveRightStickMasks(dx: Float, dy: Float): Pair<Int, Int> {
            val dist = hypot(dx, dy)
            val deadzone = r.rightStickRadius * 0.18f
            if (dist < deadzone) {
                state.rightStickHotkeyDir = 0
                return 0 to 0
            }
            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
            if (angle < 0.0) angle += 360.0
            val leftBit = if (m.leftActionBit != 0) m.leftActionBit else NativeCore.KEY_A
            val upBit = if (m.rightActionBit != 0) m.rightActionBit else NativeCore.KEY_B
            return when (m.rightStickMapping) {
                RightStickMapping.DPAD ->
                    angleTo8WayMask(angle, NativeCore.KEY_RIGHT, NativeCore.KEY_DOWN, NativeCore.KEY_LEFT, NativeCore.KEY_UP) to 0
                RightStickMapping.AB_LR ->
                    angleTo8WayMask(angle, NativeCore.KEY_A, NativeCore.KEY_B, leftBit, upBit) to 0
                RightStickMapping.TURBO_AB ->
                    0 to angleTo8WayMask(angle, NativeCore.KEY_A, NativeCore.KEY_B, leftBit, upBit)
                RightStickMapping.HOTKEYS -> {
                    val activateThreshold = r.rightStickRadius * 0.50f
                    val releaseThreshold = r.rightStickRadius * 0.24f
                    if (dist < releaseThreshold) {
                        state.rightStickHotkeyDir = 0
                    } else if (dist >= activateThreshold) {
                        val dir = if (abs(dx) >= abs(dy)) {
                            if (dx >= 0f) 1 else 2
                        } else {
                            if (dy < 0f) 3 else 4
                        }
                        if (state.rightStickHotkeyDir != dir) {
                            state.rightStickHotkeyDir = dir
                            triggerHapticTick(vibrator, prof.hapticsEnabled)
                            when (dir) {
                                1 -> curFfCb()
                                2 -> curRewCb()
                                3 -> curQsCb()
                                4 -> curQlCb()
                            }
                        }
                    }
                    0 to 0
                }
            }
        }

        fun dispatchQuickAt(pt: Offset): QuickActionId? {
            for ((id, rect) in state.quickBounds) {
                if (rect.contains(pt)) {
                    state.quickCallbacks[id]?.invoke()
                    return id
                }
            }
            return null
        }

        val action = ev.actionMasked
        val idx = ev.actionIndex
        var changed = false
        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val pid = ev.getPointerId(idx)
                val pt = Offset(ev.getX(idx), ev.getY(idx))
                val quickId = dispatchQuickAt(pt)
                if (quickId != null) {
                    state.pointerQuickButtons[pid] = quickId
                } else if (!hide) {
                    if (isFloatingMode) {
                        if (state.rightStickPointerId == -1 && prof.showRightStick && isInsideCircleArea(pt, r.rightStickCenter, r.rightStickRadius, 1.25f)) {
                            state.rightStickPointerId = pid
                            val dx = pt.x - r.rightStickCenter.x
                            val dy = pt.y - r.rightStickCenter.y
                            val (rx, ry) = clampStickDisplacement(dx, dy, r.rightStickRadius)
                            state.rightStickDx = rx
                            state.rightStickDy = ry
                            val (rm, rtm) = resolveRightStickMasks(dx, dy)
                            if (rm != 0) state.pointerButtons[pid] = rm
                            if (rtm != 0) state.pointerTurboButtons[pid] = rtm
                            changed = true
                        } else {
                            val mask = resolveNonDpadMaskAt(pt, r, prof, m)
                            if (mask != 0) {
                                state.pointerButtons[pid] = mask
                                changed = true
                            } else {
                                val tMask = resolveTurboMaskAt(pt, r, prof)
                                if (tMask != 0) {
                                    state.pointerTurboButtons[pid] = tMask
                                    changed = true
                                } else if (
                                    state.stickPointerId == -1 &&
                                    prof.showDpad &&
                                    isInFloatingStickZone(
                                        pt = pt,
                                        canvasWidthPx = layout.containerW.toFloat(),
                                        swapDpadAndStick = prof.swapDpadAndStick,
                                        isLandscape = layout.isLandscape,
                                        isStretchMode = layout.isStretchMode,
                                        dockBarBottomPx = layout.dockBarRect.bottom,
                                    )
                                ) {
                                    state.stickPointerId = pid
                                    state.floatingStickOrigin = pt
                                    state.stickDx = 0f
                                    state.stickDy = 0f
                                    state.pointerButtons[pid] = 0
                                    changed = true
                                }
                            }
                        }
                    } else if (state.stickPointerId == -1 && prof.showDpad && isInsideCircleArea(pt, r.dpadCenter, r.dpadRadius, 1.25f)) {
                        state.stickPointerId = pid
                        state.floatingStickOrigin = null
                        val dx = pt.x - r.dpadCenter.x
                        val dy = pt.y - r.dpadCenter.y
                        val (sx, sy) = clampStickDisplacement(dx, dy, r.dpadRadius)
                        state.stickDx = sx
                        state.stickDy = sy
                        state.pointerButtons[pid] = resolveDirectionalMask(dx, dy, r.dpadRadius, useAnalogOrArcade)
                        changed = true
                    } else if (state.rightStickPointerId == -1 && prof.showRightStick && isInsideCircleArea(pt, r.rightStickCenter, r.rightStickRadius, 1.25f)) {
                        state.rightStickPointerId = pid
                        val dx = pt.x - r.rightStickCenter.x
                        val dy = pt.y - r.rightStickCenter.y
                        val (rx, ry) = clampStickDisplacement(dx, dy, r.rightStickRadius)
                        state.rightStickDx = rx
                        state.rightStickDy = ry
                        val (rm, rtm) = resolveRightStickMasks(dx, dy)
                        if (rm != 0) state.pointerButtons[pid] = rm
                        if (rtm != 0) state.pointerTurboButtons[pid] = rtm
                        changed = true
                    } else {
                        val mask = resolveNonDpadMaskAt(pt, r, prof, m)
                        if (mask != 0) {
                            state.pointerButtons[pid] = mask
                            changed = true
                        } else {
                            val tMask = resolveTurboMaskAt(pt, r, prof)
                            if (tMask != 0) {
                                state.pointerTurboButtons[pid] = tMask
                                changed = true
                            }
                        }
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until ev.pointerCount) {
                    val pid = ev.getPointerId(i)
                    if (pid in state.pointerQuickButtons || hide) continue
                    val pt = Offset(ev.getX(i), ev.getY(i))
                    if (pid == state.stickPointerId) {
                        val stickOrigin = if (isFloatingMode) (state.floatingStickOrigin ?: r.dpadCenter) else r.dpadCenter
                        val dx = pt.x - stickOrigin.x
                        val dy = pt.y - stickOrigin.y
                        if (useAnalogOrArcade || (prof.showDpad && isInsideCircleArea(pt, r.dpadCenter, r.dpadRadius, 1.32f))) {
                            val (sx, sy) = clampStickDisplacement(dx, dy, r.dpadRadius)
                            state.stickDx = sx
                            state.stickDy = sy
                            val mask = resolveDirectionalMask(dx, dy, r.dpadRadius, useAnalogOrArcade)
                            if (mask != (state.pointerButtons[pid] ?: 0)) {
                                state.pointerButtons[pid] = mask
                                changed = true
                            }
                        } else {
                            state.stickPointerId = -1
                            state.floatingStickOrigin = null
                            state.stickDx = 0f
                            state.stickDy = 0f
                            val mask = resolveNonDpadMaskAt(pt, r, prof, m)
                            if (mask != (state.pointerButtons[pid] ?: 0)) {
                                if (mask == 0) state.pointerButtons.remove(pid) else state.pointerButtons[pid] = mask
                                changed = true
                            }
                        }
                    } else if (pid == state.rightStickPointerId) {
                        val dx = pt.x - r.rightStickCenter.x
                        val dy = pt.y - r.rightStickCenter.y
                        val (rx, ry) = clampStickDisplacement(dx, dy, r.rightStickRadius)
                        state.rightStickDx = rx
                        state.rightStickDy = ry
                        val (rm, rtm) = resolveRightStickMasks(dx, dy)
                        if (rm != (state.pointerButtons[pid] ?: 0)) {
                            if (rm == 0) state.pointerButtons.remove(pid) else state.pointerButtons[pid] = rm
                            changed = true
                        }
                        if (rtm != (state.pointerTurboButtons[pid] ?: 0)) {
                            if (rtm == 0) state.pointerTurboButtons.remove(pid) else state.pointerTurboButtons[pid] = rtm
                            changed = true
                        }
                    } else if (!isFloatingMode && state.stickPointerId == -1 && prof.showDpad && isInsideCircleArea(pt, r.dpadCenter, r.dpadRadius, 1.25f)) {
                        state.stickPointerId = pid
                        val dx = pt.x - r.dpadCenter.x
                        val dy = pt.y - r.dpadCenter.y
                        val (sx, sy) = clampStickDisplacement(dx, dy, r.dpadRadius)
                        state.stickDx = sx
                        state.stickDy = sy
                        val mask = resolveDirectionalMask(dx, dy, r.dpadRadius, useAnalogOrArcade)
                        if (mask != (state.pointerButtons[pid] ?: 0)) {
                            state.pointerButtons[pid] = mask
                            changed = true
                        }
                    } else {
                        val mask = resolveNonDpadMaskAt(pt, r, prof, m)
                        if (mask != (state.pointerButtons[pid] ?: 0)) {
                            if (mask == 0) state.pointerButtons.remove(pid) else state.pointerButtons[pid] = mask
                            changed = true
                        }
                        val tMask = if (mask == 0) resolveTurboMaskAt(pt, r, prof) else 0
                        if (tMask != (state.pointerTurboButtons[pid] ?: 0)) {
                            if (tMask == 0) state.pointerTurboButtons.remove(pid) else state.pointerTurboButtons[pid] = tMask
                            changed = true
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val pid = ev.getPointerId(idx)
                state.pointerQuickButtons.remove(pid)
                if (pid == state.stickPointerId) {
                    state.stickPointerId = -1
                    state.floatingStickOrigin = null
                    state.stickDx = 0f
                    state.stickDy = 0f
                }
                if (pid == state.rightStickPointerId) {
                    state.rightStickPointerId = -1
                    state.rightStickDx = 0f
                    state.rightStickDy = 0f
                    state.rightStickHotkeyDir = 0
                }
                if (state.pointerButtons.remove(pid) != null) changed = true
                if (state.pointerTurboButtons.remove(pid) != null) changed = true
            }
            MotionEvent.ACTION_CANCEL -> {
                state.pointerQuickButtons.clear()
                state.stickPointerId = -1
                state.floatingStickOrigin = null
                state.stickDx = 0f
                state.stickDy = 0f
                state.rightStickPointerId = -1
                state.rightStickDx = 0f
                state.rightStickDy = 0f
                state.rightStickHotkeyDir = 0
                if (state.pointerButtons.isNotEmpty()) {
                    state.pointerButtons.clear()
                    changed = true
                }
                if (state.pointerTurboButtons.isNotEmpty()) {
                    state.pointerTurboButtons.clear()
                    changed = true
                }
            }
        }
        if (changed) {
            var combined = 0
            for (btnMask in state.pointerButtons.values) combined = combined or btnMask
            val prevCombined = state.activeTouchMask
            if (combined != prevCombined) {
                if ((combined and prevCombined.inv()) != 0) {
                    triggerHapticTick(vibrator, prof.hapticsEnabled)
                }
                if (sys == ConsoleSystem.FAMICOM) {
                    val wasMic = (prevCombined and NativeCore.KEY_MIC) != 0
                    val isMic = (combined and NativeCore.KEY_MIC) != 0
                    if (wasMic != isMic) curMicCb?.invoke(isMic)
                }
                state.activeTouchMask = combined
                curKeyMaskCb(combined)
            }
            var combinedTurbo = 0
            for (tMask in state.pointerTurboButtons.values) combinedTurbo = combinedTurbo or tMask
            if (combinedTurbo != state.activeTurboMask) {
                if ((combinedTurbo and state.activeTurboMask.inv()) != 0) {
                    triggerHapticTick(vibrator, prof.hapticsEnabled)
                }
                state.activeTurboMask = combinedTurbo
                curTurboMaskCb(combinedTurbo)
            }
        }
        state.pointerButtons.isNotEmpty() || state.pointerTurboButtons.isNotEmpty() ||
            state.stickPointerId != -1 || state.rightStickPointerId != -1 || state.pointerQuickButtons.isNotEmpty()
    }
}
