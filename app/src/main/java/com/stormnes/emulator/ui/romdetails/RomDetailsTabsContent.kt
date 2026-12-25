@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormnes.emulator.ui.romdetails

import android.content.Context
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.stormnes.emulator.model.ConsoleSystem
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RomRepository
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.ui.common.LocalIsTvMode
import com.stormnes.emulator.ui.common.StormFolderPickerDialog
import com.stormnes.emulator.ui.common.StormFolderPickerLogic
import com.stormnes.emulator.ui.common.StormHintTrigger
import com.stormnes.emulator.ui.common.StormPickerMode
import com.stormnes.emulator.ui.common.WatermelonCard
import com.stormnes.emulator.ui.common.WatermelonRowSeparator
import com.stormnes.emulator.ui.common.WatermelonSectionLabel
import com.stormnes.emulator.ui.common.WatermelonSwitch
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.emulator.skin.BezelRepository
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import kotlinx.coroutines.launch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.watermelon
import ru.stormgames.nes.NativeCore
import androidx.compose.ui.platform.LocalResources
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
private enum class RomConfigCategory(val titleRes: Int) {
    ALL(R.string.rom_config_cat_all),
    SYSTEM(R.string.rom_config_cat_system),
    VIDEO(R.string.rom_config_cat_video),
    SCREENS_SKINS(R.string.rom_config_cat_screens),
    AUDIO_CONTROLS(R.string.rom_config_cat_audio),
}

