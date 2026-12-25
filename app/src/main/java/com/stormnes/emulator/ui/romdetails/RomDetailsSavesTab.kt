package com.stormnes.emulator.ui.romdetails

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.ui.common.StormChoiceOption
import com.stormnes.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormnes.emulator.ui.common.StormDsDialogScaffold
import com.stormnes.emulator.ui.common.StormSettingsChoiceDialog
import com.stormnes.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormnes.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormnes.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.watermelon
import androidx.compose.ui.platform.LocalResources
@Composable
internal fun RomSavesAndResetSections(
    showAudio: Boolean,
    hasSaveFile: Boolean,
    activeOverridesCount: Int,
    showResetSection: Boolean,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onShowResetStats: () -> Unit,
    onShowResetConfig: () -> Unit,
) {
        if (showAudio) {
            ConfigSection(title = stringResource(R.string.rom_config_section_saves)) {
                ConfigRow(
                    title = stringResource(R.string.rom_action_send_save_file),
                    value = stringResource(if (hasSaveFile) R.string.v870_ctx_sub_backup_sav else R.string.rom_save_file_missing),
                    showDivider = false,
                    onClick = onSendSaveFile,
                )
                ConfigRow(
                    title = stringResource(R.string.rom_action_import_save_file),
                    value = stringResource(R.string.v870_ctx_sub_restore_sav),
                    showDivider = true,
                    onClick = onImportSaveFile,
                )
                ConfigRow(
                    title = stringResource(R.string.rom_config_reset_stats),
                    value = stringResource(R.string.reset),
                    showDivider = true,
                    onClick = { onShowResetStats() },
                )
            }
        }

        if (showResetSection) {
            ConfigSection(title = stringResource(R.string.reset)) {
                ConfigRow(
                    title = stringResource(R.string.rom_config_reset_all),
                    value = stringResource(R.string.reset),
                    enabled = activeOverridesCount > 0,
                    showDivider = false,
                    hintMessage = stringResource(R.string.pg_reset_hint),
                    onClick = { onShowResetConfig() },
                )
            }
        }
}

