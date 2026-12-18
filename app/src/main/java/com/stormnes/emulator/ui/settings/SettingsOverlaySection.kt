package com.stormnes.emulator.ui.settings

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.stormnes.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.FastForwardMode
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.model.RightStickMapping
import com.stormnes.emulator.ui.common.StormDsPreferenceCard
import com.stormnes.emulator.ui.common.StormDsPreferenceCategory
import com.stormnes.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormnes.emulator.ui.common.StormPlatformDropdown
import com.stormnes.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormnes.emulator.ui.emulator.overlay.OverlayCustomizationKit
import com.stormnes.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormnes.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormnes.emulator.ui.emulator.skin.NesSkinId
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon

@Composable
internal fun SettingsOverlaySection(
    cfg: NesCoreConfig,
    controlsTabSystem: ConsoleSystem,
    onSelectControlsSystem: (ConsoleSystem) -> Unit,
    onUpdateConfig: ((NesCoreConfig) -> NesCoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onOpenLayoutEditor: (ConsoleSystem) -> Unit,
    onOpenSkinDialog: (ConsoleSystem) -> Unit,
    onOpenBezelDialog: (ConsoleSystem) -> Unit,
    onOpenOverlayDialog: (ConsoleSystem) -> Unit,
    onOpenGamepadPage: (Int) -> Unit,
) {
    val colors = watermelon
    val ov = NesPrefs.overlayStateFor(controlsTabSystem).value
    val activeStyle = OverlayCustomizationKit.applyAccentTint(
        ButtonThemeManager.resolve(ov.buttonStyle),
        ov.customAccentColorHex,
    )
    val dpadStyleLabel = stringResource(
        when (ov.effectiveDpadStyle(controlsTabSystem)) {
            "classic" -> R.string.dpad_style_classic
            else -> R.string.dpad_style_sculpted
        },
    )
    val sectionTitleRes = when (controlsTabSystem) {
        ConsoleSystem.NES -> R.string.ctrl_section_nes
        ConsoleSystem.FAMICOM -> R.string.ctrl_section_famicom
        ConsoleSystem.FDS -> R.string.ctrl_section_fds
        ConsoleSystem.DENDY -> R.string.ctrl_section_dendy
        ConsoleSystem.VS_SYSTEM -> R.string.ctrl_section_vs
        ConsoleSystem.PLAYCHOICE10 -> R.string.ctrl_section_pc10
        ConsoleSystem.NESMAKER -> R.string.ctrl_section_nesmaker
    }

    StormDsPreferenceCategory(stringResource(R.string.ctrl_select_console))
    StormPlatformDropdown(
        selectedSystem = controlsTabSystem,
        onSelectSystem = { sys ->
            if (sys != controlsTabSystem) {
                onSelectControlsSystem(sys)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )

    // Controls Studio Header Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, activeStyle.glow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = controlsTabSystem.label,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                )
                Text(
                    text = "${activeStyle.localizedLabel()} \u00B7 $dpadStyleLabel",
                    color = colors.text2,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(activeStyle.btnBTop, activeStyle.btnBBottom))).border(1.dp, activeStyle.glow, CircleShape))
                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(activeStyle.btnATop, activeStyle.btnABottom))).border(1.dp, activeStyle.glow, CircleShape))
                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(activeStyle.glow))
            }
        }

        // Left Control Segmented Selector (2 modes on Arcade, 3 modes on Console)
        Text(
            text = stringResource(R.string.left_control_mode_title),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
        )
        val activeLeftMode = ov.effectiveLeftControlMode(controlsTabSystem)
        val leftModes = if (controlsTabSystem.isArcadeSystem) {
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        ) {
            leftModes.forEach { (mode, lblRes) ->
                val selected = activeLeftMode == mode
                val modeSrc = remember(mode) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .stormTvFocusRing(modeSrc, shape = RoundedCornerShape(9.dp))
                        .clickable(interactionSource = modeSrc, indication = LocalIndication.current) {
                            NesPrefs.updateOverlayProfile(controlsTabSystem) {
                                it.copy(leftControlMode = mode, useAnalogStick = controlsTabSystem.isArcadeSystem || mode != 0)
                            }
                        }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(lblRes),
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        softWrap = true,
                    )
                }
            }
        }

        // Prominent Studio Action Buttons
        val editorBtnSrc = remember { MutableInteractionSource() }
        val styleBtnSrc = remember { MutableInteractionSource() }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.green)
                    .stormTvFocusRing(editorBtnSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = editorBtnSrc, indication = LocalIndication.current) { onOpenLayoutEditor(controlsTabSystem) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.OpenWith, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.controls_studio_open_editor),
                        color = Color(0xFF05060A),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(styleBtnSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = styleBtnSrc, indication = LocalIndication.current) { onOpenOverlayDialog(controlsTabSystem) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.controls_studio_open_style_hotkeys),
                        color = colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    StormDsPreferenceCategory(stringResource(sectionTitleRes))
    val bezelIsActive = !ov.bezelStyle.equals("none", ignoreCase = true)
    val skinLocked = (!cfg.autoSkinBezelOrientation && bezelIsActive) || cfg.aspectMode == 2 || cfg.depth3dMode != 0
    val bezelLocked = (!cfg.autoSkinBezelOrientation && cfg.consoleSkinEnabled) || cfg.aspectMode == 2
    if (!cfg.autoSkinBezelOrientation && bezelIsActive) {
        InterlockInlineHint(
            message = stringResource(R.string.video_interlock_locked_by_bezel),
            actionLabel = stringResource(R.string.video_interlock_disable_bezel),
            isWarning = true,
            onAction = { NesPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(bezelStyle = "none") } },
        )
    } else if (!cfg.autoSkinBezelOrientation && cfg.consoleSkinEnabled) {
        InterlockInlineHint(
            message = stringResource(R.string.video_interlock_locked_by_skin),
            actionLabel = stringResource(R.string.video_interlock_disable_skin),
            isWarning = false,
            onAction = { NesPrefs.setConsoleSkinEnabled(false) },
        )
    }
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.auto_skin_bezel_title),
        summary = stringResource(R.string.auto_skin_bezel_sub),
        checked = cfg.autoSkinBezelOrientation,
        onCheckedChange = { c -> NesPrefs.setAutoSkinBezelOrientation(c, controlsTabSystem) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_skin_enabled),
        summary = if (skinLocked) stringResource(R.string.video_interlock_locked_by_bezel) else stringResource(R.string.ctrl_skin_enabled_sub),
        checked = cfg.consoleSkinEnabled && (cfg.autoSkinBezelOrientation || !bezelIsActive),
        enabled = !skinLocked,
        onCheckedChange = { c ->
            NesPrefs.setConsoleSkinEnabled(c)
            if (c) {
                if (!cfg.autoSkinBezelOrientation) {
                    NesPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(bezelStyle = "none") }
                }
                if (cfg.aspectMode == 2 || cfg.depth3dMode != 0) {
                    onUpdateConfig {
                        it.copy(
                            aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                            depth3dMode = 0,
                        )
                    }
                }
            }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.ctrl_skin_fmt, controlsTabSystem.label),
        summary = if (skinLocked) {
            stringResource(R.string.video_interlock_locked_by_bezel)
        } else if (!cfg.consoleSkinEnabled) {
            stringResource(R.string.disabled)
        } else {
            "${NesSkinId.fromKey(NesPrefs.getSkinKey(controlsTabSystem), controlsTabSystem).localizedLabel()} (${NesPrefs.getSkinDimming(controlsTabSystem)}%)"
        },
        enabled = !skinLocked,
        onClick = { onOpenSkinDialog(controlsTabSystem) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.ctrl_bezel_fmt, controlsTabSystem.label),
        summary = if (bezelLocked) {
            stringResource(R.string.video_interlock_locked_by_skin)
        } else {
            stringResource(SystemBezelStyle.fromKey(ov.bezelStyle).labelRes)
        },
        enabled = !bezelLocked,
        onClick = { onOpenBezelDialog(controlsTabSystem) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_left_handed_mode),
        checked = ov.swapDpadAndStick,
        onCheckedChange = { c -> NesPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(swapDpadAndStick = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_show_right_stick),
        summary = stringResource(R.string.overlay_show_right_stick_sub),
        checked = ov.showRightStick,
        onCheckedChange = { c -> NesPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(showRightStick = c) } },
    )
    if (ov.showRightStick) {
        val rMapLabel = when (RightStickMapping.fromKey(ov.rightStickMapping)) {
            RightStickMapping.DPAD -> R.string.rstick_map_dpad
            RightStickMapping.AB_LR -> R.string.rstick_map_ab_lr
            RightStickMapping.TURBO_AB -> R.string.rstick_map_turbo
            RightStickMapping.HOTKEYS -> R.string.rstick_map_hotkeys
        }
        StormDsPreferenceCard(
            title = stringResource(R.string.overlay_right_stick_mapping),
            summary = stringResource(rMapLabel),
            onClick = { onOpenChoice(SettingsChoiceKind.RIGHT_STICK_MAPPING) },
        )
    }

    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_show_touch_title),
        summary = stringResource(R.string.ctrl_show_touch_sub),
        checked = cfg.showTouchControls,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showTouchControls = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.settings_hotkey_display_mode_title),
        summary = hotkeyDisplayModeLabel(ov.hotkeyDisplayMode),
        onClick = { onOpenChoice(SettingsChoiceKind.HOTKEY_DISPLAY_MODE) },
    )
    if (controlsTabSystem == ConsoleSystem.FAMICOM) {
        StormDsSwitchPreferenceCard(
            title = stringResource(R.string.settings_famicom_2p_title),
            summary = stringResource(R.string.settings_famicom_2p_sub),
            checked = ov.famicomTwoPlayerView,
            onCheckedChange = { c -> NesPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(famicomTwoPlayerView = c) } },
        )
    }
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_hide_touch_gamepad_title),
        summary = stringResource(R.string.ctrl_hide_touch_gamepad_sub),
        checked = cfg.hideTouchOnGamepad,
        onCheckedChange = { c -> onUpdateConfig { it.copy(hideTouchOnGamepad = c) } },
    )
    if (cfg.hideTouchOnGamepad) {
        StormDsSwitchPreferenceCard(
            title = stringResource(R.string.keep_hotkeys_on_gamepad_title),
            summary = stringResource(R.string.keep_hotkeys_on_gamepad_sub),
            checked = cfg.keepHotkeysOnGamepad,
            onCheckedChange = { c -> onUpdateConfig { it.copy(keepHotkeysOnGamepad = c) } },
        )
    }
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.screen_view_lock_title),
        summary = stringResource(R.string.screen_view_lock_summary),
        checked = cfg.screenViewLocked,
        onCheckedChange = { c -> onUpdateConfig { it.copy(screenViewLocked = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.ff_speed_title),
        summary = formatFastForwardLabel(cfg.fastForwardMultiplier, stringResource(R.string.ff_speed_unlimited)),
        onClick = { onOpenChoice(SettingsChoiceKind.FAST_FORWARD_SPEED) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.rewind_speed_title),
        summary = formatRewindSpeedLabel(cfg.rewindSpeedMultiplier),
        enabled = cfg.rewindEnabled,
        onClick = { onOpenChoice(SettingsChoiceKind.REWIND_SPEED) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ff_mode_hold_title),
        summary = stringResource(R.string.ff_mode_hold_sub),
        checked = cfg.fastForwardMode == FastForwardMode.HOLD.prefValue,
        onCheckedChange = { hold ->
            onUpdateConfig {
                it.copy(fastForwardMode = if (hold) FastForwardMode.HOLD.prefValue else FastForwardMode.TOGGLE.prefValue)
            }
        },
    )

    StormDsPreferenceCategory(stringResource(R.string.ctrl_gamepad))
    StormDsPreferenceCard(
        title = "${stringResource(R.string.ctrl_gamepad)} - ${stringResource(R.string.player_n_fmt, 1)}",
        summary = cfg.player1DeviceDescriptor.takeIf { it.isNotBlank() }?.let { "${stringResource(R.string.ctrl_gamepad_sub)} - $it" }
            ?: stringResource(R.string.ctrl_gamepad_sub),
        onClick = { onOpenGamepadPage(0) },
    )
    StormDsPreferenceCard(
        title = "${stringResource(R.string.ctrl_gamepad)} - ${stringResource(R.string.player_n_fmt, 2)}",
        summary = cfg.player2DeviceDescriptor.takeIf { it.isNotBlank() }?.let { "${stringResource(R.string.ctrl_gamepad_sub)} - $it" }
            ?: stringResource(R.string.ctrl_gamepad_sub),
        onClick = { onOpenGamepadPage(1) },
    )
}
