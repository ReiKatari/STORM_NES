@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormnes.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.CustomControlPos
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.common.StormPlatformDropdown
import com.stormnes.emulator.ui.common.UnifiedBackButton
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.common.stormTopSystemBarPadding
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

internal enum class EditorElement {
    DPAD,
    RIGHT_STICK,
    AB_CLUSTER,
    BTN_A,
    BTN_B,
    TURBO_A,
    TURBO_B,
    SELECT,
    START,
    SHOULDER_L,
    SHOULDER_R,
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    SCREENSHOT,
    MENU,
}

internal fun getControlPos(ctrl: OrientationControlsLayout, el: EditorElement): CustomControlPos = when (el) {
    EditorElement.DPAD -> ctrl.dpadPos
    EditorElement.RIGHT_STICK -> ctrl.rightStickPos
    EditorElement.AB_CLUSTER -> ctrl.abPos
    EditorElement.BTN_A -> ctrl.btnAPos
    EditorElement.BTN_B -> ctrl.btnBPos
    EditorElement.TURBO_A -> ctrl.turboAPos
    EditorElement.TURBO_B -> ctrl.turboBPos
    EditorElement.SELECT -> ctrl.selectPos
    EditorElement.START -> ctrl.startPos
    EditorElement.SHOULDER_L -> ctrl.lPos
    EditorElement.SHOULDER_R -> ctrl.rPos
    EditorElement.REWIND -> ctrl.rewindBtnPos
    EditorElement.FAST_FORWARD -> ctrl.fastForwardBtnPos
    EditorElement.QUICK_SAVE -> ctrl.quickSaveBtnPos
    EditorElement.QUICK_LOAD -> ctrl.quickLoadBtnPos
    EditorElement.SCREENSHOT -> ctrl.screenshotBtnPos
    EditorElement.MENU -> ctrl.menuBtnPos
}

internal fun withControlPos(
    ctrl: OrientationControlsLayout,
    el: EditorElement,
    pos: CustomControlPos,
): OrientationControlsLayout = when (el) {
    EditorElement.DPAD -> ctrl.copy(dpadPos = pos)
    EditorElement.RIGHT_STICK -> ctrl.copy(rightStickPos = pos)
    EditorElement.AB_CLUSTER -> ctrl.copy(abPos = pos)
    EditorElement.BTN_A -> ctrl.copy(btnAPos = pos)
    EditorElement.BTN_B -> ctrl.copy(btnBPos = pos)
    EditorElement.TURBO_A -> ctrl.copy(turboAPos = pos)
    EditorElement.TURBO_B -> ctrl.copy(turboBPos = pos)
    EditorElement.SELECT -> ctrl.copy(selectPos = pos)
    EditorElement.START -> ctrl.copy(startPos = pos)
    EditorElement.SHOULDER_L -> ctrl.copy(lPos = pos)
    EditorElement.SHOULDER_R -> ctrl.copy(rPos = pos)
    EditorElement.REWIND -> ctrl.copy(rewindBtnPos = pos)
    EditorElement.FAST_FORWARD -> ctrl.copy(fastForwardBtnPos = pos)
    EditorElement.QUICK_SAVE -> ctrl.copy(quickSaveBtnPos = pos)
    EditorElement.QUICK_LOAD -> ctrl.copy(quickLoadBtnPos = pos)
    EditorElement.SCREENSHOT -> ctrl.copy(screenshotBtnPos = pos)
    EditorElement.MENU -> ctrl.copy(menuBtnPos = pos)
}