@Composable
fun RomConfigTab(
    rom: RomEntry,
    hasCustomCover: Boolean,
    hasSaveFile: Boolean,
    onToggleFavorite: () -> Unit,
    onSetCustomName: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetCoreOverride: (Int) -> Unit,
    onPickSoftPatch: () -> Unit,
    onClearSoftPatch: () -> Unit,
    onPickCustomCover: () -> Unit,
    onRefreshAutoCover: () -> Unit,
    onResetCustomCover: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onResetPlayStats: () -> Unit,
    onOpenCheats: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val cfg = NesPrefs.coreConfigState.value
    val romKey = remember(rom.uriString) { RomRepository.getRomStorageKey(rom) }
    val romUiPrefs = remember(context) { context.getSharedPreferences("storm_nes_ui_prefs", Context.MODE_PRIVATE) }

    var romFilterOverride by remember(romKey) { mutableIntStateOf(romUiPrefs.getInt("rom_override_filter_$romKey", -1)) }
    var romAspectOverride by remember(romKey) { mutableIntStateOf(romUiPrefs.getInt("rom_override_aspect_$romKey", -1)) }
    val unified = rememberPerGameUnifiedState(romUiPrefs, romKey, rom.coreOverride)
    var pgDialog by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(RomConfigCategory.ALL) }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showVideoFilterDialog by remember { mutableStateOf(false) }
    var showAspectDialog by remember { mutableStateOf(false) }
    var showResetStatsDialog by remember { mutableStateOf(false) }
    var showResetConfigDialog by remember { mutableStateOf(false) }
    var showSkinPicker by remember { mutableStateOf(false) }
    var showBezelPicker by remember { mutableStateOf(false) }
    var showOverlayPicker by remember { mutableStateOf(false) }
    var showTvBezelPicker by remember { mutableStateOf<ConsoleSystem?>(null) }
    var pendingBezelSystem by remember { mutableStateOf(rom.consoleSystem) }
    val bezelScope = rememberCoroutineScope()
    val isTv = LocalIsTvMode.current
    val importBezelUri: (android.net.Uri, ConsoleSystem) -> Unit = { uri, targetSys ->
        bezelScope.launch {
            BezelRepository.importCustomBezel(context, uri, targetSys)?.let { path ->
                NesPrefs.updateOverlayProfile(targetSys) {
                    it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = path)
                }
            }
        }
    }
    val bezelImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importBezelUri(uri, pendingBezelSystem)
    }

    val filterOptions = listOf(
        -1 to R.string.use_global_setting,
        NativeCore.FILTER_NEAREST to R.string.filter_nearest,
        NativeCore.FILTER_BILINEAR to R.string.filter_bilinear,
        NativeCore.FILTER_LCD_GRID to R.string.filter_lcd_grid,
        NativeCore.FILTER_CRT_SCANLINES to R.string.filter_crt_scanlines,
        NativeCore.FILTER_RGB_SUBPIXEL to R.string.filter_rgb_subpixel,
        NativeCore.FILTER_XBRZ_LITE to R.string.filter_xbrz_lite,
        NativeCore.FILTER_SHARP_BILINEAR to R.string.filter_sharp_bilinear,
        NativeCore.FILTER_FSR1 to R.string.filter_fsr1,
        NativeCore.FILTER_FSR3 to R.string.filter_fsr3,
    )
    val aspectOptions = listOf(
        -1 to R.string.use_global_setting,
        0 to R.string.vid_aspect_orig,
        1 to R.string.vid_aspect_int,
        2 to R.string.vid_aspect_full,
    )

    val globalFilterRes = filterOptions.firstOrNull { it.first == cfg.videoFilter }?.second ?: R.string.filter_rgb_subpixel
    val globalAspectRes = aspectOptions.firstOrNull { it.first == cfg.aspectMode }?.second ?: R.string.vid_aspect_orig
    val filterSummary = if (romFilterOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalFilterRes))
    } else {
        stringResource(filterOptions.firstOrNull { it.first == romFilterOverride }?.second ?: globalFilterRes)
    }
    val aspectSummary = if (romAspectOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalAspectRes))
    } else {
        stringResource(aspectOptions.firstOrNull { it.first == romAspectOverride }?.second ?: globalAspectRes)
    }

    val activeOverridesCount = listOf(
        rom.customName.isNotBlank(),
        rom.softPatchUri.isNotBlank(),
        romFilterOverride != -1,
        romAspectOverride != -1,
    ).count { it } + unified.activeCount

    val showSystem = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.SYSTEM
    val showVideo = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.VIDEO
    val showScreens = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.SCREENS_SKINS
    val showAudio = selectedCategory == RomConfigCategory.ALL || selectedCategory == RomConfigCategory.AUDIO_CONTROLS

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Summary Banner Card (1:1 STORM DS)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (activeOverridesCount > 0) colors.green.copy(alpha = 0.12f) else colors.surface2)
                .border(
                    width = 1.dp,
                    color = if (activeOverridesCount > 0) colors.green.copy(alpha = 0.45f) else colors.line,
                    shape = RoundedCornerShape(12.dp),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (activeOverridesCount > 0) colors.green.copy(alpha = 0.22f) else colors.surface3),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (activeOverridesCount > 0) Icons.Filled.CheckCircle else Icons.Filled.Tune,
                        contentDescription = null,
                        tint = if (activeOverridesCount > 0) colors.green else colors.text3,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (activeOverridesCount > 0) {
                            stringResource(R.string.rom_config_overrides_active, activeOverridesCount)
                        } else {
                            stringResource(R.string.rom_config_overrides_none)
                        },
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Horizontal RomConfigCategory Filter Chip Strip (1:1 STORM DS)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RomConfigCategory.entries.forEach { cat ->
                val isSelected = selectedCategory == cat
                val catSrc = remember(cat) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) colors.green.copy(alpha = 0.22f) else colors.surface2)
                        .border(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            color = if (isSelected) colors.green else colors.line,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .stormTvFocusRing(catSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = catSrc, indication = LocalIndication.current) { selectedCategory = cat }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(cat.titleRes),
                        color = if (isSelected) colors.green else colors.text2,
                        fontSize = 11.5.sp,
                        fontFamily = SpaceGrotesk,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        if (showSystem) {
            ConfigSection(title = stringResource(R.string.rom_config_section_profile)) {
                if (!rom.isCloudSgw) {
                    ConfigRow(
                        title = stringResource(R.string.rom_config_custom_name),
                        value = rom.customName.ifBlank { rom.displayTitle },
                        showDivider = false,
                        onClick = { showRenameDialog = true },
                    )
                }
                ConfigToggleRow(
                    title = stringResource(R.string.filter_favorites),
                    subtitle = stringResource(R.string.v870_ctx_sub_pin),
                    isOn = rom.isFavorite,
                    showDivider = !rom.isCloudSgw,
                    onToggle = { onToggleFavorite() },
                )
                if (!rom.isCloudSgw) {
                    ConfigRow(
                        title = stringResource(R.string.custom_cover_pick),
                        value = stringResource(R.string.v870_ctx_sub_set_cover),
                        showDivider = true,
                        onClick = onPickCustomCover,
                    )
                    ConfigRow(
                        title = stringResource(R.string.ctx_refresh_cover),
                        value = stringResource(R.string.ctx_sub_refresh_cover),
                        showDivider = true,
                        onClick = onRefreshAutoCover,
                    )
                    if (hasCustomCover) {
                        ConfigRow(
                            title = stringResource(R.string.custom_cover_reset),
                            value = stringResource(R.string.reset),
                            showDivider = true,
                            onClick = onResetCustomCover,
                        )
                    }
                }
            }

            if (!rom.isCloudSgw) {
                ConfigSection(title = stringResource(R.string.rom_config_section_system)) {
                    ConfigRow(
                        title = stringResource(R.string.ctx_patch),
                        value = if (rom.softPatchUri.isNotBlank()) {
                            rom.softPatchUri.substringAfterLast('/')
                        } else {
                            stringResource(R.string.rom_config_patch_none)
                        },
                        showDivider = false,
                        onClick = onPickSoftPatch,
                    )
                    if (rom.softPatchUri.isNotBlank()) {
                        ConfigRow(
                            title = stringResource(R.string.rom_config_clear_patch),
                            value = ".ips / .ups / .bps",
                            showDivider = true,
                            onClick = onClearSoftPatch,
                        )
                    }
                }
            }
            PerGameCoreAndCompilerRows(
                state = unified,
                onOpenCoreDialog = { pgDialog = "core" },
                onOpenCompilerDialog = { pgDialog = "compiler" },
            )
        }

        if (showVideo) {
            val effectiveAspect = if (romAspectOverride == -1) cfg.aspectMode else romAspectOverride
            val aspectHint = stringResource(
                when (effectiveAspect) {
                    1 -> R.string.vid_aspect_int_desc
                    2 -> R.string.vid_aspect_full_desc
                    else -> R.string.vid_aspect_orig_desc
                },
            )
            ConfigSection(title = stringResource(R.string.set_video_title)) {
                ConfigRow(
                    title = stringResource(R.string.vid_builtin_filter),
                    value = filterSummary,
                    showDivider = false,
                    hintMessage = stringResource(R.string.video_interlock_banner_builtin),
                    onClick = { showVideoFilterDialog = true },
                )
                ConfigRow(
                    title = stringResource(R.string.vid_aspect),
                    value = aspectSummary,
                    showDivider = true,
                    hintMessage = aspectHint,
                    onClick = { showAspectDialog = true },
                )
                PerGameResScaleRow(state = unified, onOpenDialog = { pgDialog = "res" })
                PerGameShaderOverrideRow(rom = rom, state = unified, onOpenDialog = { pgDialog = "shader" })
            }
        }

        if (showScreens) {
            val skinEnabled = NesPrefs.coreConfigState.value.consoleSkinEnabled
            ConfigSection(title = stringResource(R.string.rom_config_cat_screens)) {
                ConfigToggleRow(
                    title = stringResource(R.string.ctrl_skin_enabled),
                    subtitle = stringResource(R.string.ctrl_skin_enabled_sub),
                    isOn = skinEnabled,
                    showDivider = false,
                    hintMessage = stringResource(R.string.ctrl_skin_enabled_sub),
                    onToggle = { c -> NesPrefs.setConsoleSkinEnabled(c) },
                )
                ConfigRow(
                    title = stringResource(R.string.ctrl_skin_fmt, rom.consoleSystem.label),
                    value = if (skinEnabled) stringResource(R.string.skin_subtitle) else stringResource(R.string.disabled),
                    showDivider = true,
                    onClick = { showSkinPicker = true },
                )
                ConfigRow(
                    title = stringResource(R.string.ctrl_bezel_fmt, rom.consoleSystem.label),
                    value = stringResource(SystemBezelStyle.fromKey(NesPrefs.overlayStateFor(rom.consoleSystem).value.bezelStyle).labelRes),
                    showDivider = true,
                    onClick = { showBezelPicker = true },
                )
                ConfigRow(
                    title = stringResource(R.string.ctrl_overlay_fmt, rom.consoleSystem.label),
                    value = stringResource(R.string.overlay_subtitle),
                    showDivider = true,
                    onClick = { showOverlayPicker = true },
                )
                PerGameBezelSkinOverrideRows(
                    rom = rom,
                    state = unified,
                    onOpenBezelDialog = { pgDialog = "bezel" },
                    onOpenSkinDialog = { pgDialog = "skin" },
                )
            }
        }

        if (showAudio) {
            PerGameAudioControlsCheatsSections(
                rom = rom,
                romKey = romKey,
                state = unified,
                onOpenLatency = { pgDialog = "latency" },
                onOpenPanorama = { pgDialog = "panorama" },
                onOpenLayoutPreset = { pgDialog = "preset" },
                onOpenDpadStyle = { pgDialog = "dpad" },
                onOpenCheats = onOpenCheats,
            )
        }

        RomSavesAndResetSections(
            showAudio = showAudio,
            hasSaveFile = hasSaveFile,
            activeOverridesCount = activeOverridesCount,
            showResetSection = activeOverridesCount > 0 || selectedCategory == RomConfigCategory.ALL,
            onSendSaveFile = onSendSaveFile,
            onImportSaveFile = onImportSaveFile,
            onShowResetStats = { showResetStatsDialog = true },
            onShowResetConfig = { showResetConfigDialog = true },
        )

        Spacer(Modifier.height(16.dp))
    }

    RomConfigDialogs(
        rom = rom,
        romKey = romKey,
        romUiPrefs = romUiPrefs,
        filterOptions = filterOptions,
        aspectOptions = aspectOptions,
        globalFilterRes = globalFilterRes,
        globalAspectRes = globalAspectRes,
        romFilterOverride = romFilterOverride,
        romAspectOverride = romAspectOverride,
        showSkinPicker = showSkinPicker,
        showBezelPicker = showBezelPicker,
        showOverlayPicker = showOverlayPicker,
        showRenameDialog = showRenameDialog,
        showVideoFilterDialog = showVideoFilterDialog,
        showAspectDialog = showAspectDialog,
        showResetStatsDialog = showResetStatsDialog,
        showResetConfigDialog = showResetConfigDialog,
        onDismissSkinPicker = { showSkinPicker = false },
        onDismissBezelPicker = { showBezelPicker = false },
        onImportBezelPng = { targetSys ->
            pendingBezelSystem = targetSys
            if (isTv) {
                showTvBezelPicker = targetSys
            } else {
                StormFolderPickerLogic.safeLaunchSaf(bezelImportLauncher, arrayOf("image/*")) {
                    showTvBezelPicker = targetSys
                }
            }
        },
        onDismissOverlayPicker = { showOverlayPicker = false },
        onDismissRename = { showRenameDialog = false },
        onSetCustomName = onSetCustomName,
        onFilterOverrideChange = { romFilterOverride = it },
        onDismissVideoFilter = { showVideoFilterDialog = false },
        onAspectOverrideChange = { romAspectOverride = it },
        onDismissAspect = { showAspectDialog = false },
        onResetPlayStats = onResetPlayStats,
        onDismissResetStats = { showResetStatsDialog = false },
        onResetAllConfig = {
            onSetCoreOverride(-1)
            if (rom.softPatchUri.isNotBlank()) onClearSoftPatch()
            romFilterOverride = -1
            romAspectOverride = -1
            unified.resetAll()
            romUiPrefs.edit()
                .remove("rom_override_filter_$romKey")
                .remove("rom_override_aspect_$romKey")
                .apply()
            showResetConfigDialog = false
        },
        onDismissResetConfig = { showResetConfigDialog = false },
    )
    PerGameUnifiedDialogs(
        state = unified,
        showCore = pgDialog == "core",
        showCompiler = pgDialog == "compiler",
        showResScale = pgDialog == "res",
        showShader = pgDialog == "shader",
        showBezel = pgDialog == "bezel",
        showSkin = pgDialog == "skin",
        showLatency = pgDialog == "latency",
        showPanorama = pgDialog == "panorama",
        showLayoutPreset = pgDialog == "preset",
        showDpadStyle = pgDialog == "dpad",
        onSetCoreOverride = onSetCoreOverride,
        onDismissAll = { pgDialog = "" },
    )
    showTvBezelPicker?.let { targetSys ->
        StormFolderPickerDialog(
            mode = StormPickerMode.FILE,
            allowedExtensions = setOf("png", "webp", "jpg", "jpeg"),
            onSelectUri = { uri -> importBezelUri(uri, targetSys) },
            onDismiss = { showTvBezelPicker = null },
        )
    }
}

