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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.FdsBiosStatus
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RetroAchievementsClient
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.ui.common.StormDsPreferenceCard
import com.stormnes.emulator.ui.common.StormDsPreferenceCategory
import com.stormnes.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormnes.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormnes.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormnes.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import ru.stormgames.nes.NativeCore
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun SettingsCoreBiosSection(
    cfg: NesCoreConfig,
    fdsBiosStatus: FdsBiosStatus?,
    onUpdateConfig: ((NesCoreConfig) -> NesCoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onPickFdsBios: () -> Unit,
    onResetFdsBios: () -> Unit,
) {
    val context = LocalContext.current
    val compilerCaps = remember {
        Triple(
            NativeCore.CORE_BRAND_NAME,
            NativeCore.COMPILER_BRAND_NAME,
            NesPrefs.detectedPrimaryAbi,
        )
    }
    val cModeLabel = compilerModeLabel(cfg)

    StormDsPreferenceCategory(stringResource(R.string.pref_cat_core_compiler))
    StormDsPreferenceCard(
        title = "${compilerCaps.first} \u2022 ${compilerCaps.second}",
        summary = stringResource(R.string.storm_core_status_fmt, compilerCaps.third, NesPrefs.detectedTotalRamMb),
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.enable_storm_compiler),
        summary = stringResource(R.string.enable_storm_compiler_summary),
        checked = cfg.enableStormCompiler,
        onCheckedChange = { enabled ->
            onUpdateConfig { cur ->
                val nextMode = if (enabled) {
                    cur.stormCompilerMode.coerceIn(NativeCore.COMPILER_LOW_LATENCY, NativeCore.COMPILER_AUTO)
                } else {
                    NativeCore.COMPILER_ACCURACY
                }
                cur.copy(enableStormCompiler = enabled, stormCompilerMode = nextMode)
            }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.storm_compiler_mode_title),
        summary = cModeLabel,
        enabled = cfg.enableStormCompiler,
        onClick = { onOpenChoice(SettingsChoiceKind.STORM_COMPILER_MODE) },
    )

    val activeOpt = NesPrefs.getEffectiveOptimizationProfile()
    val activeOptLabel = stringResource(
        when (activeOpt) {
            NativeCore.OPT_LITE -> R.string.opt_lite
            NativeCore.OPT_PERFORMANCE -> R.string.opt_performance
            NativeCore.OPT_HIGH_ACCURACY -> R.string.opt_accuracy
            else -> R.string.opt_balanced
        },
    )
    val recLabel = if (NesPrefs.isLowEndDevice) stringResource(R.string.opt_lite) else stringResource(R.string.opt_balanced)
    val deviceInfo = stringResource(R.string.opt_device_info_fmt, NesPrefs.detectedPrimaryAbi, NesPrefs.detectedTotalRamMb, recLabel)
    StormDsPreferenceCategory(stringResource(R.string.opt_profile_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.opt_profile_title),
        summary = "$activeOptLabel \u2022 $deviceInfo",
        onClick = { onOpenChoice(SettingsChoiceKind.OPTIMIZATION_PROFILE) },
    )

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_cpu))

    val raRev = NesPrefs.raRevisionState.intValue
    val raHardcoreLocked = (raRev >= 0 && RetroAchievementsClient.isLoggedIn()) &&
        (NesPrefs.raHardcoreState.value || RetroAchievementsClient.isHardcore())
    val isAccuracyCore = !cfg.enableStormCompiler || cfg.stormCompilerMode == NativeCore.COMPILER_ACCURACY
    if (raHardcoreLocked) {
        StormDsPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            summary = "${stringResource(R.string.set_overclock_hardcore)} - ${stringResource(R.string.ra_hardcore_blocked_overclock)}",
            enabled = false,
        )
    } else if (isAccuracyCore) {
        InterlockInlineHint(
            message = stringResource(R.string.settings_overclock_accuracy_hint),
            actionLabel = stringResource(R.string.settings_switch_to_auto),
            isWarning = true,
            onAction = {
                onUpdateConfig {
                    it.copy(enableStormCompiler = true, stormCompilerMode = NativeCore.COMPILER_AUTO)
                }
            },
        )
        StormDsPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            summary = stringResource(R.string.settings_overclock_accuracy_summary),
            enabled = false,
        )
    } else {
        StormDsSeekBarPreferenceCard(
            title = stringResource(R.string.sys_overclock),
            valueText = "${cfg.cpuOverclockPct}%",
            value = cfg.cpuOverclockPct.toFloat(),
            valueRange = 50f..400f,
            steps = 13,
            formatValue = { v -> "${((v / 25f).roundToInt() * 25).coerceIn(50, 400)}%" },
            onValueChangeFinished = { v ->
                val snapped = ((v / 25f).roundToInt() * 25).coerceIn(50, 400)
                onUpdateConfig { it.copy(cpuOverclockPct = snapped) }
            },
        )
    }

    StormDsPreferenceCard(
        title = stringResource(R.string.settings_exp_port_title),
        summary = expansionDeviceLabel(cfg.expansionDevice),
        onClick = { onOpenChoice(SettingsChoiceKind.EXPANSION_DEVICE) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_frame_skip),
        summary = if (cfg.frameSkip == 0) stringResource(R.string.off_label) else "${cfg.frameSkip}",
        onClick = { onOpenChoice(SettingsChoiceKind.FRAME_SKIP) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_run_ahead),
        summary = if (cfg.runAheadFrames == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, cfg.runAheadFrames),
        onClick = { onOpenChoice(SettingsChoiceKind.RUN_AHEAD) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_rewind),
        checked = cfg.rewindEnabled,
        onCheckedChange = { c -> onUpdateConfig { it.copy(rewindEnabled = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.rewind_speed_title),
        summary = formatRewindSpeedLabel(cfg.rewindSpeedMultiplier),
        enabled = cfg.rewindEnabled,
        onClick = { onOpenChoice(SettingsChoiceKind.REWIND_SPEED) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.ff_speed_title),
        summary = formatFastForwardLabel(cfg.fastForwardMultiplier, stringResource(R.string.ff_speed_unlimited)),
        onClick = { onOpenChoice(SettingsChoiceKind.FAST_FORWARD_SPEED) },
    )
    val regionRes = when (cfg.regionMode) {
        NativeCore.REGION_NTSC -> R.string.nes_region_ntsc
        NativeCore.REGION_PAL -> R.string.nes_region_pal
        NativeCore.REGION_DENDY -> R.string.nes_region_dendy
        else -> R.string.auto
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.nes_region_title),
        summary = stringResource(regionRes),
        onClick = { onOpenChoice(SettingsChoiceKind.NES_REGION) },
    )

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_bios))
    val nstDbOk = remember {
        File(context.filesDir, "bios/NstDatabase.xml").let { it.isFile && it.length() > 0L }
    }
    FdsBiosStatusCard(
        status = fdsBiosStatus,
        nstDbOk = nstDbOk,
        onImportCustom = onPickFdsBios,
        onResetBuiltIn = onResetFdsBios,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.nes_fds_auto_insert),
        summary = stringResource(R.string.nes_fds_auto_insert_sub),
        checked = cfg.fdsAutoInsert,
        onCheckedChange = { c -> onUpdateConfig { it.copy(fdsAutoInsert = c) } },
    )
}

