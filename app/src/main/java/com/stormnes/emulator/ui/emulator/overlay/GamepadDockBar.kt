@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormnes.emulator.ui.emulator.overlay

import android.content.Context
import android.os.Vibrator
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.SystemOverlayProfile
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

internal val STORM_HOTKEY_DOCK_BG = Color(0xEB0B0F1A)
internal val STORM_HOTKEY_CRIMSON = Color(0xFFEF4444)
internal val STORM_HOTKEY_REWIND_RING = STORM_HOTKEY_CRIMSON

internal data class DockActionCallbacks(
    val onOpenMenu: () -> Unit,
    val onRewindTap: () -> Unit,
    val onToggleFastForward: () -> Unit,
    val onQuickSave: () -> Unit,
    val onQuickLoad: () -> Unit,
    val onTakeScreenshot: () -> Unit,
    val onFdsNextDisk: (() -> Unit)? = null,
    val onFdsFlipSide: (() -> Unit)? = null,
    val onFdsEjectInsert: (() -> Unit)? = null,
    val onToggleZapperPadMode: (() -> Unit)? = null,
    val onZapperReload: (() -> Unit)? = null,
    val onCoinSlotTap: ((Int) -> Unit)? = null,
    val onServiceTap: (() -> Unit)? = null,
    val onPc10KeyPulse: ((Int) -> Unit)? = null,
    val onPlayer1StartPulse: (() -> Unit)? = null,
    val onPlayer2StartPulse: (() -> Unit)? = null,
    val onSelectFastForwardSpeed: ((Float) -> Unit)? = null,
    val onSelectRewindSpeed: ((Float) -> Unit)? = null,
    val onSetFastForward: ((Boolean) -> Unit)? = null,
    val onSetRewind: ((Boolean) -> Unit)? = null,
)

private data class FloatingBtnSpec(
    val id: QuickActionId,
    val visible: Boolean,
    val iconKey: String,
    val fallbackIcon: ImageVector,
    val contentDesc: String,
    val center: Offset,
    val radius: Float,
    val accent: Color,
    val active: Boolean,
    val onAction: () -> Unit,
)

private data class OrderedHotkeySpec(
    val key: String,
    val fallbackIcon: ImageVector,
    val contentDesc: String,
    val accent: Color,
    val active: Boolean,
    val onClick: () -> Unit,
)

internal fun computePortraitControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
    system: ConsoleSystem,
): Float? = listOfNotNull(
    if (profile.showDpad) rects.dpadCenter.y - rects.dpadRadius else null,
    if (profile.showABButtons) rects.btnBCenter.y - rects.btnBRadius else null,
    if (profile.showABButtons) rects.btnACenter.y - rects.btnARadius else null,
    if (profile.showTurboButtons) rects.turboBCenter.y - rects.turboBRadius else null,
    if (profile.showTurboButtons) rects.turboACenter.y - rects.turboARadius else null,
    if (profile.showRightStick) rects.rightStickCenter.y - rects.rightStickRadius else null,
    if (meta.showStartButton) rects.startCenter.y - rects.startH * 0.5f else null,
    if (meta.showSelectButton) rects.selectCenter.y - rects.selectH * 0.5f else null,
    if (meta.showPlatActions && meta.leftActionBit != 0 && (meta.isFloatingHotkeys || system != ConsoleSystem.FDS)) rects.shoulderLCenter.y - rects.shoulderLH * 0.5f else null,
    if (meta.showPlatActions && meta.rightActionBit != 0 && meta.isFloatingHotkeys) rects.shoulderRCenter.y - rects.shoulderRH * 0.5f else null,
).minOrNull()

internal fun computeLeftWingControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
    system: ConsoleSystem,
): Float? = if (profile.swapDpadAndStick) {
    computeAbSideControlsTopPx(profile, meta, rects)
} else {
    computeDpadSideControlsTopPx(profile, meta, rects, system)
}

