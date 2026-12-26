package com.stormnes.emulator.ui.settings

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.stormnes.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import com.stormnes.emulator.ui.theme.TvCalibrationMode
import com.stormnes.emulator.ui.theme.StormTvCalibrationFullscreenDialog
import com.stormnes.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
import androidx.compose.ui.platform.LocalResources
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RetroArchShaderPreset
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.ui.common.NES_PALETTE_RES_IDS
import com.stormnes.emulator.ui.common.StormChoiceOption
import com.stormnes.emulator.ui.common.StormDsPreferenceCard
import com.stormnes.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormnes.emulator.ui.common.StormDsPreferenceCategory
import com.stormnes.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormnes.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormnes.emulator.ui.theme.watermelon
import com.stormnes.emulator.vulkandriver.GraphicsTelemetry
import com.stormnes.emulator.vulkandriver.VulkanDriverManager
import ru.stormgames.nes.NativeCore
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun SettingsVideoSection(
    cfg: NesCoreConfig,
    gfxTelemetry: GraphicsTelemetry,
    librashaderReady: Boolean,
    shaderTabSystem: ConsoleSystem,
    shaderPresets: List<RetroArchShaderPreset>,
    displayRefreshHz: Float,
    onUpdateConfig: ((NesCoreConfig) -> NesCoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onOpenVulkanDriverSheet: () -> Unit,
    onImportShader: (ConsoleSystem) -> Unit,
    onOpenBezelDialog: ((ConsoleSystem) -> Unit)? = null,
) {
    val colors = watermelon
    val vkSupported = gfxTelemetry.vulkanSupported
    val vkGpuName = gfxTelemetry.gpuName
    val resDimsMap = mapOf(1 to "256x240", 2 to "512x480", 3 to "768x720", 4 to "1024x960")
    val activeResDim = resDimsMap[cfg.resolutionScale.coerceIn(1, 4)] ?: "256x240"

    val rendererOptions = listOf(
        StormChoiceOption(title = "OpenGL", enabled = true),
        StormChoiceOption(title = "Vulkan", enabled = vkSupported),
    )
    val effectiveRendererIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
    val activeRendererSummary = rendererOptions[effectiveRendererIdx].title

    StormDsPreferenceCategory(stringResource(R.string.vid_renderer_section))
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_renderer_title),
        summary = activeRendererSummary,
        onClick = { onOpenChoice(SettingsChoiceKind.RENDERER) },
    )

    val vkVer = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" }
    val glesSummary = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion)
    val vkSummary = if (vkSupported) {
        stringResource(R.string.vid_min_vk_fmt, vkVer)
    } else {
        stringResource(R.string.vid_vk_not_supported)
    }
    StormDsPreferenceCard(
        title = vkGpuName.ifBlank { stringResource(R.string.vid_gpu_info_title) },
        summary = listOf(glesSummary, vkSummary, gfxTelemetry.driverInfo.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" \u2022 "),
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_scale),
        summary = stringResource(R.string.vid_scale_native_res_fmt, cfg.resolutionScale, activeResDim),
        onClick = { onOpenChoice(SettingsChoiceKind.RESOLUTION_SCALE) },
    )

    if (vkSupported || cfg.graphicsBackend == 1) {
        StormDsPreferenceCategory(stringResource(R.string.vid_vulkan_driver_cat))
        val installedDrivers = NesPrefs.installedVulkanDriversState.value
        val activeDriverObj = cfg.customVulkanDriverPath.takeIf { it.isNotBlank() }?.let { path ->
            VulkanDriverManager.findInstalledDriverByPath(path, installedDrivers)
        }
        val hasValidCustomDriver = cfg.customVulkanDriverPath.isNotBlank() && File(cfg.customVulkanDriverPath).isFile
        val activeDriverSub = if (!hasValidCustomDriver) {
            stringResource(R.string.vid_driver_active_system)
        } else {
            val name = activeDriverObj?.formattedDetailedLabel() ?: File(cfg.customVulkanDriverPath).name
            stringResource(R.string.vid_driver_active_custom_fmt, name)
        }
        StormDsPreferenceCard(
            title = stringResource(R.string.vk_mgr_title),
            summary = activeDriverSub,
            onClick = onOpenVulkanDriverSheet,
            trailing = if (hasValidCustomDriver) {
                {
                    val resetSrc = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.red.copy(alpha = 0.2f))
                            .stormTvFocusRing(resetSrc, shape = RoundedCornerShape(8.dp))
                            .clickable(interactionSource = resetSrc, indication = LocalIndication.current) { VulkanDriverManager.setSystemDriver() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(stringResource(R.string.reset), color = colors.red, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                null
            },
        )
    }

    val upscalers = listOf(
        NativeCore.UPSCALE_NONE to stringResource(R.string.upscaler_nearest),
        NativeCore.UPSCALE_XBRZ to stringResource(R.string.upscaler_xbrz),
        NativeCore.UPSCALE_SCALE_EPX to stringResource(R.string.upscaler_scale2x),
        NativeCore.UPSCALE_MMPX to stringResource(R.string.upscaler_mmpx),
        NativeCore.UPSCALE_LCD_HD to stringResource(R.string.upscaler_lcd_hd),
        NativeCore.UPSCALE_CRT_HD to stringResource(R.string.upscaler_crt_hd),
    )
    val activeUpscalerLabel = upscalers.firstOrNull { it.first == cfg.upscaleMode }?.second
        ?: upscalers.first().second
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_upscaler),
        summary = activeUpscalerLabel,
        onClick = { onOpenChoice(SettingsChoiceKind.UPSCALER) },
    )

    val aspectLabel = stringResource(
        when (cfg.aspectMode) {
            1 -> R.string.vid_aspect_int
            2 -> R.string.vid_aspect_full
            else -> R.string.vid_aspect_orig
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_aspect),
        summary = aspectLabel,
        onClick = { onOpenChoice(SettingsChoiceKind.ASPECT_MODE) },
    )

    val activeTabSlangp = NesPrefs.overlayStateFor(shaderTabSystem).value.retroArchShaderPath
    val anySlangpPath = activeTabSlangp.ifBlank {
        ConsoleSystem.entries
            .map { NesPrefs.overlayStateFor(it).value.retroArchShaderPath }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }
    val clearAllSlangp: () -> Unit = {
        ConsoleSystem.entries.forEach { sys ->
            NesPrefs.updateOverlayProfile(sys) { it.copy(retroArchShaderPath = "") }
        }
        runCatching { NativeCore.nativeSetRetroArchShader("") }
    }
    val interlock = computeVideoInterlockState(
        cfg = cfg,
        activeSlangpPath = anySlangpPath,
        effectiveFilter = cfg.videoFilter,
        isVulkan = cfg.graphicsBackend == 1,
        displayRefreshHz = displayRefreshHz,
        fsrQualityMode = cfg.fsrQualityMode,
        fsrSharpness = cfg.fsrSharpness,
    )

    val depthModeResList = listOf(
        R.string.vid_depth3d_mode_off,
        R.string.vid_depth3d_mode_gyro,
        R.string.vid_depth3d_mode_anaglyph,
        R.string.vid_depth3d_mode_sbs,
    )
    StormDsPreferenceCategory(stringResource(R.string.vid_depth3d_section))
    val depthLocked = cfg.consoleSkinEnabled || cfg.aspectMode == 2 || interlock.isMaxPerformance
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_depth3d_mode_title),
        summary = if (depthLocked) stringResource(R.string.video_interlock_locked_by_skin) else stringResource(depthModeResList[cfg.depth3dMode.coerceIn(0, 3)]),
        enabled = !depthLocked,
        onClick = { onOpenChoice(SettingsChoiceKind.DEPTH3D_MODE) },
    )
    if (cfg.depth3dMode != 0) {
        StormDsPreferenceCard(
            title = stringResource(R.string.vid_depth3d_strength_title),
            summary = "${cfg.depth3dStrength}%",
            onClick = { onOpenChoice(SettingsChoiceKind.DEPTH3D_STRENGTH) },
        )
    }

    StormDsPreferenceCategory(stringResource(R.string.vid_cat_color_effects))
    val ccModes = listOf(
        NativeCore.CC_DISABLED to R.string.cc_off,
        NativeCore.CC_CORRECT_CURVES to R.string.cc_curves,
        NativeCore.CC_MODERN_BALANCED to R.string.cc_modern_balanced,
        NativeCore.CC_MODERN_BOOST to R.string.cc_modern_boost,
        NativeCore.CC_REDUCE_CONTRAST to R.string.cc_reduce_contrast,
        NativeCore.CC_LOW_CONTRAST to R.string.cc_low_contrast,
        NativeCore.CC_MODERN_ACCURATE to R.string.cc_modern_accurate,
    )
    val activeCcRes = ccModes.firstOrNull { it.first == cfg.colorCorrectionMode }?.second ?: R.string.cc_off
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_color_correction_title),
        summary = stringResource(activeCcRes),
        onClick = { onOpenChoice(SettingsChoiceKind.COLOR_CORRECTION) },
    )

    val nesPalIdx = cfg.nesPalette.coerceIn(0, NES_PALETTE_RES_IDS.lastIndex)
    StormDsPreferenceCard(
        title = stringResource(R.string.nes_palette_title),
        summary = "${nesPalIdx + 1}/${NES_PALETTE_RES_IDS.size} - ${stringResource(NES_PALETTE_RES_IDS[nesPalIdx])}",
        onClick = { onOpenChoice(SettingsChoiceKind.NES_PALETTE) },
    )

    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.nes_remove_sprite_limit),
        summary = stringResource(R.string.nes_remove_sprite_limit_sub),
        checked = cfg.removeSpriteLimit,
        onCheckedChange = { c -> onUpdateConfig { it.copy(removeSpriteLimit = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.nes_overscan_crop),
        summary = stringResource(R.string.nes_overscan_crop_sub),
        checked = cfg.overscanCrop,
        onCheckedChange = { c -> onUpdateConfig { it.copy(overscanCrop = c) } },
    )

    val builtinFilters = listOf(
        NativeCore.FILTER_RGB_SUBPIXEL to R.string.filter_rgb_subpixel,
        NativeCore.FILTER_LCD_GRID to R.string.filter_lcd_grid,
        NativeCore.FILTER_SHARP_BILINEAR to R.string.filter_sharp_bilinear,
        NativeCore.FILTER_CRT_SCANLINES to R.string.filter_crt_scanlines,
        NativeCore.FILTER_XBRZ_LITE to R.string.filter_xbrz_lite,
        NativeCore.FILTER_NEAREST to R.string.filter_nearest,
        NativeCore.FILTER_BILINEAR to R.string.filter_bilinear,
        NativeCore.FILTER_FSR1 to R.string.filter_fsr1,
        NativeCore.FILTER_FSR3 to R.string.filter_fsr3,
    )
    val activeFilterRes = builtinFilters.firstOrNull { it.first == cfg.videoFilter }?.second
        ?: builtinFilters.first().second
    val activeFilterLabel = stringResource(activeFilterRes)
    val activeShaderPath = NesPrefs.overlayStateFor(shaderTabSystem).value.retroArchShaderPath
    val matchedPreset = shaderPresets.firstOrNull { it.path == activeShaderPath }
    val activeShaderPresetLabel = when {
        matchedPreset != null && matchedPreset.displayNameRes != 0 -> stringResource(matchedPreset.displayNameRes)
        matchedPreset != null -> matchedPreset.displayName
        activeShaderPath.isNotBlank() -> File(activeShaderPath).nameWithoutExtension
        else -> activeFilterLabel
    }

    StormDsPreferenceCategory(stringResource(R.string.vid_shaders))
    if (interlock.hasActiveSlangp || interlock.isMaxPerformance || (interlock.isFsrFilter && interlock.isVulkan) || interlock.builtinFiltersLocked) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VideoInterlockBanner(
                state = interlock,
                onClearSlangp = clearAllSlangp,
                onSwitchToBalanced = { applyBalancedProfile() },
            )
            if (interlock.builtinFiltersLocked) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_locked_by_slangp),
                    actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                    isWarning = true,
                    onAction = clearAllSlangp,
                )
            }
        }
    }

    val libraTag = stringResource(if (librashaderReady) R.string.set_librashader_active else R.string.set_librashader_fallback)
    StormDsPreferenceCard(
        title = stringResource(R.string.shader_gallery_title),
        summary = "$activeShaderPresetLabel \u2022 $libraTag",
        onClick = { onOpenChoice(SettingsChoiceKind.SHADER_PRESET) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_shader_system),
        summary = shaderTabSystem.label,
        onClick = { onOpenChoice(SettingsChoiceKind.SHADER_SYSTEM) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_import_shader),
        summary = if (activeShaderPath.isNotBlank()) File(activeShaderPath).name else ".slangp",
        onClick = { onImportShader(shaderTabSystem) },
    )

    val fsrQualities = listOf(
        NativeCore.FSR_QUALITY_NATIVE to R.string.vid_fsr_q_native,
        NativeCore.FSR_QUALITY_SUPER_QUALITY to R.string.vid_fsr_q_super,
        NativeCore.FSR_QUALITY_QUALITY to R.string.vid_fsr_q_quality,
        NativeCore.FSR_QUALITY_BALANCED to R.string.vid_fsr_q_balanced,
        NativeCore.FSR_QUALITY_PERFORMANCE to R.string.vid_fsr_q_performance,
        NativeCore.FSR_QUALITY_ULTRA_PERFORMANCE to R.string.vid_fsr_q_ultra_perf,
    )
    val activeFsrQualityLabel = stringResource(
        fsrQualities.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { fsrQualities.first() }.second,
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_fsr_quality),
        summary = if (interlock.fsrParamsLocked && !interlock.isFsrFilter) {
            "$activeFsrQualityLabel (${stringResource(R.string.fsr_interlock_requires_fsr)})"
        } else {
            activeFsrQualityLabel
        },
        enabled = !interlock.fsrParamsLocked,
        onClick = { onOpenChoice(SettingsChoiceKind.FSR_QUALITY) },
    )

    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.vid_fsr_sharpness),
        valueText = "${cfg.fsrSharpness.coerceIn(0, 100)}%",
        value = cfg.fsrSharpness.toFloat(),
        valueRange = 0f..100f,
        formatValue = { "${it.roundToInt().coerceIn(0, 100)}%" },
        enabled = !interlock.fsrParamsLocked,
        onValueChangeFinished = { v ->
            onUpdateConfig { it.copy(fsrSharpness = v.roundToInt().coerceIn(0, 100)) }
        },
    )

    val frameGenEnabled = !interlock.frameGenLocked
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.vid_frame_gen_title),
        summary = stringResource(
            if (interlock.frameGenLocked) R.string.video_interlock_frame_gen_locked_max_perf
            else R.string.vid_frame_gen_sub,
        ),
        checked = cfg.frameGenerationEnabled && frameGenEnabled,
        enabled = frameGenEnabled,
        onCheckedChange = { c -> onUpdateConfig { it.copy(frameGenerationEnabled = c) } },
    )
    if (interlock.showVulkanLowHzWarning) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            InterlockInlineHint(
                message = stringResource(R.string.video_interlock_frame_gen_vulkan_hz_warn),
                isWarning = true,
            )
        }
    }
    
    var showUnifiedSkinBezel by remember { mutableStateOf(false) }
    var showTvCalibration by remember { mutableStateOf(false) }
    val tvResources = LocalResources.current
    val activeTvMode = TvCalibrationMode.fromId(cfg.tvCalibrationMode)

    StormDsPreferenceCategory(stringResource(R.string.skin_bezel_unified_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.skin_bezel_unified_title),
        summary = stringResource(R.string.skin_bezel_unified_desc),
        onClick = {
            if (onOpenBezelDialog != null) onOpenBezelDialog(shaderTabSystem) else showUnifiedSkinBezel = true
        },
    )

    StormDsPreferenceCategory(stringResource(R.string.tv_calibration_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.tv_calibration_title),
        summary = "${localizedTvModeLabel(activeTvMode, tvResources)} - ${stringResource(R.string.tv_calibration_desc)}",
        onClick = { showTvCalibration = true },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.tv_calibration_bg_toggle),
        summary = stringResource(R.string.tv_calibration_bg_desc),
        checked = cfg.tvCalibrationAsBackground,
        onCheckedChange = { enabled ->
            onUpdateConfig {
                val nextMode = if (enabled && TvCalibrationMode.fromId(it.tvCalibrationMode) == TvCalibrationMode.OFF) {
                    TvCalibrationMode.WHITE_SNOW.id
                } else {
                    it.tvCalibrationMode
                }
                it.copy(tvCalibrationAsBackground = enabled, tvCalibrationMode = nextMode)
            }
        },
    )

    if (showUnifiedSkinBezel) {
        UnifiedSkinBezelDialog(
            initialSystem = shaderTabSystem,
            initialTab = 0,
            onDismiss = { showUnifiedSkinBezel = false },
        )
    }
    if (showTvCalibration) {
        StormTvCalibrationFullscreenDialog(
            initialMode = activeTvMode,
            backgroundEnabled = cfg.tvCalibrationAsBackground,
            onSelectMode = { mode -> onUpdateConfig { it.copy(tvCalibrationMode = mode.id) } },
            onToggleBackground = { enabled ->
                onUpdateConfig {
                    val nextMode = if (enabled && TvCalibrationMode.fromId(it.tvCalibrationMode) == TvCalibrationMode.OFF) {
                        TvCalibrationMode.WHITE_SNOW.id
                    } else {
                        it.tvCalibrationMode
                    }
                    it.copy(tvCalibrationAsBackground = enabled, tvCalibrationMode = nextMode)
                }
            },
            onDismiss = { showTvCalibration = false },
            modeLabel = { mode -> localizedTvModeLabel(mode, tvResources) },
            titleText = stringResource(R.string.tv_calibration_title),
            backgroundToggleLabel = stringResource(R.string.tv_calibration_bg_toggle),
            hudHintText = stringResource(R.string.tv_calibration_hud_hint),
            closeLabel = stringResource(R.string.close),
        )
    }
}


private fun localizedTvModeLabel(mode: TvCalibrationMode, resources: android.content.res.Resources): String {
    val resId = when (mode) {
        TvCalibrationMode.OFF -> R.string.tv_mode_off
        TvCalibrationMode.WHITE_SNOW -> R.string.tv_mode_white_snow
        TvCalibrationMode.UEIT -> R.string.tv_mode_ueit
        TvCalibrationMode.TIT_0249 -> R.string.tv_mode_tit_0249
        TvCalibrationMode.SMPTE -> R.string.tv_mode_smpte
        TvCalibrationMode.PM5544 -> R.string.tv_mode_pm5544
        TvCalibrationMode.EBU -> R.string.tv_mode_ebu
        TvCalibrationMode.FUBK -> R.string.tv_mode_fubk
        TvCalibrationMode.INDIAN_HEAD -> R.string.tv_mode_indian_head
    }
    return resources.getString(resId)
}
