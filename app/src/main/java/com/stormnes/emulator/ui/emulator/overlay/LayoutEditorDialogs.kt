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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.OrientationControlsLayout
import com.stormnes.emulator.model.RightStickMapping
import com.stormnes.emulator.model.ScreenRectConfig
import com.stormnes.emulator.ui.common.StormDsDialogScaffold
import com.stormnes.emulator.ui.common.WatermelonSwitch
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
@Composable
internal fun LayoutScreenSettingsDialog(
    activeSystem: ConsoleSystem,
    isLandscape: Boolean,
    profile: com.stormnes.emulator.model.SystemOverlayProfile,
    coreCfg: com.stormnes.emulator.model.NesCoreConfig,
    onSetDraftProfile: (com.stormnes.emulator.model.SystemOverlayProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
        var editLandscapeScreen by remember(isLandscape) { mutableStateOf(isLandscape) }
        val editedScreenCfg = if (editLandscapeScreen) profile.landscapeScreen else profile.portraitScreen
        fun updateEditedScreen(transform: (ScreenRectConfig) -> ScreenRectConfig) {
            val nextCfg = transform(editedScreenCfg)
            val next = if (editLandscapeScreen) {
                profile.copy(landscapeScreen = nextCfg)
            } else {
                profile.copy(portraitScreen = nextCfg)
            }
            onSetDraftProfile(next)
        }
        val presets = listOf(
            2 to R.string.screen_preset_fullscreen,
            1 to R.string.screen_preset_max_fit,
            0 to R.string.screen_preset_skin,
            3 to R.string.screen_preset_integer,
        )
        val aspectModes = listOf(
            0 to R.string.vid_aspect_orig,
            1 to R.string.vid_aspect_int,
            2 to R.string.vid_aspect_full,
            3 to R.string.layout_aspect_free,
        )
        val snapChoices = listOf(
            "top" to R.string.screen_snap_top,
            "mid" to R.string.screen_snap_middle,
            "bot" to R.string.screen_snap_bottom,
            "cx" to R.string.layout_center_x,
        )
        StormDsDialogScaffold(
            onDismiss = onDismiss,
            title = stringResource(R.string.layout_screen_btn),
            icon = Icons.Filled.Fullscreen,
            maxWidth = 520.dp,
            maxHeightFraction = 0.85f,
            fillHeight = false,
            showBottomBackButton = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Portrait / Landscape target screen tabs
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(false to R.string.layout_portrait, true to R.string.layout_landscape).forEach { (isLandTab, lblRes) ->
                        val sel = editLandscapeScreen == isLandTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) colors.green else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                .clickable { editLandscapeScreen = isLandTab }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(lblRes),
                                color = if (sel) Color(0xFF05060A) else colors.text,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            R.string.layout_geometry_fmt,
                            activeSystem.label,
                            stringResource(if (editLandscapeScreen) R.string.layout_landscape else R.string.layout_portrait),
                        ),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                            .clickable { updateEditedScreen { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) } }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${editedScreenCfg.rotationDeg}°", color = colors.text, fontFamily = WatermelonMono, fontSize = 11.sp)
                        }
                    }
                }

                // 3D Shell Toggle (OFF by default)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.ctrl_skin_enabled), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.ctrl_skin_enabled_sub), color = colors.text2, fontSize = 10.sp)
                    }
                    WatermelonSwitch(
                        checked = coreCfg.consoleSkinEnabled,
                        onCheckedChange = { c -> NesPrefs.setConsoleSkinEnabled(c) },
                    )
                }

                // 1-Tap Screen Mode Presets (2x2 grid - zero truncation/overlap)
                presets.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (pid, labelRes) ->
                            val sel = !editedScreenCfg.useCustom && editedScreenCfg.screenPreset == pid
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .clickable {
                                        updateEditedScreen {
                                            it.copy(
                                                useCustom = false,
                                                screenPreset = pid,
                                                aspectMode = if (pid == 2) 2 else if (pid == 3) 1 else 0,
                                                widthFraction = if (pid == 2 || pid == 1) 1.0f else it.widthFraction,
                                                heightFraction = if (pid == 2 || pid == 1) 1.0f else it.heightFraction,
                                                centerX = 0.50f,
                                                centerY = if (pid == 2 || pid == 1 || editLandscapeScreen) 0.50f else 0.32f,
                                            )
                                        }
                                    }
                                    .padding(vertical = 7.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (pid == 2) {
                                        Icon(Icons.Filled.Fullscreen, contentDescription = null, tint = if (sel) Color(0xFF05060A) else colors.green, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        stringResource(labelRes),
                                        color = if (sel) Color(0xFF05060A) else colors.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Aspect Mode (2x2 grid)
                aspectModes.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (m, labelRes) ->
                            val sel = editedScreenCfg.aspectMode == m
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .clickable { updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, aspectMode = m) } }
                                    .padding(vertical = 7.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    stringResource(labelRes),
                                    color = if (sel) Color(0xFF05060A) else colors.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Position Snaps (2x2 grid)
                snapChoices.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (key, lblRes) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                                    .clickable {
                                        when (key) {
                                            "top" -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = 0.24f) }
                                            "mid" -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = 0.50f) }
                                            "bot" -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = 0.74f) }
                                            else -> updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerX = 0.50f) }
                                        }
                                    }
                                    .padding(vertical = 7.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (key == "cx") {
                                        Icon(Icons.Filled.CenterFocusStrong, contentDescription = null, tint = colors.green, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        stringResource(lblRes),
                                        color = colors.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                ScreenSliderRow(stringResource(R.string.layout_width), "${(editedScreenCfg.widthFraction * 100).roundToInt()}%", editedScreenCfg.widthFraction, 0.20f..1.0f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, aspectMode = if (it.aspectMode == 0 || it.aspectMode == 1) 3 else it.aspectMode, widthFraction = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_height), "${(editedScreenCfg.heightFraction * 100).roundToInt()}%", editedScreenCfg.heightFraction, 0.20f..1.0f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, aspectMode = if (it.aspectMode == 0 || it.aspectMode == 1) 3 else it.aspectMode, heightFraction = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_pos_x), "${(editedScreenCfg.centerX * 100).roundToInt()}%", editedScreenCfg.centerX, 0.05f..0.95f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerX = v) }
                }
                ScreenSliderRow(stringResource(R.string.layout_pos_y), "${(editedScreenCfg.centerY * 100).roundToInt()}%", editedScreenCfg.centerY, 0.05f..0.95f) { v ->
                    updateEditedScreen { it.copy(useCustom = true, screenPreset = 4, centerY = v) }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.screen_hide_skin_fs), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    WatermelonSwitch(
                        checked = editedScreenCfg.hideSkinInFullscreen,
                        onCheckedChange = { c -> updateEditedScreen { it.copy(hideSkinInFullscreen = c) } },
                    )
                }
            }
        }
}

