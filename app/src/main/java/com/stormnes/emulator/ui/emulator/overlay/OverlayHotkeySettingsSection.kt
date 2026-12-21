@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Upload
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.SystemOverlayProfile
import com.stormnes.emulator.ui.common.WatermelonSwitch
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

@Composable
internal fun OverlayHotkeySettingsSection(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
) {
    val colors = watermelon
    val activePlacement = profile.effectiveHotkeyPlacement()
    val style = OverlayCustomizationKit.applyAccentTint(
        ButtonThemeManager.resolve(profile.buttonStyle),
        profile.customAccentColorHex,
    )
    var editingIconForKey by remember { mutableStateOf<String?>(null) }

    // 1. Live Visual Hotkey Dock Preview Bar
    val orderedKeys = profile.normalizedHotkeyOrder()
    val previewShape = OverlayCustomizationKit.resolveHotkeyShape(profile.hotkeyStyle)
    val scale = profile.hotkeyScale.coerceIn(0.75f, 1.50f)
    val previewBtnDp = (32.dp * scale).coerceIn(24.dp, 40.dp)
    val previewIconDp = (previewBtnDp * 0.54f).coerceIn(13.dp, 22.dp)
    val visibleKeys = if (activePlacement == "minimal") {
        listOf("MENU")
    } else {
        orderedKeys.filter { key ->
            val (_, _, enabled) = resolveHotkeyItemMeta(key, profile)
            enabled && (profile.showQuickStrip || key == "MENU")
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF090D18))
            .border(1.dp, style.glow.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.hotkey_preview_title),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(STORM_HOTKEY_DOCK_BG)
                .border(0.8.dp, STORM_HOTKEY_CRIMSON.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            visibleKeys.forEach { key ->
                val (_, fallbackIcon, _) = resolveHotkeyItemMeta(key, profile)
                val icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[key]) ?: fallbackIcon
                val isMinimal = profile.hotkeyStyle.equals("minimal", ignoreCase = true)
                val itemAccent = when (key) {
                    "MENU" -> Color.White
                    "QUICK_SAVE" -> Color(0xFF38BDF8)
                    "QUICK_LOAD", "REWIND" -> Color(0xFFA855F7)
                    "SCREENSHOT" -> Color(0xFF00E5FF)
                    else -> STORM_HOTKEY_CRIMSON
                }
                val itemRing = if (key == "REWIND") STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON
                Box(
                    modifier = Modifier
                        .size(previewBtnDp)
                        .clip(previewShape)
                        .background(if (isMinimal) Color(0x660F172A) else Color(0xCC111827))
                        .border(if (isMinimal) 0.dp else 1.2.dp, if (isMinimal) Color.Transparent else itemRing.copy(alpha = 0.72f), previewShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = itemAccent, modifier = Modifier.size(previewIconDp))
                }
            }
        }
    }

    // 2. Placement Selector
    Text(
        text = stringResource(R.string.hotkey_placement_title),
        color = colors.text2,
        fontFamily = WatermelonMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    val placementChoices = listOf(
        "pinned_bar" to R.string.hotkey_placement_bar,
        "floating" to R.string.hotkey_placement_floating,
        "minimal" to R.string.hotkey_placement_minimal,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        placementChoices.forEach { (modeKey, labelRes) ->
            val selected = activePlacement == modeKey
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.green else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable {
                        NesPrefs.updateOverlayProfile(activeTab) {
                            it.copy(
                                hotkeyPlacement = modeKey,
                                showQuickStrip = if (modeKey == "minimal") it.showQuickStrip else true,
                            )
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(labelRes),
                    color = if (selected) Color(0xFF05060A) else colors.text,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    // 3. Hotkey Style Chips
    Text(
        text = stringResource(R.string.overlay_section_hotkeys_style),
        color = colors.text2,
        fontFamily = WatermelonMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
        OverlayCustomizationKit.HOTKEY_STYLES.forEach { opt ->
            val selected = profile.hotkeyStyle.equals(opt.key, ignoreCase = true)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.green else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { NesPrefs.updateOverlayProfile(activeTab) { it.copy(hotkeyStyle = opt.key) } }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(opt.labelRes),
                    color = if (selected) Color(0xFF05060A) else colors.text,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }

    // 4. Hotkey Scale Slider (75% - 150%) + Reorderable Rows with Inline Icon Picker
    if (activePlacement != "minimal") {
        val scalePct = (profile.hotkeyScale.coerceIn(0.75f, 1.50f) * 100f).roundToInt()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.hotkey_scale_title), color = colors.text, fontSize = 13.sp)
            Text("$scalePct%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
        }
        Slider(
            value = profile.hotkeyScale.coerceIn(0.75f, 1.50f),
            onValueChange = { v ->
                val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(0.75f, 1.50f)
                NesPrefs.updateOverlayProfile(activeTab) { it.copy(hotkeyScale = snapped) }
            },
            valueRange = 0.75f..1.50f,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
        )

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.overlay_quick_strip), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
            WatermelonSwitch(
                checked = profile.showQuickStrip,
                onCheckedChange = { c -> NesPrefs.updateOverlayProfile(activeTab) { it.copy(showQuickStrip = c) } },
            )
        }

        Text(
            text = stringResource(R.string.hotkey_order_title),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            orderedKeys.forEachIndexed { idx, key ->
                val (label, icon, enabled) = resolveHotkeyItemMeta(key, profile)
                val iconPickerOpen = editingIconForKey == key
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, if (enabled) colors.green.copy(alpha = 0.35f) else colors.line, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(
                            imageVector = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[key]) ?: icon,
                            contentDescription = null,
                            tint = if (enabled) colors.green else colors.text2,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = label,
                            color = if (enabled) colors.text else colors.text2,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (iconPickerOpen) colors.green else colors.surface3)
                                .border(1.dp, if (iconPickerOpen) colors.green else colors.line, RoundedCornerShape(7.dp))
                                .clickable { editingIconForKey = if (iconPickerOpen) null else key },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Palette,
                                contentDescription = stringResource(R.string.overlay_section_button_icons),
                                tint = if (iconPickerOpen) Color(0xFF05060A) else colors.green,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        ReorderArrowButton(
                            icon = Icons.Filled.KeyboardArrowUp,
                            enabled = idx > 0,
                            onClick = {
                                if (idx > 0) {
                                    val next = orderedKeys.toMutableList()
                                    val tmp = next[idx - 1]
                                    next[idx - 1] = next[idx]
                                    next[idx] = tmp
                                    NesPrefs.updateOverlayProfile(activeTab) { it.copy(hotkeyOrder = next) }
                                }
                            },
                        )
                        Spacer(Modifier.width(4.dp))
                        ReorderArrowButton(
                            icon = Icons.Filled.KeyboardArrowDown,
                            enabled = idx < orderedKeys.lastIndex,
                            onClick = {
                                if (idx < orderedKeys.lastIndex) {
                                    val next = orderedKeys.toMutableList()
                                    val tmp = next[idx + 1]
                                    next[idx + 1] = next[idx]
                                    next[idx] = tmp
                                    NesPrefs.updateOverlayProfile(activeTab) { it.copy(hotkeyOrder = next) }
                                }
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        WatermelonSwitch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                NesPrefs.updateOverlayProfile(activeTab) { p -> updateHotkeyVisibility(p, key, checked) }
                            },
                        )
                    }

                    if (iconPickerOpen) {
                        val activeIconKey = profile.buttonIconOverrides[key].orEmpty()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
                            OverlayCustomizationKit.ICON_CHOICES.forEach { choice ->
                                val selected = activeIconKey == choice.key
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) colors.green else colors.surface3)
                                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(8.dp))
                                        .clickable {
                                            NesPrefs.updateOverlayProfile(activeTab) { p ->
                                                val next = p.buttonIconOverrides.toMutableMap()
                                                if (choice.key.isBlank()) next.remove(key) else next[key] = choice.key
                                                p.copy(buttonIconOverrides = next)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (choice.icon != null) {
                                        Icon(choice.icon, contentDescription = null, tint = if (selected) Color(0xFF05060A) else colors.text, modifier = Modifier.size(16.dp))
                                    } else {
                                        Text("Aa", color = if (selected) Color(0xFF05060A) else colors.text, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderArrowButton(
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(colors.surface3)
            .border(1.dp, colors.line, RoundedCornerShape(7.dp))
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun resolveHotkeyItemMeta(
    key: String,
    profile: SystemOverlayProfile,
): Triple<String, ImageVector, Boolean> = when (key) {
    "MENU" -> Triple(stringResource(R.string.qbtn_menu), Icons.Filled.Menu, profile.showMenuBtn)
    "QUICK_SAVE" -> Triple(stringResource(R.string.qbtn_qsave), Icons.Filled.Save, profile.showQuickSaveBtn)
    "QUICK_LOAD" -> Triple(stringResource(R.string.qbtn_qload), Icons.Filled.Upload, profile.showQuickLoadBtn)
    "FAST_FORWARD" -> Triple(stringResource(R.string.qbtn_ff), Icons.Filled.FastForward, profile.showFastForwardBtn)
    "REWIND" -> Triple(stringResource(R.string.qbtn_rewind), Icons.Filled.History, profile.showRewindBtn)
    "SCREENSHOT" -> Triple(stringResource(R.string.qbtn_screenshot), Icons.Filled.CameraAlt, profile.showScreenshotBtn)
    "STICK_TOGGLE" -> Triple(
        stringResource(R.string.left_control_mode_title),
        Icons.Filled.SportsEsports,
        profile.showStickToggleBtn,
    )
    else -> Triple(
        stringResource(R.string.overlay_left_handed_mode),
        Icons.Filled.SwapHoriz,
        profile.showSwapSidesBtn,
    )
}

private fun updateHotkeyVisibility(
    profile: SystemOverlayProfile,
    key: String,
    enabled: Boolean,
): SystemOverlayProfile = when (key) {
    "MENU" -> profile.copy(showMenuBtn = enabled)
    "QUICK_SAVE" -> profile.copy(showQuickSaveBtn = enabled)
    "QUICK_LOAD" -> profile.copy(showQuickLoadBtn = enabled)
    "FAST_FORWARD" -> profile.copy(showFastForwardBtn = enabled)
    "REWIND" -> profile.copy(showRewindBtn = enabled)
    "SCREENSHOT" -> profile.copy(showScreenshotBtn = enabled)
    "STICK_TOGGLE" -> profile.copy(showStickToggleBtn = enabled)
    "SWAP_SIDES" -> profile.copy(showSwapSidesBtn = enabled)
    else -> profile
}
