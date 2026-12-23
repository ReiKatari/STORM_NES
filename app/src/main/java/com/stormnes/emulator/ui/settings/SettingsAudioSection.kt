package com.stormnes.emulator.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormnes.emulator.R
import com.stormnes.emulator.model.NesCoreConfig
import com.stormnes.emulator.ui.common.StormDsPreferenceCard
import com.stormnes.emulator.ui.common.StormDsPreferenceCategory
import com.stormnes.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormnes.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormnes.emulator.ui.common.StormHintTrigger
import ru.stormgames.nes.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun SettingsAudioSection(
    cfg: NesCoreConfig,
    onUpdateConfig: ((NesCoreConfig) -> NesCoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        StormDsPreferenceCategory(stringResource(R.string.aud_cat_output))
        StormHintTrigger(
            title = stringResource(R.string.set_audio_title),
            message = stringResource(R.string.settings_sub_audio),
        )
    }
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_enable),
        checked = !cfg.audioMuted,
        onCheckedChange = { enabled -> onUpdateConfig { it.copy(audioMuted = !enabled) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_mute_ff),
        checked = cfg.muteAudioOnFastForward,
        onCheckedChange = { m -> onUpdateConfig { it.copy(muteAudioOnFastForward = m) } },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.aud_master),
        valueText = "${(cfg.masterVolume * 100).roundToInt()}%",
        value = cfg.masterVolume * 100f,
        valueRange = 0f..200f,
        formatValue = { "${it.roundToInt()}%" },
        hintMessage = stringResource(R.string.settings_sub_audio),
        onValueChangeFinished = { v ->
            onUpdateConfig { it.copy(masterVolume = (v / 100f).coerceIn(0f, 2.0f)) }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_latency_title),
        summary = stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs),
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_LATENCY) },
    )
    val interpLabel = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
            else -> R.string.aud_interp_linear
        },
    )
    val interpDesc = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest_desc
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite_desc
            else -> R.string.aud_interp_linear_desc
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_interp_title),
        summary = interpLabel,
        hintMessage = interpDesc,
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_INTERP) },
    )
    val hpLabel = stringResource(
        when (cfg.audioHighpassMode) {
            NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate
            NativeCore.HIGHPASS_REMOVE_DC -> R.string.aud_hp_dc
            else -> R.string.off_label
        },
    )
    val hpDesc = stringResource(
        when (cfg.audioHighpassMode) {
            NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate_desc
            NativeCore.HIGHPASS_REMOVE_DC -> R.string.aud_hp_dc_desc
            else -> R.string.aud_hp_off_desc
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_highpass),
        summary = hpLabel,
        hintMessage = hpDesc,
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_HIGHPASS) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_drc),
        checked = cfg.dynamicRateControl,
        onCheckedChange = { c -> onUpdateConfig { it.copy(dynamicRateControl = c) } },
    )
    val panoLevel = cfg.audioStereoPanorama.coerceIn(0, 12)
    val panoSummary = if (panoLevel == 0) {
        stringResource(R.string.audio_stereo_panorama_off)
    } else {
        stringResource(R.string.audio_stereo_panorama_level, panoLevel)
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.audio_stereo_panorama_title),
        summary = panoSummary,
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_STEREO_PANORAMA) },
    )
}