@Composable
internal fun RomConfigDialogs(
    rom: RomEntry,
    romKey: String,
    romUiPrefs: android.content.SharedPreferences,
    filterOptions: List<Pair<Int, Int>>,
    aspectOptions: List<Pair<Int, Int>>,
    globalFilterRes: Int,
    globalAspectRes: Int,
    romFilterOverride: Int,
    romAspectOverride: Int,
    showSkinPicker: Boolean,
    showBezelPicker: Boolean,
    showOverlayPicker: Boolean,
    showRenameDialog: Boolean,
    showVideoFilterDialog: Boolean,
    showAspectDialog: Boolean,
    showResetStatsDialog: Boolean,
    showResetConfigDialog: Boolean,
    onDismissSkinPicker: () -> Unit,
    onDismissBezelPicker: () -> Unit,
    onImportBezelPng: (ConsoleSystem) -> Unit,
    onDismissOverlayPicker: () -> Unit,
    onDismissRename: () -> Unit,
    onSetCustomName: (String) -> Unit,
    onFilterOverrideChange: (Int) -> Unit,
    onDismissVideoFilter: () -> Unit,
    onAspectOverrideChange: (Int) -> Unit,
    onDismissAspect: () -> Unit,
    onResetPlayStats: () -> Unit,
    onDismissResetStats: () -> Unit,
    onResetAllConfig: () -> Unit,
    onDismissResetConfig: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    if (showSkinPicker) {
        ConsoleSkinPickerDialog(
            initialSystem = rom.consoleSystem,
            onDismiss = onDismissSkinPicker,
        )
    }

    if (showBezelPicker) {
        BezelPickerDialog(
            initialSystem = rom.consoleSystem,
            onDismiss = onDismissBezelPicker,
            onImportCustomPng = onImportBezelPng,
        )
    }

    if (showOverlayPicker) {
        OverlayPickerDialog(
            initialSystem = rom.consoleSystem,
            onDismiss = onDismissOverlayPicker,
        )
    }

    if (showRenameDialog) {
        var draftName by remember(rom.customName) { mutableStateOf(rom.customName.ifBlank { rom.displayTitle }) }
        val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
        StormDsDialogScaffold(
            onDismiss = onDismissRename,
            title = stringResource(R.string.rom_config_custom_name),
            icon = Icons.Filled.Edit,
            maxWidth = 420.dp,
            maxHeightFraction = 0.85f,
            fillHeight = false,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.2.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    if (draftName.isEmpty()) {
                        Text(
                            text = stringResource(R.string.rom_config_custom_name_hint),
                            color = colors.text3,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(colors.green),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable {
                                onSetCustomName("")
                                onDismissRename()
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.rom_config_reset_name),
                            color = colors.text2,
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.green)
                            .clickable {
                                val clean = draftName.trim()
                                onSetCustomName(if (clean == rom.displayTitle) "" else clean)
                                onDismissRename()
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            color = onAccent,
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showVideoFilterDialog) {
        val currentIdx = filterOptions.indexOfFirst { it.first == romFilterOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_builtin_filter),
            icon = Icons.Filled.Palette,
            options = filterOptions.map { (id, resId) ->
                val title = if (id == -1) {
                    stringResource(R.string.use_global_with_value_fmt, stringResource(globalFilterRes))
                } else {
                    stringResource(resId)
                }
                StormChoiceOption(title = title)
            },
            selectedIndex = currentIdx,
            onSelect = { idx ->
                val chosen = filterOptions.getOrElse(idx) { filterOptions.first() }.first
                onFilterOverrideChange(chosen)
                if (chosen == -1) {
                    romUiPrefs.edit().remove("rom_override_filter_$romKey").apply()
                } else {
                    romUiPrefs.edit().putInt("rom_override_filter_$romKey", chosen).apply()
                }
            },
            onDismiss = onDismissVideoFilter,
        )
    }

    if (showAspectDialog) {
        val currentIdx = aspectOptions.indexOfFirst { it.first == romAspectOverride }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_aspect),
            icon = Icons.Filled.AspectRatio,
            options = aspectOptions.map { (id, resId) ->
                val title = if (id == -1) {
                    stringResource(R.string.use_global_with_value_fmt, stringResource(globalAspectRes))
                } else {
                    stringResource(resId)
                }
                StormChoiceOption(title = title)
            },
            selectedIndex = currentIdx,
            onSelect = { idx ->
                val chosen = aspectOptions.getOrElse(idx) { aspectOptions.first() }.first
                onAspectOverrideChange(chosen)
                if (chosen == -1) {
                    romUiPrefs.edit().remove("rom_override_aspect_$romKey").apply()
                } else {
                    romUiPrefs.edit().putInt("rom_override_aspect_$romKey", chosen).apply()
                }
            },
            onDismiss = onDismissAspect,
        )
    }

    if (showResetStatsDialog) {
        StormDsCompactConfirmDialog(
            onDismiss = onDismissResetStats,
            onConfirm = {
                onResetPlayStats()
                onDismissResetStats()
                Toast.makeText(context, resources.getString(R.string.rom_config_stats_reset_done), Toast.LENGTH_SHORT).show()
            },
            title = stringResource(R.string.rom_config_reset_stats),
            message = stringResource(R.string.rom_config_reset_stats_confirm),
            icon = Icons.Filled.RestartAlt,
            iconTint = colors.red,
            cancelLabel = stringResource(R.string.cancel),
            confirmLabel = stringResource(R.string.ok),
            confirmColor = colors.red,
        )
    }

    if (showResetConfigDialog) {
        StormDsCompactConfirmDialog(
            onDismiss = onDismissResetConfig,
            onConfirm = onResetAllConfig,
            title = stringResource(R.string.rom_config_reset_all),
            message = stringResource(R.string.rom_config_reset_all_confirm),
            icon = Icons.Filled.RestartAlt,
            iconTint = colors.red,
            cancelLabel = stringResource(R.string.cancel),
            confirmLabel = stringResource(R.string.reset),
            confirmColor = colors.red,
        )
    }
}