internal fun computeRightWingControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
    system: ConsoleSystem = ConsoleSystem.NES,
): Float? = if (profile.swapDpadAndStick) {
    computeDpadSideControlsTopPx(profile, meta, rects, system)
} else {
    computeAbSideControlsTopPx(profile, meta, rects)
}

private fun computeDpadSideControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
    system: ConsoleSystem,
): Float? = listOfNotNull(
    if (profile.showDpad) rects.dpadCenter.y - rects.dpadRadius else null,
    if (meta.showSelectButton) rects.selectCenter.y - rects.selectH * 0.5f else null,
    if (meta.showPlatActions && meta.leftActionBit != 0 && (system == ConsoleSystem.FAMICOM || meta.isArcadeSystem)) rects.shoulderLCenter.y - rects.shoulderLH * 0.5f else null,
).minOrNull()

private fun computeAbSideControlsTopPx(
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    rects: ResolvedControlRects,
): Float? = listOfNotNull(
    if (profile.showTurboButtons) rects.turboBCenter.y - rects.turboBRadius else null,
    if (profile.showTurboButtons) rects.turboACenter.y - rects.turboARadius else null,
    if (profile.showABButtons) rects.btnBCenter.y - rects.btnBRadius else null,
    if (profile.showABButtons) rects.btnACenter.y - rects.btnARadius else null,
    if (profile.showRightStick) rects.rightStickCenter.y - rects.rightStickRadius else null,
    if (meta.showStartButton) rects.startCenter.y - rects.startH * 0.5f else null,
    if (meta.showPlatActions && meta.rightActionBit != 0 && meta.isFloatingHotkeys) rects.shoulderRCenter.y - rects.shoulderRH * 0.5f else null,
).minOrNull()

private fun buildOrderedHotkeys(
    context: Context,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    fastForwardActive: Boolean,
    rewindActive: Boolean,
    glow: Color,
    vibrator: Vibrator?,
    actions: DockActionCallbacks,
): List<OrderedHotkeySpec> {
    if (profile.effectiveHotkeyPlacement() == "minimal") {
        return listOf(
            OrderedHotkeySpec("MENU", Icons.Filled.Menu, context.getString(R.string.a11y_hotkey_menu), Color.White, false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                actions.onOpenMenu()
            },
        )
    }
    val showQuick = profile.showQuickStrip
    return profile.normalizedHotkeyOrder().mapNotNull { key ->
        when (key) {
            "MENU" -> if (profile.showMenuBtn || !showQuick) OrderedHotkeySpec("MENU", Icons.Filled.Menu, context.getString(R.string.a11y_hotkey_menu), Color.White, false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onOpenMenu()
            } else null
            "QUICK_SAVE" -> if (showQuick && profile.showQuickSaveBtn) OrderedHotkeySpec("QUICK_SAVE", Icons.Filled.Save, context.getString(R.string.a11y_hotkey_save), Color(0xFF38BDF8), false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onQuickSave()
            } else null
            "QUICK_LOAD" -> if (showQuick && profile.showQuickLoadBtn) OrderedHotkeySpec("QUICK_LOAD", Icons.Filled.Upload, context.getString(R.string.a11y_hotkey_load), Color(0xFFA855F7), false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onQuickLoad()
            } else null
            "FAST_FORWARD" -> if (showQuick && profile.showFastForwardBtn) OrderedHotkeySpec("FAST_FORWARD", Icons.Filled.FastForward, context.getString(R.string.a11y_hotkey_ff), STORM_HOTKEY_CRIMSON, fastForwardActive) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onToggleFastForward()
            } else null
            "REWIND" -> if (showQuick && profile.showRewindBtn) OrderedHotkeySpec("REWIND", Icons.Filled.History, context.getString(R.string.a11y_hotkey_rewind), Color(0xFFA855F7), rewindActive) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onRewindTap()
            } else null
            "SCREENSHOT" -> if (showQuick && profile.showScreenshotBtn) OrderedHotkeySpec("SCREENSHOT", Icons.Filled.CameraAlt, context.getString(R.string.a11y_hotkey_screenshot), Color(0xFF00E5FF), false) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); actions.onTakeScreenshot()
            } else null
            "STICK_TOGGLE" -> if (showQuick && profile.showStickToggleBtn) {
                val curMode = profile.effectiveLeftControlMode(system)
                val stickIcon = when (curMode) {
                    2 -> Icons.Filled.ControlCamera
                    1 -> Icons.Filled.SportsEsports
                    else -> Icons.Filled.Gamepad
                }
                val isHighlighted = if (meta.isArcadeSystem) curMode == 2 else curMode != 0
                OrderedHotkeySpec("STICK_TOGGLE", stickIcon, context.getString(R.string.a11y_hotkey_mode), STORM_HOTKEY_CRIMSON, isHighlighted) {
                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                    val nextMode = profile.nextLeftControlMode(system)
                    NesPrefs.updateOverlayProfile(system) {
                        it.copy(leftControlMode = nextMode, useAnalogStick = meta.isArcadeSystem || nextMode != 0)
                    }
                    val toastRes = if (meta.isArcadeSystem) {
                        if (nextMode == 2) R.string.overlay_left_mode_arcade_floating else R.string.overlay_left_mode_arcade_lever
                    } else {
                        when (nextMode) {
                            1 -> R.string.overlay_left_mode_stick
                            2 -> R.string.overlay_left_mode_floating
                            else -> R.string.overlay_left_mode_dpad
                        }
                    }
                    Toast.makeText(context, context.getString(toastRes), Toast.LENGTH_SHORT).show()
                }
            } else null
            "SWAP_SIDES" -> if (showQuick && profile.showSwapSidesBtn) OrderedHotkeySpec("SWAP_SIDES", Icons.Filled.SwapHoriz, context.getString(R.string.a11y_hotkey_swap), STORM_HOTKEY_CRIMSON, profile.swapDpadAndStick) {
                triggerHapticTick(vibrator, profile.hapticsEnabled); NesPrefs.updateOverlayProfile(system) { it.copy(swapDpadAndStick = !it.swapDpadAndStick) }
            } else null
            else -> null
        }
    }
}