internal fun mirrorPartner(el: EditorElement): EditorElement? = when (el) {
    EditorElement.SELECT -> EditorElement.START
    EditorElement.START -> EditorElement.SELECT
    EditorElement.SHOULDER_L -> EditorElement.SHOULDER_R
    EditorElement.SHOULDER_R -> EditorElement.SHOULDER_L
    EditorElement.BTN_A -> EditorElement.BTN_B
    EditorElement.BTN_B -> EditorElement.BTN_A
    EditorElement.TURBO_A -> EditorElement.TURBO_B
    EditorElement.TURBO_B -> EditorElement.TURBO_A
    EditorElement.DPAD -> EditorElement.AB_CLUSTER
    EditorElement.AB_CLUSTER -> EditorElement.DPAD
    EditorElement.REWIND -> EditorElement.SCREENSHOT
    EditorElement.SCREENSHOT -> EditorElement.REWIND
    EditorElement.FAST_FORWARD -> EditorElement.QUICK_LOAD
    EditorElement.QUICK_LOAD -> EditorElement.FAST_FORWARD
    EditorElement.MENU -> EditorElement.QUICK_SAVE
    EditorElement.QUICK_SAVE -> EditorElement.MENU
    EditorElement.RIGHT_STICK -> null
}

internal fun applyControlMove(
    ctrl: OrientationControlsLayout,
    el: EditorElement,
    pos: CustomControlPos,
    mirrorSymmetry: Boolean,
): OrientationControlsLayout {
    var updated = withControlPos(ctrl, el, pos)
    if (mirrorSymmetry) {
        val partner = mirrorPartner(el)
        if (partner != null) {
            val partnerPos = getControlPos(updated, partner)
            val mirrored = partnerPos.copy(
                xFraction = (1f - pos.xFraction).coerceIn(0.03f, 0.97f),
                yFraction = pos.yFraction.coerceIn(0.05f, 0.95f),
            )
            updated = withControlPos(updated, partner, mirrored)
        }
    }
    return updated
}

internal fun defaultControlPos(
    system: ConsoleSystem,
    isLandscape: Boolean,
    el: EditorElement,
): CustomControlPos {
    val defCtrl = if (isLandscape) {
        OrientationControlsLayout.defaultLandscape(system)
    } else {
        OrientationControlsLayout.defaultPortrait(system)
    }
    return getControlPos(defCtrl, el)
}

internal fun hideControlInProfile(profile: SystemOverlayProfile, el: EditorElement): SystemOverlayProfile = when (el) {
    EditorElement.DPAD -> profile.copy(showDpad = false)
    EditorElement.RIGHT_STICK -> profile.copy(showRightStick = false)
    EditorElement.AB_CLUSTER, EditorElement.BTN_A, EditorElement.BTN_B -> profile.copy(showABButtons = false)
    EditorElement.TURBO_A, EditorElement.TURBO_B -> profile.copy(showTurboButtons = false)
    EditorElement.SELECT, EditorElement.START -> profile.copy(showStartSelect = false)
    EditorElement.SHOULDER_L, EditorElement.SHOULDER_R -> profile.copy(showPlatformActions = false, showShoulders = false)
    EditorElement.REWIND -> profile.copy(showRewindBtn = false)
    EditorElement.FAST_FORWARD -> profile.copy(showFastForwardBtn = false)
    EditorElement.QUICK_SAVE -> profile.copy(showQuickSaveBtn = false)
    EditorElement.QUICK_LOAD -> profile.copy(showQuickLoadBtn = false)
    EditorElement.SCREENSHOT -> profile.copy(showScreenshotBtn = false)
    EditorElement.MENU -> profile.copy(showMenuBtn = false)
}

