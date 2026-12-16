package com.stormnes.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.CustomControlPos
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

@Composable
internal fun LayoutEditorActionChips(
    panelExpanded: Boolean,
    onTogglePanel: () -> Unit,
    elementsExpanded: Boolean,
    onToggleElements: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    showRulers: Boolean,
    onToggleRulers: () -> Unit,
    gridMode: GridSnapMode,
    onCycleGridMode: () -> Unit,
    mirrorSymmetry: Boolean,
    onToggleMirror: () -> Unit,
    liveTestMode: Boolean,
    onToggleLiveTest: () -> Unit,
    onResetAll: () -> Unit,
    onDone: () -> Unit,
) {
    val colors = watermelon
    StudioChip(
        active = panelExpanded,
        highlighted = false,
        onClick = onTogglePanel,
    ) {
        Text(stringResource(R.string.layout_screen_btn), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Icon(if (panelExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
    }
    StudioChip(
        active = elementsExpanded,
        highlighted = false,
        onClick = onToggleElements,
    ) {
        Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.green, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_elements_btn), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    Box(
        modifier = Modifier
            .alpha(if (canUndo) 1f else 0.40f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .clickable(enabled = canUndo, onClick = onUndo)
            .padding(horizontal = 7.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.layout_undo), tint = colors.green, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text(stringResource(R.string.layout_undo), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    Box(
        modifier = Modifier
            .alpha(if (canRedo) 1f else 0.40f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .clickable(enabled = canRedo, onClick = onRedo)
            .padding(horizontal = 7.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.layout_redo), tint = colors.green, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(3.dp))
            Text(stringResource(R.string.layout_redo), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    StudioChip(
        active = false,
        highlighted = showRulers,
        onClick = onToggleRulers,
    ) {
        Icon(Icons.Filled.Straighten, contentDescription = null, tint = if (showRulers) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_rulers), color = if (showRulers) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    val gridActive = gridMode != GridSnapMode.OFF
    val gridText = if (gridActive) "${stringResource(R.string.layout_snap_grid)} ${gridMode.percentLabel}%" else stringResource(R.string.layout_snap_grid)
    StudioChip(
        active = false,
        highlighted = gridActive,
        onClick = onCycleGridMode,
    ) {
        Icon(Icons.Filled.GridOn, contentDescription = null, tint = if (gridActive) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(gridText, color = if (gridActive) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    StudioChip(
        active = false,
        highlighted = mirrorSymmetry,
        onClick = onToggleMirror,
    ) {
        Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = if (mirrorSymmetry) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_mirror_lr), color = if (mirrorSymmetry) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    StudioChip(
        active = false,
        highlighted = liveTestMode,
        onClick = onToggleLiveTest,
    ) {
        Icon(Icons.Filled.TouchApp, contentDescription = null, tint = if (liveTestMode) Color(0xFF05060A) else colors.text2, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.layout_live_test), color = if (liveTestMode) Color(0xFF05060A) else colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .clickable(onClick = onResetAll)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(stringResource(R.string.layout_reset_all), color = colors.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.green)
            .clickable(onClick = onDone)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(stringResource(R.string.layout_done), color = Color(0xFF05060A), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun StudioChip(
    active: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    highlighted -> colors.green
                    active -> colors.greenDim
                    else -> colors.surface2
                },
            )
            .border(1.dp, if (active) colors.green else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

@Composable
internal fun LayoutEditorInspectorBar(
    activeSystem: ConsoleSystem,
    isLandscape: Boolean,
    profile: SystemOverlayProfile,
    currentControls: OrientationControlsLayout,
    selectedElement: EditorElement,
    mirrorSymmetry: Boolean,
    onPushUndo: () -> Unit,
    onClearSelection: () -> Unit,
    onUpdateControls: (Boolean, (OrientationControlsLayout) -> OrientationControlsLayout) -> Unit,
    onSetDraftProfile: (SystemOverlayProfile) -> Unit,
) {
    val colors = watermelon
    val selPos = getControlPos(currentControls, selectedElement)
    val selLabel = editorElementLabel(selectedElement, profile)

    fun nudgeBy(dx: Float, dy: Float) {
        val next = selPos.copy(
            xFraction = (selPos.xFraction + dx).coerceIn(0.03f, 0.97f),
            yFraction = (selPos.yFraction + dy).coerceIn(0.05f, 0.95f),
        )
        onUpdateControls(true) { ctrl ->
            applyControlMove(ctrl, selectedElement, next, mirrorSymmetry)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface.copy(alpha = 0.96f))
            .stormHorizontalSafePadding()
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = selLabel,
                color = colors.green,
                fontFamily = WatermelonMono,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            NudgeArrowBtn(Icons.AutoMirrored.Filled.KeyboardArrowLeft) { nudgeBy(-0.005f, 0f) }
            NudgeArrowBtn(Icons.Filled.KeyboardArrowUp) { nudgeBy(0f, -0.005f) }
            NudgeArrowBtn(Icons.Filled.KeyboardArrowDown) { nudgeBy(0f, 0.005f) }
            NudgeArrowBtn(Icons.AutoMirrored.Filled.KeyboardArrowRight) { nudgeBy(0.005f, 0f) }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(7.dp))
                    .clickable {
                        val defPos = defaultControlPos(activeSystem, isLandscape, selectedElement)
                        onUpdateControls(true) { ctrl -> withControlPos(ctrl, selectedElement, defPos) }
                    }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = colors.green, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(stringResource(R.string.layout_reset_selected), color = colors.text, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.red.copy(alpha = 0.18f))
                    .border(1.dp, colors.red.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                    .clickable {
                        onSetDraftProfile(hideControlInProfile(profile, selectedElement))
                        onClearSelection()
                    }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = colors.red, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(stringResource(R.string.layout_hide), color = colors.red, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.surface2)
                    .clickable { onClearSelection() }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                Text(stringResource(R.string.layout_done), color = colors.text, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.layout_size_fmt, (selPos.scale * 100f).roundToInt()),
                    color = colors.text,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
                Slider(
                    value = selPos.scale.coerceIn(0.60f, 1.60f),
                    onValueChange = { nextScale ->
                        val clamped = nextScale.coerceIn(0.60f, 1.60f)
                        onUpdateControls(false) { ctrl -> withControlPos(ctrl, selectedElement, selPos.copy(scale = clamped)) }
                    },
                    onValueChangeFinished = onPushUndo,
                    valueRange = 0.60f..1.60f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                    modifier = Modifier.weight(1f).height(26.dp),
                )
            }
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${stringResource(R.string.overlay_opacity_short)} ${profile.opacityPercent}%",
                    color = colors.text2,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
                Slider(
                    value = profile.opacityPercent.toFloat().coerceIn(20f, 100f),
                    onValueChange = { nextOp ->
                        onSetDraftProfile(profile.copy(opacityPercent = nextOp.roundToInt().coerceIn(20, 100)))
                    },
                    valueRange = 20f..100f,
                    colors = SliderDefaults.colors(thumbColor = Color(0xFF00E5FF), activeTrackColor = Color(0xFF00E5FF)),
                    modifier = Modifier.weight(1f).height(26.dp),
                )
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.green.copy(alpha = 0.35f)))
}

@Composable
private fun NudgeArrowBtn(icon: ImageVector, onClick: () -> Unit) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
    }
}