@Composable
private fun FdsBiosStatusCard(
    status: FdsBiosStatus?,
    nstDbOk: Boolean,
    onImportCustom: () -> Unit,
    onResetBuiltIn: () -> Unit,
) {
    val colors = watermelon
    val source = status?.source ?: "MISSING"
    val isUserOverride = source == "USER_OVERRIDE"
    val isMissing = source == "MISSING"
    val isVerified = status?.isVerified == true

    val statusText = when {
        isMissing -> stringResource(R.string.settings_bios_missing_fds)
        isUserOverride -> stringResource(R.string.bios_status_user_override)
        isVerified -> stringResource(R.string.bios_status_builtin_verified)
        else -> stringResource(R.string.bios_status_checksum_mismatch)
    }
    val statusAccent = when {
        isMissing -> colors.red
        isVerified -> colors.green
        else -> Color(0xFFF59E0B)
    }
    val nstStatusText = stringResource(
        if (nstDbOk) R.string.settings_nst_db_ready else R.string.settings_nst_db_not_extracted,
    )
    val fileName = status?.path?.takeIf { it.isNotBlank() }?.let { File(it).name }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.bios_fds_label),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusAccent.copy(alpha = 0.16f))
                    .border(1.dp, statusAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = statusText,
                    color = statusAccent,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (status != null && !isMissing) {
            val checksumWarning = if (!isVerified) {
                " (${stringResource(R.string.bios_status_checksum_mismatch)})"
            } else {
                ""
            }
            val details = buildString {
                if (fileName.isNotBlank()) appendLine("$source: $fileName")
                appendLine("Size: ${status.sizeBytes} B | CRC32: ${status.crc32Hex}$checksumWarning")
                if (status.sha256Hex.isNotBlank()) {
                    appendLine("SHA-256: ${status.sha256Hex}")
                }
                append(nstStatusText)
            }
            Text(
                text = details,
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
            )
        } else {
            Text(
                text = "$statusText | $nstStatusText",
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val importSrc = remember { MutableInteractionSource() }
            val resetSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(importSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = importSrc, indication = LocalIndication.current, onClick = onImportCustom)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.bios_import_custom),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isUserOverride) colors.red.copy(alpha = 0.14f) else colors.surface2)
                    .border(
                        1.dp,
                        if (isUserOverride) colors.red.copy(alpha = 0.55f) else colors.line,
                        RoundedCornerShape(10.dp),
                    )
                    .let { m ->
                        if (isUserOverride) {
                            m.stormTvFocusRing(resetSrc, shape = RoundedCornerShape(10.dp))
                                .clickable(interactionSource = resetSrc, indication = LocalIndication.current, onClick = onResetBuiltIn)
                        } else m
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.bios_reset_builtin),
                    color = if (isUserOverride) colors.red else colors.text3,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