@Composable
internal fun editorElementLabel(el: EditorElement, profile: SystemOverlayProfile, system: ConsoleSystem = ConsoleSystem.NES): String = when (el) {
    EditorElement.DPAD -> when (profile.effectiveLeftControlMode(system)) {
        1 -> stringResource(if (system.isArcadeSystem) R.string.left_mode_arcade_lever else R.string.layout_stick)
        2 -> stringResource(if (system.isArcadeSystem) R.string.left_mode_arcade_floating else R.string.left_mode_floating)
        else -> stringResource(R.string.layout_dpad)
    }
    EditorElement.RIGHT_STICK -> stringResource(R.string.layout_rstick)
    EditorElement.AB_CLUSTER -> "B / A"
    EditorElement.BTN_A -> "A"
    EditorElement.BTN_B -> "B"
    EditorElement.TURBO_A -> "TA"
    EditorElement.TURBO_B -> "TB"
    EditorElement.SELECT -> "SELECT"
    EditorElement.START -> "START"
    EditorElement.SHOULDER_L -> "ACT 1"
    EditorElement.SHOULDER_R -> "ACT 2"
    EditorElement.REWIND -> stringResource(R.string.qbtn_rewind)
    EditorElement.FAST_FORWARD -> stringResource(R.string.qbtn_ff)
    EditorElement.QUICK_SAVE -> stringResource(R.string.qbtn_qsave)
    EditorElement.QUICK_LOAD -> stringResource(R.string.qbtn_qload)
    EditorElement.SCREENSHOT -> stringResource(R.string.qbtn_screenshot)
    EditorElement.MENU -> stringResource(R.string.qbtn_menu)
}

@Composable
internal fun LayoutEditorToolbar(
    activeSystem: ConsoleSystem,
    isLandscape: Boolean,
    profile: SystemOverlayProfile,
    currentControls: OrientationControlsLayout,
    selectedElement: EditorElement?,
    panelExpanded: Boolean,
    elementsPanelExpanded: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    showRulers: Boolean,
    gridMode: GridSnapMode,
    mirrorSymmetry: Boolean,
    liveTestMode: Boolean,
    livePressedLabel: String?,
    onSelectSystem: (ConsoleSystem) -> Unit,
    onRequestExit: () -> Unit,
    onTogglePanel: () -> Unit,
    onToggleElements: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleRulers: () -> Unit,
    onCycleGridMode: () -> Unit,
    onToggleMirror: () -> Unit,
    onToggleLiveTest: () -> Unit,
    onResetAll: () -> Unit,
    onDone: () -> Unit,
    onPushUndo: () -> Unit,
    onClearSelection: () -> Unit,
    onUpdateControls: (Boolean, (OrientationControlsLayout) -> OrientationControlsLayout) -> Unit,
    onSetDraftProfile: (SystemOverlayProfile) -> Unit,
) {
    val colors = watermelon
    Surface(
        color = colors.surface.copy(alpha = 0.98f),
        elevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stormTopSystemBarPadding()
                .stormHorizontalSafePadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (isLandscape) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SystemSwitcherChips(activeSystem, onSelectSystem)
                    Spacer(Modifier.width(4.dp))
                    LayoutEditorActionChips(
                        panelExpanded, onTogglePanel, elementsPanelExpanded, onToggleElements,
                        canUndo, onUndo, canRedo, onRedo, showRulers, onToggleRulers,
                        gridMode, onCycleGridMode, mirrorSymmetry, onToggleMirror,
                        liveTestMode, onToggleLiveTest, onResetAll, onDone,
                    )
                }
            } else {
                SystemSwitcherChips(activeSystem, onSelectSystem)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LayoutEditorActionChips(
                        panelExpanded, onTogglePanel, elementsPanelExpanded, onToggleElements,
                        canUndo, onUndo, canRedo, onRedo, showRulers, onToggleRulers,
                        gridMode, onCycleGridMode, mirrorSymmetry, onToggleMirror,
                        liveTestMode, onToggleLiveTest, onResetAll, onDone,
                    )
                }
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.line))

    if (liveTestMode) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface.copy(alpha = 0.90f))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            val activePressed = livePressedLabel
            val text = if (activePressed != null) {
                stringResource(R.string.layout_live_test_pressed_fmt, activePressed)
            } else {
                stringResource(R.string.layout_live_test_hint)
            }
            Text(text, color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.green.copy(alpha = 0.35f)))
    } else if (selectedElement != null) {
        LayoutEditorInspectorBar(
            activeSystem = activeSystem,
            isLandscape = isLandscape,
            profile = profile,
            currentControls = currentControls,
            selectedElement = selectedElement,
            mirrorSymmetry = mirrorSymmetry,
            onPushUndo = onPushUndo,
            onClearSelection = onClearSelection,
            onUpdateControls = onUpdateControls,
            onSetDraftProfile = onSetDraftProfile,
        )
    }
}

