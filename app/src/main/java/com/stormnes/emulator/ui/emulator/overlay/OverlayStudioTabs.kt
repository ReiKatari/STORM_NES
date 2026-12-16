package com.stormnes.emulator.ui.emulator.overlay

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.OverlayLayoutPreset
import com.stormnes.emulator.model.RightStickMapping
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.common.WatermelonSwitch
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormnes.emulator.ui.settings.themeOptionLabel
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.Theme
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon

@Composable
internal fun OverlayAppearanceTabContent(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
    onOpenBezelDialog: () -> Unit,
) {
    val colors = watermelon
    val resolvedStyle = OverlayCustomizationKit.applyAccentTint(
        ButtonThemeManager.resolve(profile.buttonStyle),
        profile.customAccentColorHex,
    )
    val activeDpadStyle = profile.effectiveDpadStyle(activeTab)
    val previewAlpha = (profile.opacityPercent.coerceIn(20, 100) / 100f)

    // Live Visual Theme Preview Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF090D18))
            .border(1.dp, resolvedStyle.glow.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = resolvedStyle.localizedLabel(),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${profile.opacityPercent}% \u00B7 ${profile.scalePercent}%",
                color = resolvedStyle.glow,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .alpha(previewAlpha)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF05070E))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Canvas(modifier = Modifier.size(48.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.44f
                if (activeDpadStyle == "disc") {
                    drawCircle(
                        brush = Brush.verticalGradient(listOf(resolvedStyle.dpadBgTop, resolvedStyle.dpadBgBottom)),
                        radius = r,
                        center = c,
                    )
                    drawCircle(color = resolvedStyle.dpadBorder, radius = r, center = c, style = Stroke(width = 2.2f))
                } else {
                    val arm = r * 0.56f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(resolvedStyle.dpadBgTop, resolvedStyle.dpadBgBottom)),
                        topLeft = Offset(c.x - arm / 2f, c.y - r),
                        size = Size(arm, r * 2f),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(resolvedStyle.dpadBgTop, resolvedStyle.dpadBgBottom)),
                        topLeft = Offset(c.x - r, c.y - arm / 2f),
                        size = Size(r * 2f, arm),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawCircle(color = resolvedStyle.dpadBorder.copy(alpha = 0.7f), radius = arm * 0.35f, center = c)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(resolvedStyle.pillBg)
                        .border(1.dp, resolvedStyle.dpadBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("SEL", color = resolvedStyle.labelColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(resolvedStyle.pillBg)
                        .border(1.dp, resolvedStyle.dpadBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("STR", color = resolvedStyle.labelColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(resolvedStyle.btnBTop, resolvedStyle.btnBBottom)))
                        .border(1.5.dp, resolvedStyle.glow, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("B", color = resolvedStyle.labelColor, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(resolvedStyle.btnATop, resolvedStyle.btnABottom)))
                        .border(1.5.dp, resolvedStyle.glow, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("A", color = resolvedStyle.labelColor, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
            }
        }
    }

    // D-Pad Style Cards
    Text(stringResource(R.string.dpad_style_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val dpadChoices = listOf(
        Triple("sculpted", R.string.dpad_style_sculpted, Icons.Filled.Gamepad),
        Triple("classic", R.string.dpad_style_classic, Icons.Filled.AddCircleOutline),
        Triple("disc", R.string.dpad_style_disc, Icons.Filled.RadioButtonUnchecked),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
    ) {
        dpadChoices.forEach { (key, labelRes, icon) ->
            val selected = activeDpadStyle == key
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.2.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(dpadStyle = key) } }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                Icon(icon, contentDescription = null, tint = if (selected) colors.green else colors.text2, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(labelRes),
                    color = if (selected) colors.green else colors.text,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                )
            }
        }
    }

    // Accent Color Swatches & Stick Style
    Text(stringResource(R.string.overlay_section_accent_color), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        OverlayCustomizationKit.ACCENT_SWATCHES.forEach { sw ->
            val selected = profile.customAccentColorHex.equals(sw.hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (sw.hex.isBlank()) colors.surface2 else sw.color)
                    .border(width = if (selected) 2.5.dp else 1.dp, color = if (selected) Color.White else colors.line, shape = CircleShape)
                    .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(customAccentColorHex = sw.hex) } },
                contentAlignment = Alignment.Center,
            ) {
                if (sw.hex.isBlank()) {
                    Text("A", color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Text(stringResource(R.string.overlay_section_stick_style), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        OverlayCustomizationKit.STICK_STYLES.forEach { opt ->
            val selected = profile.stickStyle.equals(opt.key, ignoreCase = true)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.green else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(stickStyle = opt.key) } }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(opt.labelRes), color = if (selected) Color(0xFF05060A) else colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }

    // Opacity & Scale
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.overlay_opacity), color = colors.text, fontSize = 13.sp)
        Text("${profile.opacityPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
    }
    Slider(
        value = profile.opacityPercent.toFloat(),
        onValueChange = { v -> NesPrefs.updateOverlayProfile(activeTab) { it.copy(opacityPercent = v.toInt().coerceIn(20, 100)) } },
        valueRange = 20f..100f,
        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.overlay_scale), color = colors.text, fontSize = 13.sp)
        Text("${profile.scalePercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
    }
    Slider(
        value = profile.scalePercent.toFloat(),
        onValueChange = { v -> NesPrefs.updateOverlayProfile(activeTab) { it.copy(scalePercent = v.toInt().coerceIn(70, 140)) } },
        valueRange = 70f..140f,
        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
    )

    // Button Styles
    Text(stringResource(R.string.overlay_button_style_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ButtonThemeManager.STYLES.forEach { st ->
            val selected = profile.buttonStyle.equals(st.key, ignoreCase = true)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(buttonStyle = st.key) } }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(st.btnATop, st.btnABottom))).border(1.dp, st.glow, CircleShape))
                    Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(st.btnBTop, st.btnBBottom))).border(1.dp, st.glow, CircleShape))
                }
                Spacer(Modifier.width(10.dp))
                Text(st.localizedLabel(), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
            }
        }
    }

    // Bezel Row
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenBezelDialog)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.ctrl_bezel_fmt, activeTab.label), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            Text(stringResource(SystemBezelStyle.fromKey(profile.bezelStyle).labelRes), color = colors.green, fontSize = 11.sp)
        }
        Text(stringResource(R.string.bezel_choose_btn), color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }

    // System Theme Override
    Text(stringResource(R.string.overlay_system_theme_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val themeChoices = listOf("" to stringResource(R.string.theme_follow_app)) + Theme.entries.map { it.preferenceValue to themeOptionLabel(it) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        themeChoices.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            ) {
                pair.forEach { (key, label) ->
                    val selected = profile.uiThemeKey == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.green else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(uiThemeKey = key) } }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFF05060A) else colors.text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun OverlayControlsTabContent(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
    librashaderReady: Boolean,
    liveFrameBitmap: Bitmap?,
    onShaderChanged: ((ConsoleSystem, String) -> Unit)?,
) {
    val colors = watermelon
    val context = LocalContext.current

    // Pro Layout Editor button
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.green)
            .clickable {
                val intent = Intent(context, LayoutEditorActivity::class.java).apply { putExtra("system", activeTab.name) }
                context.startActivity(intent)
            }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.OpenWith, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.overlay_editor_btn_fmt, activeTab.label), color = Color(0xFF05060A), fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }

    // Visual Left Control Mode Picker (2 arcade modes on arcade systems, 3 modes on console)
    Text(stringResource(R.string.left_control_mode_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val activeLeftMode = profile.effectiveLeftControlMode(activeTab)
    val leftCards = if (activeTab.isArcadeSystem) {
        listOf(
            Triple(1, R.string.left_mode_arcade_lever, Icons.Filled.SportsEsports),
            Triple(2, R.string.left_mode_arcade_floating, Icons.Filled.ControlCamera),
        )
    } else {
        listOf(
            Triple(0, R.string.left_mode_dpad, Icons.Filled.Gamepad),
            Triple(1, R.string.left_mode_stick, Icons.Filled.SportsEsports),
            Triple(2, R.string.left_mode_floating, Icons.Filled.ControlCamera),
        )
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
    ) {
        leftCards.forEach { (mode, lblRes, icon) ->
            val selected = activeLeftMode == mode
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.3.dp, if (selected) colors.green else colors.line, RoundedCornerShape(11.dp))
                    .clickable {
                        NesPrefs.updateOverlayProfile(activeTab) {
                            it.copy(leftControlMode = mode, useAnalogStick = activeTab.isArcadeSystem || mode != 0)
                        }
                    }
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
            ) {
                Icon(icon, contentDescription = null, tint = if (selected) colors.green else colors.text2, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(lblRes),
                    color = if (selected) colors.green else colors.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                )
            }
        }
    }
    if (activeLeftMode == 2) {
        Text(stringResource(R.string.left_mode_floating_hint), color = colors.text2, fontSize = 11.sp)
    }

    // Switches
    OverlaySwitchRow(stringResource(R.string.overlay_left_handed_mode), null, profile.swapDpadAndStick) { c ->
        NesPrefs.updateOverlayProfile(activeTab) { it.copy(swapDpadAndStick = c) }
    }
    OverlaySwitchRow(stringResource(R.string.overlay_show_right_stick), stringResource(R.string.overlay_show_right_stick_sub), profile.showRightStick) { c ->
        NesPrefs.updateOverlayProfile(activeTab) { it.copy(showRightStick = c) }
    }
    if (profile.showRightStick) {
        val rMapChoices = listOf(
            RightStickMapping.AB_LR to R.string.rstick_map_ab_lr,
            RightStickMapping.DPAD to R.string.rstick_map_dpad,
            RightStickMapping.TURBO_AB to R.string.rstick_map_turbo,
            RightStickMapping.HOTKEYS to R.string.rstick_map_hotkeys,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rMapChoices.chunked(2).forEach { pair ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                ) {
                    pair.forEach { (mapMode, lblRes) ->
                        val selected = RightStickMapping.fromKey(profile.rightStickMapping) == mapMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.green else colors.surface2)
                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(rightStickMapping = mapMode.key) } }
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
            }
        }
    }

    OverlaySwitchRow(stringResource(R.string.overlay_separate_ab), null, profile.separateABButtons) { c ->
        NesPrefs.updateOverlayProfile(activeTab) { it.copy(separateABButtons = c) }
    }
    if (!profile.separateABButtons) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.overlay_ab_spacing), color = colors.text, fontSize = 13.sp)
            Text("${profile.abSpacingPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
        }
        Slider(
            value = profile.abSpacingPercent.toFloat(),
            onValueChange = { v -> NesPrefs.updateOverlayProfile(activeTab) { it.copy(abSpacingPercent = v.toInt().coerceIn(100, 180)) } },
            valueRange = 100f..180f,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
        )
    }
    OverlaySwitchRow(stringResource(R.string.overlay_show_turbo), stringResource(R.string.overlay_show_turbo_sub), profile.showTurboButtons) { c ->
        NesPrefs.updateOverlayProfile(activeTab) { it.copy(showTurboButtons = c) }
    }
    OverlaySwitchRow(stringResource(R.string.overlay_haptics), null, profile.hapticsEnabled) { c ->
        NesPrefs.updateOverlayProfile(activeTab) { it.copy(hapticsEnabled = c) }
    }
    OverlaySwitchRow(stringResource(R.string.overlay_shoulders), null, profile.showPlatformActions || profile.showShoulders) { c ->
        NesPrefs.updateOverlayProfile(activeTab) { it.copy(showPlatformActions = c, showShoulders = c) }
    }
    if (activeTab == ConsoleSystem.FAMICOM) {
        OverlaySwitchRow(stringResource(R.string.overlay_famicom_2p_title), stringResource(R.string.overlay_famicom_2p_sub), profile.famicomTwoPlayerView) { c ->
            NesPrefs.updateOverlayProfile(activeTab) { it.copy(famicomTwoPlayerView = c) }
        }
    }

    val coreCfg = NesPrefs.coreConfigState.value
    OverlaySwitchRow(stringResource(R.string.ctrl_hide_touch_gamepad_title), stringResource(R.string.ctrl_hide_touch_gamepad_sub), coreCfg.hideTouchOnGamepad) { c ->
        NesPrefs.updateCoreConfig { it.copy(hideTouchOnGamepad = c) }
    }
    if (coreCfg.hideTouchOnGamepad) {
        OverlaySwitchRow(stringResource(R.string.keep_hotkeys_on_gamepad_title), stringResource(R.string.keep_hotkeys_on_gamepad_sub), coreCfg.keepHotkeysOnGamepad) { c ->
            NesPrefs.updateCoreConfig { it.copy(keepHotkeysOnGamepad = c) }
        }
    }

    // Layout Presets
    Text(stringResource(R.string.overlay_layout_presets), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OverlayLayoutPreset.entries.forEach { preset ->
            val selected = profile.layoutPreset.equals(preset.key, ignoreCase = true)
            val lblRes = when (preset) {
                OverlayLayoutPreset.CLASSIC_HANDHELD -> R.string.preset_classic_handheld
                OverlayLayoutPreset.WIDE_GRIP -> R.string.preset_wide_grip
                OverlayLayoutPreset.COMPACT_MINIMAL -> R.string.preset_compact_minimal
                OverlayLayoutPreset.FLOATING_GLASS -> R.string.preset_floating_glass
                OverlayLayoutPreset.CUSTOM -> R.string.preset_custom
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(layoutPreset = preset.key) } }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(stringResource(lblRes), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
            }
        }
    }

    OverlayScreenAndShaderSection(
        activeTab = activeTab,
        profile = profile,
        librashaderReady = librashaderReady,
        liveFrameBitmap = liveFrameBitmap,
        onShaderChanged = onShaderChanged,
    )
}

@Composable
private fun OverlaySwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = watermelon
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = colors.text, fontSize = 13.sp)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = colors.text2, fontSize = 10.5.sp)
            }
        }
        WatermelonSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