@Composable
internal fun LayoutElementsDialog(
    activeSystem: com.stormnes.emulator.model.ConsoleSystem = com.stormnes.emulator.model.ConsoleSystem.NES,
    profile: com.stormnes.emulator.model.SystemOverlayProfile,
    currentControls: OrientationControlsLayout,
    onSetDraftProfile: (com.stormnes.emulator.model.SystemOverlayProfile) -> Unit,
    onUpdateControls: (Boolean, (OrientationControlsLayout) -> OrientationControlsLayout) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.layout_elements_title),
        icon = Icons.Filled.Tune,
        maxWidth = 520.dp,
        maxHeightFraction = 0.85f,
        fillHeight = false,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.layout_elem_dpad_stick), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                WatermelonSwitch(checked = profile.showDpad, onCheckedChange = { c -> onSetDraftProfile(profile.copy(showDpad = c)) })
            }
            if (profile.showDpad) {
                Text(stringResource(R.string.left_control_mode_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                val activeLeftMode = profile.effectiveLeftControlMode(activeSystem)
                val leftModes = if (activeSystem.isArcadeSystem) {
                    listOf(
                        1 to R.string.left_mode_arcade_lever,
                        2 to R.string.left_mode_arcade_floating,
                    )
                } else {
                    listOf(
                        0 to R.string.left_mode_dpad,
                        1 to R.string.left_mode_stick,
                        2 to R.string.left_mode_floating,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    leftModes.forEach { (mode, lblRes) ->
                        val sel = activeLeftMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) colors.green else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(8.dp))
                                .clickable { onSetDraftProfile(profile.copy(leftControlMode = mode, useAnalogStick = activeSystem.isArcadeSystem || mode != 0)) }
                                .padding(vertical = 7.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(lblRes),
                                color = if (sel) Color(0xFF05060A) else colors.text,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                ScreenSliderRow(stringResource(R.string.layout_stick) + " / " + stringResource(R.string.layout_dpad), "${(currentControls.dpadPos.scale * 100f).roundToInt()}%", currentControls.dpadPos.scale, 0.60f..1.60f) { s ->
                    onUpdateControls(false) { it.copy(dpadPos = it.dpadPos.copy(scale = s)) }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.overlay_show_right_stick), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.overlay_show_right_stick_sub), color = colors.text2, fontSize = 10.sp)
                }
                WatermelonSwitch(checked = profile.showRightStick, onCheckedChange = { c -> onSetDraftProfile(profile.copy(showRightStick = c)) })
            }
            if (profile.showRightStick) {
                Text(stringResource(R.string.overlay_right_stick_mapping), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                val rMapChoices = listOf(
                    RightStickMapping.AB_LR to R.string.rstick_map_ab_lr,
                    RightStickMapping.DPAD to R.string.rstick_map_dpad,
                    RightStickMapping.TURBO_AB to R.string.rstick_map_turbo,
                    RightStickMapping.HOTKEYS to R.string.rstick_map_hotkeys,
                )
                rMapChoices.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { (mMode, lblRes) ->
                            val sel = RightStickMapping.fromKey(profile.rightStickMapping) == mMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.green else colors.surface2)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(8.dp))
                                    .clickable { onSetDraftProfile(profile.copy(rightStickMapping = mMode.key)) }
                                    .padding(vertical = 7.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    stringResource(lblRes),
                                    color = if (sel) Color(0xFF05060A) else colors.text,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                ScreenSliderRow(stringResource(R.string.layout_rstick), "${(currentControls.rightStickPos.scale * 100f).roundToInt()}%", currentControls.rightStickPos.scale, 0.60f..1.60f) { s ->
                    onUpdateControls(false) { it.copy(rightStickPos = it.rightStickPos.copy(scale = s)) }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.layout_elem_ab), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                WatermelonSwitch(checked = profile.showABButtons, onCheckedChange = { c -> onSetDraftProfile(profile.copy(showABButtons = c)) })
            }
            if (profile.showABButtons) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.overlay_separate_ab), color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    WatermelonSwitch(checked = profile.separateABButtons, onCheckedChange = { c -> onSetDraftProfile(profile.copy(separateABButtons = c)) })
                }
                if (!profile.separateABButtons) {
                    ScreenSliderRow(stringResource(R.string.overlay_ab_spacing), "${profile.abSpacingPercent}%", profile.abSpacingPercent.toFloat(), 100f..180f) { v ->
                        onSetDraftProfile(profile.copy(abSpacingPercent = v.roundToInt().coerceIn(100, 180)))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.overlay_show_turbo), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.overlay_show_turbo_sub), color = colors.text2, fontSize = 10.sp)
                }
                WatermelonSwitch(checked = profile.showTurboButtons, onCheckedChange = { c -> onSetDraftProfile(profile.copy(showTurboButtons = c)) })
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.layout_elem_start_select),
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                WatermelonSwitch(checked = profile.showStartSelect, onCheckedChange = { c -> onSetDraftProfile(profile.copy(showStartSelect = c)) })
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.layout_elem_shoulders), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                WatermelonSwitch(checked = profile.showPlatformActions, onCheckedChange = { c -> onSetDraftProfile(profile.copy(showPlatformActions = c, showShoulders = c)) })
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.layout_elem_quick_master), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                WatermelonSwitch(checked = profile.showQuickStrip, onCheckedChange = { c -> onSetDraftProfile(profile.copy(showQuickStrip = c)) })
            }

            Text(stringResource(R.string.quick_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                QuickToggleChip(stringResource(R.string.qbtn_rewind), profile.showRewindBtn, Modifier.weight(1f)) {
                    onSetDraftProfile(profile.copy(showRewindBtn = !profile.showRewindBtn))
                }
                QuickToggleChip(stringResource(R.string.qbtn_ff), profile.showFastForwardBtn, Modifier.weight(1f)) {
                    onSetDraftProfile(profile.copy(showFastForwardBtn = !profile.showFastForwardBtn))
                }
                QuickToggleChip(stringResource(R.string.qbtn_menu), profile.showMenuBtn, Modifier.weight(1f)) {
                    onSetDraftProfile(profile.copy(showMenuBtn = !profile.showMenuBtn))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                QuickToggleChip(stringResource(R.string.qbtn_qsave), profile.showQuickSaveBtn, Modifier.weight(1f)) {
                    onSetDraftProfile(profile.copy(showQuickSaveBtn = !profile.showQuickSaveBtn))
                }
                QuickToggleChip(stringResource(R.string.qbtn_qload), profile.showQuickLoadBtn, Modifier.weight(1f)) {
                    onSetDraftProfile(profile.copy(showQuickLoadBtn = !profile.showQuickLoadBtn))
                }
                QuickToggleChip(stringResource(R.string.qbtn_screenshot), profile.showScreenshotBtn, Modifier.weight(1f)) {
                    onSetDraftProfile(profile.copy(showScreenshotBtn = !profile.showScreenshotBtn))
                }
            }
        }
    }
}

@Composable
internal fun LayoutExitConfirmDialog(
    onSaveAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.layout_unsaved_title),
        icon = Icons.Filled.Save,
        maxWidth = 380.dp,
        maxHeightFraction = 0.85f,
        fillHeight = false,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.layout_unsaved_msg),
                color = colors.text2,
                fontSize = 13.sp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.green)
                        .clickable {
                            onSaveAndExit()
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.layout_save_exit),
                        color = Color(0xFF05060A),
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.red.copy(alpha = 0.16f))
                            .border(1.dp, colors.red.copy(alpha = 0.6f), RoundedCornerShape(11.dp))
                            .clickable {
                                onDiscardAndExit()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.layout_discard_exit),
                            color = colors.red,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                            .clickable { onDismiss() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ScreenSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = watermelon
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                label,
                color = colors.text2,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(valueText, color = colors.green, fontFamily = WatermelonMono, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
            modifier = Modifier.height(34.dp),
        )
    }
}