@Composable
private fun SystemSwitcherChips(
    activeSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
) {
    StormPlatformDropdown(
        selectedSystem = activeSystem,
        onSelectSystem = onSelectSystem,
        compact = true,
        modifier = Modifier.width(210.dp),
    )
}

@Composable
internal fun QuickToggleChip(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = watermelon
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) colors.green else colors.surface2)
            .border(1.dp, if (active) colors.green else colors.line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (active) Color(0xFF05060A) else colors.text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun DraggableNode(
    elementId: String,
    label: String,
    pos: CustomControlPos,
    containerW: Float,
    containerH: Float,
    sizeDp: Int,
    accent: Color,
    gridMode: GridSnapMode,
    siblings: List<EditorSiblingBox>,
    isLandscape: Boolean,
    gameRectFrac: SnapRectFraction?,
    leftWingCenterX: Float?,
    rightWingCenterX: Float?,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onMove: (CustomControlPos, List<SmartAlignmentGuide>) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val scaledSizeDp = (sizeDp * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt()
    val sizePx = with(density) { scaledSizeDp.dp.toPx() }
    val xPx = pos.xFraction * containerW
    val yPx = pos.yFraction * containerH
    val latestPos by rememberUpdatedState(pos)
    val latestW by rememberUpdatedState(containerW)
    val latestH by rememberUpdatedState(containerH)
    val latestGrid by rememberUpdatedState(gridMode)
    val latestSiblings by rememberUpdatedState(siblings)
    val latestLandscape by rememberUpdatedState(isLandscape)
    val latestGameRect by rememberUpdatedState(gameRectFrac)
    val latestLeftWingX by rememberUpdatedState(leftWingCenterX)
    val latestRightWingX by rememberUpdatedState(rightWingCenterX)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)

    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - sizePx / 2f).roundToInt(), (yPx - sizePx / 2f).roundToInt()) }
            .size(scaledSizeDp.dp)
            .clip(CircleShape)
            .background(if (isLivePressed) accent.copy(alpha = 0.65f) else if (isSelected) accent.copy(alpha = 0.42f) else accent.copy(alpha = 0.28f))
            .border(if (isLivePressed || isSelected) 3.dp else 2.dp, if (isLivePressed || isSelected) Color.White else accent, CircleShape)
            .clickable(enabled = !liveTestMode) { latestOnSelect() }
            .pointerInput(elementId, liveTestMode) {
                if (liveTestMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        latestOnLivePress(true)
                        waitForUpOrCancellation()
                        latestOnLivePress(false)
                    }
                } else {
                    var dragX = latestPos.xFraction
                    var dragY = latestPos.yFraction
                    detectDragGestures(
                        onDragStart = {
                            dragX = latestPos.xFraction
                            dragY = latestPos.yFraction
                            latestOnDragStart()
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragEnd() },
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW.coerceAtLeast(1f)
                        val ch = latestH.coerceAtLeast(1f)
                        dragX = (dragX + dragAmount.x / cw).coerceIn(0.03f, 0.97f)
                        dragY = (dragY + dragAmount.y / ch).coerceIn(0.05f, 0.95f)
                        val snap = LayoutEditorSnapEngine.snapControlDrag(
                            dragId = elementId,
                            rawX = dragX,
                            rawY = dragY,
                            dragHalfWFraction = (sizePx * 0.5f) / cw,
                            dragHalfHFraction = (sizePx * 0.5f) / ch,
                            canvasW = cw,
                            canvasH = ch,
                            densityPx = density.density,
                            gridMode = latestGrid,
                            siblings = latestSiblings,
                            isLandscape = latestLandscape,
                            gameRectFrac = latestGameRect,
                            leftWingCenterX = latestLeftWingX,
                            rightWingCenterX = latestRightWingX,
                        )
                        latestOnMove(latestPos.copy(xFraction = snap.xFraction, yFraction = snap.yFraction), snap.guides)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun DraggableIconNode(
    elementId: String,
    icon: ImageVector,
    label: String,
    pos: CustomControlPos,
    containerW: Float,
    containerH: Float,
    accent: Color,
    gridMode: GridSnapMode,
    siblings: List<EditorSiblingBox>,
    isLandscape: Boolean,
    gameRectFrac: SnapRectFraction?,
    leftWingCenterX: Float?,
    rightWingCenterX: Float?,
    liveTestMode: Boolean,
    isSelected: Boolean,
    isLivePressed: Boolean,
    onSelect: () -> Unit,
    onLivePressChange: (Boolean) -> Unit,
    onDragStart: () -> Unit,
    onMove: (CustomControlPos, List<SmartAlignmentGuide>) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val sizeDp = (44f * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt()
    val sizePx = with(density) { sizeDp.dp.toPx() }
    val xPx = pos.xFraction * containerW
    val yPx = pos.yFraction * containerH
    val latestPos by rememberUpdatedState(pos)
    val latestW by rememberUpdatedState(containerW)
    val latestH by rememberUpdatedState(containerH)
    val latestGrid by rememberUpdatedState(gridMode)
    val latestSiblings by rememberUpdatedState(siblings)
    val latestLandscape by rememberUpdatedState(isLandscape)
    val latestGameRect by rememberUpdatedState(gameRectFrac)
    val latestLeftWingX by rememberUpdatedState(leftWingCenterX)
    val latestRightWingX by rememberUpdatedState(rightWingCenterX)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnLivePress by rememberUpdatedState(onLivePressChange)

    Box(
        modifier = Modifier
            .offset { IntOffset((xPx - sizePx / 2f).roundToInt(), (yPx - sizePx / 2f).roundToInt()) }
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (isLivePressed) accent.copy(alpha = 0.45f) else if (isSelected) accent.copy(alpha = 0.25f) else Color(0xCC0D1220))
            .border(if (isLivePressed || isSelected) 2.5.dp else 1.8.dp, if (isLivePressed || isSelected) Color.White else accent, CircleShape)
            .clickable(enabled = !liveTestMode) { latestOnSelect() }
            .pointerInput(elementId, liveTestMode) {
                if (liveTestMode) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        latestOnLivePress(true)
                        waitForUpOrCancellation()
                        latestOnLivePress(false)
                    }
                } else {
                    var dragX = latestPos.xFraction
                    var dragY = latestPos.yFraction
                    detectDragGestures(
                        onDragStart = {
                            dragX = latestPos.xFraction
                            dragY = latestPos.yFraction
                            latestOnDragStart()
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragEnd() },
                    ) { change, dragAmount ->
                        change.consume()
                        val cw = latestW.coerceAtLeast(1f)
                        val ch = latestH.coerceAtLeast(1f)
                        dragX = (dragX + dragAmount.x / cw).coerceIn(0.03f, 0.97f)
                        dragY = (dragY + dragAmount.y / ch).coerceIn(0.05f, 0.95f)
                        val snap = LayoutEditorSnapEngine.snapControlDrag(
                            dragId = elementId,
                            rawX = dragX,
                            rawY = dragY,
                            dragHalfWFraction = (sizePx * 0.5f) / cw,
                            dragHalfHFraction = (sizePx * 0.5f) / ch,
                            canvasW = cw,
                            canvasH = ch,
                            densityPx = density.density,
                            gridMode = latestGrid,
                            siblings = latestSiblings,
                            isLandscape = latestLandscape,
                            gameRectFrac = latestGameRect,
                            leftWingCenterX = latestLeftWingX,
                            rightWingCenterX = latestRightWingX,
                        )
                        latestOnMove(latestPos.copy(xFraction = snap.xFraction, yFraction = snap.yFraction), snap.guides)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size((20f * pos.scale.coerceIn(0.60f, 1.60f)).roundToInt().dp))
    }
}