@Composable
internal fun ConfigSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (title != null) {
            WatermelonSectionLabel(title)
        } else {
            Spacer(Modifier.size(12.dp))
        }
        WatermelonCard(content = content)
    }
}

@Composable
internal fun ConfigRow(
    title: String,
    value: String,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    hintMessage: String? = null,
    onClick: () -> Unit,
) {
    val colors = watermelon
    if (showDivider) {
        WatermelonRowSeparator()
    }
    val rowSrc = remember(title) { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(8.dp))
            .let { if (enabled) it.clickable(interactionSource = rowSrc, indication = LocalIndication.current, onClick = onClick) else it }
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.text,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!hintMessage.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            StormHintTrigger(title = title, message = hintMessage)
        }
        Spacer(Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.widthIn(max = 200.dp),
        ) {
            Text(
                text = value,
                color = colors.text2,
                fontSize = 12.5.sp,
                lineHeight = 15.sp,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier.size(17.dp).padding(start = 1.dp),
            )
        }
    }
}

@Composable
internal fun ConfigToggleRow(
    title: String,
    subtitle: String? = null,
    isOn: Boolean,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    hintMessage: String? = null,
    onToggle: (Boolean) -> Unit,
) {
    val colors = watermelon
    if (showDivider) {
        WatermelonRowSeparator()
    }
    val rowSrc = remember(title) { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(8.dp))
            .let { if (enabled) it.clickable(interactionSource = rowSrc, indication = LocalIndication.current) { onToggle(!isOn) } else it }
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = colors.text3,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (!hintMessage.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            StormHintTrigger(title = title, message = hintMessage)
        }
        Spacer(Modifier.width(16.dp))
        WatermelonSwitch(
            checked = isOn,
            onCheckedChange = if (enabled) onToggle else null,
            enabled = enabled,
        )
    }
}