@Composable
internal fun GamepadHotkeysAndDockLayer(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    meta: PlatformLayoutMeta,
    style: NesButtonStyle,
    alpha: Float,
    fastForwardActive: Boolean,
    rewindActive: Boolean,
    effectiveLayout: PlayfieldLayout,
    rects: ResolvedControlRects,
    touchState: GamepadTouchState,
    radialState: FastForwardRadialState,
    rewindRadialState: FastForwardRadialState,
    vibrator: Vibrator?,
    safeLeftPx: Float,
    safeTopPx: Float,
    zapperActive: Boolean,
    zapperPadOverride: Boolean,
    fdsStatus: IntArray?,
    pc10HintVisible: Boolean,
    onTogglePc10Hint: (() -> Unit)?,
    actions: DockActionCallbacks,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val placement = profile.effectiveHotkeyPlacement()
    val hotkeyScale = profile.hotkeyScale.coerceIn(0.75f, 1.50f)
    val rewindGlowActive = rewindActive || rewindRadialState.isOpen
    val orderedHotkeys = remember(context, system, profile, meta, fastForwardActive, rewindGlowActive, style.glow, actions) {
        buildOrderedHotkeys(context, system, profile, meta, fastForwardActive, rewindGlowActive, style.glow, vibrator, actions)
    }
    val hasPlatformControls = hasSystemExtraControls(system, zapperActive)
    val ffGestureMod = Modifier.speedHotkeyGestures(
        radialState = radialState,
        speeds = FAST_FORWARD_RADIAL_SPEEDS,
        vibrator = vibrator,
        hapticsEnabled = profile.hapticsEnabled,
        isActive = fastForwardActive,
        onSetActive = { enabled ->
            if (actions.onSetFastForward != null) actions.onSetFastForward.invoke(enabled)
            else if (enabled != fastForwardActive) actions.onToggleFastForward()
        },
        onSelectSpeed = { mult ->
            actions.onSelectFastForwardSpeed?.invoke(mult)
        },
    )
    val rwGestureMod = Modifier.speedHotkeyGestures(
        radialState = rewindRadialState,
        speeds = REWIND_RADIAL_SPEEDS,
        vibrator = vibrator,
        hapticsEnabled = profile.hapticsEnabled,
        isActive = rewindActive,
        onSetActive = { enabled ->
            if (actions.onSetRewind != null) actions.onSetRewind.invoke(enabled)
            else if (enabled) actions.onRewindTap()
        },
        onSelectSpeed = { mult ->
            actions.onSelectRewindSpeed?.invoke(mult)
        },
    )
    var platformPopupOpen by remember(system) { mutableStateOf(false) }
    LaunchedEffect(hasPlatformControls) {
        if (!hasPlatformControls) platformPopupOpen = false
    }

    val togglePopup: () -> Unit = {
        triggerHapticTick(vibrator, profile.hapticsEnabled)
        val opening = !platformPopupOpen
        if (opening && pc10HintVisible && !effectiveLayout.isLandscape && !effectiveLayout.isStretchMode) {
            onTogglePc10Hint?.invoke()
        }
        platformPopupOpen = opening
    }

    if (placement == "floating") {
        val showAnyQuick = profile.showQuickStrip
        val specs = listOf(
            FloatingBtnSpec(QuickActionId.MENU, profile.showMenuBtn || !showAnyQuick, "MENU", Icons.Filled.Menu, context.getString(R.string.a11y_hotkey_menu), rects.menuCenter, rects.menuRadius * hotkeyScale, Color.White, false, actions.onOpenMenu),
            FloatingBtnSpec(QuickActionId.REWIND, showAnyQuick && profile.showRewindBtn, "REWIND", Icons.Filled.History, context.getString(R.string.a11y_hotkey_rewind), rects.rewindCenter, rects.rewindRadius * hotkeyScale, Color(0xFFA855F7), rewindGlowActive, actions.onRewindTap),
            FloatingBtnSpec(QuickActionId.FAST_FORWARD, showAnyQuick && profile.showFastForwardBtn, "FAST_FORWARD", Icons.Filled.FastForward, context.getString(R.string.a11y_hotkey_ff), rects.fastForwardCenter, rects.fastForwardRadius * hotkeyScale, STORM_HOTKEY_CRIMSON, fastForwardActive, actions.onToggleFastForward),
            FloatingBtnSpec(QuickActionId.QUICK_SAVE, showAnyQuick && profile.showQuickSaveBtn, "QUICK_SAVE", Icons.Filled.Save, context.getString(R.string.a11y_hotkey_save), rects.quickSaveCenter, rects.quickSaveRadius * hotkeyScale, Color(0xFF38BDF8), false, actions.onQuickSave),
            FloatingBtnSpec(QuickActionId.QUICK_LOAD, showAnyQuick && profile.showQuickLoadBtn, "QUICK_LOAD", Icons.Filled.Upload, context.getString(R.string.a11y_hotkey_load), rects.quickLoadCenter, rects.quickLoadRadius * hotkeyScale, Color(0xFFA855F7), false, actions.onQuickLoad),
            FloatingBtnSpec(QuickActionId.SCREENSHOT, showAnyQuick && profile.showScreenshotBtn, "SCREENSHOT", Icons.Filled.CameraAlt, context.getString(R.string.a11y_hotkey_screenshot), rects.screenshotCenter, rects.screenshotRadius * hotkeyScale, Color(0xFF00E5FF), false, actions.onTakeScreenshot),
        )
        specs.forEach { spec ->
            val cb: () -> Unit = { triggerHapticTick(vibrator, profile.hapticsEnabled); spec.onAction() }
            val isFf = spec.id == QuickActionId.FAST_FORWARD
            val isRw = spec.id == QuickActionId.REWIND
            val usesRadialGesture = isFf || isRw
            if (usesRadialGesture) {
                touchState.quickBounds.remove(spec.id)
                touchState.quickCallbacks.remove(spec.id)
            } else {
                touchState.quickCallbacks[spec.id] = cb
            }
            if (spec.visible) {
                FloatingQuickActionButton(
                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[spec.iconKey]) ?: spec.fallbackIcon,
                    center = spec.center, radiusPx = spec.radius, accent = spec.accent,
                    borderGlow = if (isRw) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                    active = spec.active, alpha = alpha, hotkeyStyle = profile.hotkeyStyle,
                    pulseWhenActive = usesRadialGesture,
                    contentDescription = spec.contentDesc,
                    gestureModifier = when {
                        isFf -> ffGestureMod
                        isRw -> rwGestureMod
                        else -> null
                    },
                    onBoundsChanged = { if (!usesRadialGesture) touchState.quickBounds[spec.id] = it },
                    onClick = cb,
                )
            } else touchState.quickBounds.remove(spec.id)
        }
        if (hasPlatformControls) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = with(density) { (safeTopPx + 4f).toDp() }),
                contentAlignment = Alignment.TopCenter,
            ) {
                SystemControlsToggleButton(system, style.glow, platformPopupOpen, profile.hotkeyStyle, onClick = togglePopup, pillMode = true)
            }
            if (platformPopupOpen) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = with(density) { (safeTopPx + 4f).toDp() } + 34.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    PlatformControlsPopupCard(
                        system, profile, fdsStatus, zapperActive, zapperPadOverride, style.glow,
                        pc10HintVisible, onTogglePc10Hint, actions, onDismiss = { platformPopupOpen = false },
                        modifier = Modifier.widthIn(min = 230.dp, max = 280.dp),
                    )
                }
            }
        }
        return
    }

    touchState.quickBounds.clear()
    touchState.quickCallbacks.clear()

    if (!effectiveLayout.isLandscape && !effectiveLayout.isStretchMode) {
        val dock = effectiveLayout.dockBarRect
        val dockW = with(density) { dock.width.toDp() }
        val dockH = with(density) { dock.height.toDp() }
        val swapped = profile.swapDpadAndStick
        val displayHotkeys = (if (swapped) orderedHotkeys.asReversed() else orderedHotkeys).take(8)
        // P1-HK06: Keep Portrait dock strictly 8 circular buttons (no 9th-button overflow)
        val itemCount = displayHotkeys.size.coerceAtLeast(1)
        val availW = (dockW - 16.dp).coerceAtLeast(80.dp)
        val desiredGap = (6.dp * hotkeyScale).coerceIn(4.dp, 8.dp)
        val desiredBtn = (34.dp * hotkeyScale).coerceIn(28.dp, 38.dp)
        val gap = if (itemCount <= 1) {
            0.dp
        } else {
            ((availW - desiredBtn * itemCount) / (itemCount - 1)).coerceIn(4.dp, desiredGap)
        }
        val maxFitBtn = if (itemCount <= 1) availW else (availW - gap * (itemCount - 1)) / itemCount
        val btnSize = if (maxFitBtn >= 28.dp) {
            minOf(desiredBtn, maxFitBtn).coerceIn(28.dp, 38.dp)
        } else {
            maxFitBtn.coerceAtLeast(22.dp)
        }
        val iconSize = (btnSize * 0.53f).coerceIn(13.dp, 21.dp)

        Box(
            modifier = Modifier
                .offset { IntOffset(dock.left.roundToInt(), dock.top.roundToInt()) }
                .size(dockW, dockH)
                .background(STORM_HOTKEY_DOCK_BG)
                .drawBehind {
                    val strokePx = 0.8.dp.toPx()
                    val hairline = STORM_HOTKEY_CRIMSON.copy(alpha = 0.28f)
                    drawLine(hairline, Offset(0f, strokePx * 0.5f), Offset(size.width, strokePx * 0.5f), strokePx)
                    drawLine(hairline, Offset(0f, size.height - strokePx * 0.5f), Offset(size.width, size.height - strokePx * 0.5f), strokePx)
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            ) {
                displayHotkeys.forEach { item ->
                    val isFf = item.key == "FAST_FORWARD"
                    val isRw = item.key == "REWIND"
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[item.key]) ?: item.fallbackIcon,
                        accent = item.accent,
                        borderGlow = if (isRw) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                        active = item.active,
                        onClick = item.onClick, sizeDp = btnSize, iconSizeDp = iconSize, hotkeyStyle = profile.hotkeyStyle,
                        pulseWhenActive = isFf || isRw,
                        contentDescription = item.contentDesc,
                        gestureModifier = when {
                            isFf -> ffGestureMod
                            isRw -> rwGestureMod
                            else -> null
                        },
                    )
                }
            }
        }
    } else if (effectiveLayout.hasSideWings) {
        val lw = effectiveLayout.leftWingRect
        val rw = effectiveLayout.rightWingRect
        val lwDp = with(density) { lw.width.toDp() }
        val rwDp = with(density) { rw.width.toDp() }
        val topOffsetPx = with(density) { 4.dp.toPx() }
        val gap8Px = with(density) { 12.dp.toPx() }
        val leftControlsTopPx = computeLeftWingControlsTopPx(profile, meta, rects, system) ?: lw.bottom
        val rightControlsTopPx = computeRightWingControlsTopPx(profile, meta, rects, system) ?: rw.bottom
        val minWingClearancePx = with(density) { 36.dp.toPx() }
        val leftMaxHeightDp = with(density) { ((leftControlsTopPx - gap8Px).coerceAtLeast(lw.top + topOffsetPx + minWingClearancePx) - (lw.top + topOffsetPx)).coerceAtLeast(36f).toDp() }
        val rightMaxHeightDp = with(density) { ((rightControlsTopPx - gap8Px).coerceAtLeast(rw.top + topOffsetPx + minWingClearancePx) - (rw.top + topOffsetPx)).coerceAtLeast(36f).toDp() }

        val swapped = profile.swapDpadAndStick
        val splitIdx = (orderedHotkeys.size + 1) / 2
        val dpadWingHotkeys = orderedHotkeys.take(splitIdx)
        val abWingHotkeys = orderedHotkeys.drop(splitIdx)
        val leftHotkeys = if (swapped) abWingHotkeys else dpadWingHotkeys
        val rightHotkeys = if (swapped) dpadWingHotkeys else abWingHotkeys
        val wingHotkeyStyle = profile.hotkeyStyle
        val spacingDp = 6.dp
        val sharedWingW = minOf((lwDp - 6.dp).coerceAtLeast(78.dp), (rwDp - 6.dp).coerceAtLeast(78.dp))
        val dpadWingReservedDp = if (hasPlatformControls) 32.dp else 0.dp
        val leftReservedDp = if (swapped) 0.dp else dpadWingReservedDp
        val rightReservedDp = if (swapped) dpadWingReservedDp else 0.dp
        val sharedGridMaxH = minOf((leftMaxHeightDp - leftReservedDp).coerceAtLeast(36.dp), (rightMaxHeightDp - rightReservedDp).coerceAtLeast(36.dp))
        val maxRows = maxOf(if (leftHotkeys.size > 2) (leftHotkeys.size + 1) / 2 else 1, if (rightHotkeys.size > 2) (rightHotkeys.size + 1) / 2 else 1)
        val maxCols = if (leftHotkeys.size >= 2 || rightHotkeys.size >= 2) 2 else 1
        // E250: Landscape wing hotkeys >= 46dp base (>= 1.5x larger than crushed 24-28dp, SNES 1.4.7+ golden size)
        val desiredBtnDp = (46.dp * hotkeyScale).coerceIn(38.dp, 54.dp)
        val fitW = ((sharedWingW - spacingDp * (maxCols - 1)) / maxCols.toFloat()).coerceAtLeast(36.dp)
        val fitH = ((sharedGridMaxH - spacingDp * (maxRows - 1)) / maxRows.toFloat()).coerceAtLeast(34.dp)
        val symmetricBtnDp = minOf(desiredBtnDp, fitW, fitH).coerceIn(34.dp, 54.dp)

        @Composable
        fun LandscapeWingColumn(wingRect: Rect, wingWidthDp: Dp, maxHeightDp: Dp, items: List<OrderedHotkeySpec>, isDpadSide: Boolean, isLeftWing: Boolean) {
            val rows = if (items.isEmpty()) 0 else if (items.size > 2) (items.size + 1) / 2 else 1
            val gridH = if (rows == 0) 0.dp else symmetricBtnDp * rows + spacingDp * (rows - 1)
            val remainingAfterGrid = maxHeightDp - gridH - (if (items.isNotEmpty()) 4.dp else 0.dp)
            Column(
                modifier = Modifier.offset { IntOffset(wingRect.left.roundToInt(), (wingRect.top + topOffsetPx).roundToInt()) }.width(wingWidthDp).heightIn(max = maxHeightDp).clipToBounds().padding(horizontal = 4.dp),
                horizontalAlignment = if (isLeftWing) Alignment.Start else Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (items.isNotEmpty()) LandscapeWingHotkeysGrid(items, profile, style.glow, wingHotkeyStyle, symmetricBtnDp, spacingDp, ffGestureMod, rwGestureMod)
                if (isDpadSide && hasPlatformControls && remainingAfterGrid >= 30.dp) {
                    SystemControlsToggleButton(system, style.glow, platformPopupOpen, wingHotkeyStyle, onClick = togglePopup, pillMode = true)
                }
            }
        }

        LandscapeWingColumn(lw, lwDp, leftMaxHeightDp, leftHotkeys, isDpadSide = !swapped, isLeftWing = true)
        LandscapeWingColumn(rw, rwDp, rightMaxHeightDp, rightHotkeys, isDpadSide = swapped, isLeftWing = false)
    } else {
        val handle = effectiveLayout.edgeHandleRect
        val hx = if (handle != Rect.Zero) handle.left.roundToInt() else safeLeftPx.roundToInt()
        val hy = if (handle != Rect.Zero) handle.top.roundToInt() else safeTopPx.roundToInt()
        val btnSize = (34.dp * hotkeyScale.coerceIn(0.80f, 1.25f)).coerceIn(28.dp, 42.dp)
        val iconSize = (btnSize * 0.52f).coerceIn(14.dp, 22.dp)
        val swapped = profile.swapDpadAndStick
        val displayHotkeys = (if (swapped) orderedHotkeys.asReversed() else orderedHotkeys).take(8)
        FlowRow(
            modifier = Modifier.offset { IntOffset(hx, hy) }.alpha(0.82f),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (swapped && hasPlatformControls) {
                SystemControlsToggleButton(
                    system = system, borderGlow = style.glow, expanded = platformPopupOpen,
                    hotkeyStyle = profile.hotkeyStyle, onClick = togglePopup,
                    pillMode = false, sizeDp = btnSize, iconSizeDp = iconSize,
                )
            }
            displayHotkeys.forEach { item ->
                val isFf = item.key == "FAST_FORWARD"
                val isRw = item.key == "REWIND"
                StormDrawerIconButton(
                    icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[item.key]) ?: item.fallbackIcon,
                    accent = item.accent,
                    borderGlow = if (isRw) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                    active = item.active,
                    onClick = item.onClick, sizeDp = btnSize, iconSizeDp = iconSize, hotkeyStyle = profile.hotkeyStyle,
                    pulseWhenActive = isFf || isRw,
                    contentDescription = item.contentDesc,
                    gestureModifier = when {
                        isFf -> ffGestureMod
                        isRw -> rwGestureMod
                        else -> null
                    },
                )
            }
            if (!swapped && hasPlatformControls) {
                SystemControlsToggleButton(
                    system = system, borderGlow = style.glow, expanded = platformPopupOpen,
                    hotkeyStyle = profile.hotkeyStyle, onClick = togglePopup,
                    pillMode = false, sizeDp = btnSize, iconSizeDp = iconSize,
                )
            }
        }
    }

    if (platformPopupOpen && hasPlatformControls) {
        if (!effectiveLayout.isLandscape && !effectiveLayout.isStretchMode) {
            val deck = effectiveLayout.controlsDeckRect
            val controlsTopPx = computePortraitControlsTopPx(profile, meta, rects, system) ?: deck.bottom
            val deckWDp = with(density) { deck.width.toDp() }
            val popupW = (deckWDp - 16.dp).coerceIn(220.dp, 300.dp)
            val topPx = effectiveLayout.dockBarRect.bottom + with(density) { 6.dp.toPx() }
            val maxHPx = (controlsTopPx - with(density) { 8.dp.toPx() } - topPx).coerceAtLeast(with(density) { 72.dp.toPx() })
            val leftPx = deck.center.x - with(density) { popupW.toPx() } * 0.5f
            PlatformControlsPopupCard(
                system, profile, fdsStatus, zapperActive, zapperPadOverride, style.glow,
                pc10HintVisible, onTogglePc10Hint, actions, onDismiss = { platformPopupOpen = false },
                modifier = Modifier.offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }.width(popupW).heightIn(max = with(density) { maxHPx.toDp() }),
            )
        } else if (effectiveLayout.hasSideWings) {
            val gameW = with(density) { effectiveLayout.gameRect.width.toDp() }
            val popupW = (gameW - 16.dp).coerceIn(224.dp, 276.dp)
            val leftPx = effectiveLayout.gameRect.center.x - with(density) { popupW.toPx() } * 0.5f
            val topPx = maxOf(safeTopPx + with(density) { 8.dp.toPx() }, with(density) { 12.dp.toPx() })
            PlatformControlsPopupCard(
                system, profile, fdsStatus, zapperActive, zapperPadOverride, style.glow,
                pc10HintVisible, onTogglePc10Hint, actions, onDismiss = { platformPopupOpen = false },
                modifier = Modifier.offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }.width(popupW),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = with(density) { safeTopPx.toDp() } + 44.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                PlatformControlsPopupCard(
                    system, profile, fdsStatus, zapperActive, zapperPadOverride, style.glow,
                    pc10HintVisible, onTogglePc10Hint, actions, onDismiss = { platformPopupOpen = false },
                    modifier = Modifier.widthIn(min = 230.dp, max = 280.dp),
                )
            }
        }
    }
}

@Composable
private fun LandscapeWingHotkeysGrid(
    items: List<OrderedHotkeySpec>,
    profile: SystemOverlayProfile,
    glow: Color,
    hotkeyStyle: String,
    btnSizeDp: Dp,
    spacingDp: Dp,
    ffGestureMod: Modifier,
    rwGestureMod: Modifier,
) {
    if (items.isEmpty()) return
    val cols = if (items.size > 2) 2 else items.size.coerceAtLeast(1)
    val iconSize = (btnSizeDp * 0.52f).coerceIn(14.dp, 26.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacingDp),
    ) {
        items.chunked(cols).forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacingDp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                rowItems.forEach { item ->
                    val isFf = item.key == "FAST_FORWARD"
                    val isRw = item.key == "REWIND"
                    Box(modifier = Modifier.size(btnSizeDp).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        StormDrawerIconButton(
                            icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[item.key]) ?: item.fallbackIcon,
                            accent = item.accent,
                            borderGlow = if (isRw) STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                            active = item.active,
                            onClick = item.onClick, sizeDp = btnSizeDp, iconSizeDp = iconSize, hotkeyStyle = hotkeyStyle,
                            pulseWhenActive = isFf || isRw,
                            contentDescription = item.contentDesc,
                            gestureModifier = when {
                                isFf -> ffGestureMod
                                isRw -> rwGestureMod
                                else -> null
                            },
                        )
                    }
                }
            }
        }
    }
}
