@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormnes.emulator.ui.emulator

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.stormnes.emulator.ui.common.StormDsDialogScaffold
import com.stormnes.emulator.ui.common.StormDsSwitch
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.emulator.overlay.Pc10HintInfo
import com.stormnes.emulator.ui.emulator.overlay.parsePc10HintInfo
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import ru.stormgames.nes.NativeCore
import java.util.Locale
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

internal data class DipSwitchOption(
    val key: String,
    val desc: String,
    val values: List<String>,
    val current: String,
)

@Composable
internal fun SensorsDialog(
    system: ConsoleSystem,
    nativeHandle: Long,
    onFdsFlipSide: (() -> Unit)?,
    onFdsEjectInsert: (() -> Unit)?,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
    pc10HintVisible: Boolean = false,
    pc10HintInfo: Pc10HintInfo? = null,
    onTogglePc10Hint: ((Boolean) -> Unit)? = null,
) {
    val colors = watermelon
    val cfg = NesPrefs.coreConfigState.value
    var hwRefreshTick by remember { mutableIntStateOf(0) }

    val fdsStatus = remember(nativeHandle, system, hwRefreshTick) {
        val arr = IntArray(4)
        if (nativeHandle != 0L && system == ConsoleSystem.FDS) {
            runCatching { NativeCore.nativeFdsGetStatus(nativeHandle, arr) }
        }
        arr
    }
    val dipOptions = remember(nativeHandle, hwRefreshTick) {
        if (nativeHandle == 0L) {
            emptyList()
        } else {
            runCatching { NativeCore.nativeGetDipOptions(nativeHandle) }.getOrNull()
                ?.lines()
                .orEmpty()
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val parts = line.split('|')
                    if (parts.size < 4) return@mapNotNull null
                    val vals = parts[2].split(';').map { it.trim() }.filter { it.isNotEmpty() }
                    if (vals.isEmpty()) return@mapNotNull null
                    DipSwitchOption(
                        key = parts[0].trim(),
                        desc = parts[1].trim().ifBlank { parts[0].trim() },
                        values = vals,
                        current = parts[3].trim(),
                    )
                }
        }
    }
    val resolvedPc10Hint = pc10HintInfo ?: remember(nativeHandle, system, hwRefreshTick) {
        if (system == ConsoleSystem.PLAYCHOICE10 && nativeHandle != 0L) {
            runCatching { parsePc10HintInfo(NativeCore.nativePc10GetHintInfo(nativeHandle)) }.getOrNull()
        } else {
            null
        }
    }

    val autoNoneLabel = stringResource(R.string.pause_exp_auto_none)
    val expansionDevices = remember(autoNoneLabel) {
        listOf(
            NativeCore.EXP_DEVICE_AUTO to autoNoneLabel,
            NativeCore.EXP_DEVICE_ZAPPER to "Zapper",
            NativeCore.EXP_DEVICE_ARKANOID to "Arkanoid Vaus",
            NativeCore.EXP_DEVICE_POWERPAD_A to "Power Pad A",
            NativeCore.EXP_DEVICE_POWERPAD_B to "Power Pad B",
            NativeCore.EXP_DEVICE_FOUR_SCORE to "Four Score (4P)",
        )
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_sensors),
        icon = Icons.Filled.Sensors,
        maxWidth = 520.dp,
        fillHeight = false,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (system == ConsoleSystem.FDS) {
                FdsDriveCard(
                    fdsStatus = fdsStatus,
                    nativeHandle = nativeHandle,
                    onFdsFlipSide = onFdsFlipSide,
                    onFdsEjectInsert = onFdsEjectInsert,
                    onRefresh = { hwRefreshTick++ },
                )
            }

            if (system == ConsoleSystem.PLAYCHOICE10) {
                Pc10HintStatusCard(
                    pc10HintVisible = pc10HintVisible,
                    hintInfo = resolvedPc10Hint,
                    onTogglePc10Hint = onTogglePc10Hint,
                )
            }

            // Expansion Port Device Selector (NES-058)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.pause_exp_port_header),
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                expansionDevices.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (devId, label) ->
                            val sel = cfg.expansionDevice == devId
                            val expSrc = remember(devId) { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (sel) colors.green else colors.surface)
                                    .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                    .stormTvFocusRing(expSrc, shape = RoundedCornerShape(9.dp))
                                    .clickable(interactionSource = expSrc, indication = LocalIndication.current) {
                                        NesPrefs.updateCoreConfig { it.copy(expansionDevice = devId) }
                                        if (nativeHandle != 0L) {
                                            NativeCore.nativeSetExpansionDevice(nativeHandle, devId)
                                        }
                                        onConfigApplied()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (sel) Color(0xFF05060A) else colors.text,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Dynamic Vs. System / Arcade DIP Switches (NES-057)
            if (dipOptions.isNotEmpty() || system == ConsoleSystem.VS_SYSTEM || system == ConsoleSystem.PLAYCHOICE10) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pause_dip_switches_header),
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (dipOptions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.pause_dip_switches_empty),
                            color = colors.text2,
                            fontSize = 11.5.sp,
                        )
                    } else {
                        dipOptions.forEach { dip ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(dip.desc, color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
                                    dip.values.forEach { v ->
                                        val sel = v == dip.current
                                        val dipSrc = remember(dip.key, v) { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (sel) colors.green else colors.surface)
                                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(8.dp))
                                                .stormTvFocusRing(dipSrc, shape = RoundedCornerShape(8.dp))
                                                .clickable(interactionSource = dipSrc, indication = LocalIndication.current) {
                                                    if (nativeHandle != 0L) {
                                                        NativeCore.nativeSetDipOption(nativeHandle, dip.key, v)
                                                        hwRefreshTick++
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = v,
                                                color = if (sel) Color(0xFF05060A) else colors.text,
                                                fontFamily = WatermelonMono,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HardwareToggleRow(
                label = stringResource(R.string.nes_four_score_title),
                checked = cfg.fourScoreMode == 1,
                onCheckedChange = { c ->
                    NesPrefs.updateCoreConfig { it.copy(fourScoreMode = if (c) 1 else 0) }
                    onConfigApplied()
                },
            )
            HardwareToggleRow(
                label = stringResource(R.string.nes_zapper_port2),
                checked = cfg.zapperMode == 1,
                onCheckedChange = { c ->
                    NesPrefs.updateCoreConfig { it.copy(zapperMode = if (c) 1 else 0) }
                    onConfigApplied()
                },
            )
            HardwareToggleRow(
                label = stringResource(R.string.nes_fds_auto_insert),
                checked = cfg.fdsAutoInsert,
                onCheckedChange = { c ->
                    NesPrefs.updateCoreConfig { it.copy(fdsAutoInsert = c) }
                    onConfigApplied()
                },
            )
        }
    }
}

@Composable
private fun FdsDriveCard(
    fdsStatus: IntArray,
    nativeHandle: Long,
    onFdsFlipSide: (() -> Unit)?,
    onFdsEjectInsert: (() -> Unit)?,
    onRefresh: () -> Unit,
) {
    val colors = watermelon
    val numDisks = fdsStatus[0].coerceIn(1, 4)
    val curDisk = fdsStatus[1].coerceIn(0, numDisks - 1)
    val curSide = fdsStatus[2].coerceIn(0, 1)
    val inserted = fdsStatus[3] != 0
    val sideLabel = if (curSide == 0) "A" else "B"
    val insertedLabel = stringResource(
        if (inserted) R.string.pause_fds_state_inserted else R.string.pause_fds_state_ejected,
    )
    val statusLabel = stringResource(R.string.pause_fds_status_fmt, curDisk + 1, sideLabel, insertedLabel)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.pause_fds_disk_drive_header),
            color = colors.green,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(text = statusLabel, color = colors.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)

        for (dIdx in 0 until numDisks) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                for (sIdx in 0..1) {
                    val sel = (dIdx == curDisk && sIdx == curSide)
                    val sideChar = if (sIdx == 0) "A" else "B"
                    val diskSrc = remember(dIdx, sIdx) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) colors.green else colors.surface)
                            .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                            .stormTvFocusRing(diskSrc, shape = RoundedCornerShape(9.dp))
                            .clickable(interactionSource = diskSrc, indication = LocalIndication.current) {
                                if (nativeHandle != 0L) {
                                    NativeCore.nativeFdsSetDiskSide(nativeHandle, dIdx, sIdx)
                                    onRefresh()
                                }
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.pause_fds_disk_side_fmt, dIdx + 1, sideChar),
                            color = if (sel) Color(0xFF05060A) else colors.text,
                            fontFamily = WatermelonMono,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (onFdsFlipSide != null && onFdsEjectInsert != null) {
            val flipSrc = remember { MutableInteractionSource() }
            val ejectSrc = remember { MutableInteractionSource() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.greenLine, RoundedCornerShape(10.dp))
                        .stormTvFocusRing(flipSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = flipSrc, indication = LocalIndication.current) { onFdsFlipSide(); onRefresh() }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.action_fds_flip), color = colors.green, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .stormTvFocusRing(ejectSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = ejectSrc, indication = LocalIndication.current) { onFdsEjectInsert(); onRefresh() }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.action_fds_eject), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Pc10HintStatusCard(
    pc10HintVisible: Boolean,
    hintInfo: Pc10HintInfo?,
    onTogglePc10Hint: ((Boolean) -> Unit)?,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.pc10_hint_screen),
            color = colors.green,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        val pc10Src = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .stormTvFocusRing(pc10Src, shape = RoundedCornerShape(8.dp))
                .clickable(interactionSource = pc10Src, indication = LocalIndication.current, enabled = onTogglePc10Hint != null) { onTogglePc10Hint?.invoke(!pc10HintVisible) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.pc10_hint_toggle), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
            StormDsSwitch(
                checked = pc10HintVisible,
                enabled = onTogglePc10Hint != null,
                onCheckedChange = { c -> onTogglePc10Hint?.invoke(c) },
            )
        }
        if (hintInfo != null) {
            if (hintInfo.title.isNotBlank()) {
                Text(
                    text = hintInfo.title,
                    color = colors.text,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val timeLabel = formatPc10Stat(stringResource(R.string.pc10_hint_time), hintInfo.timeSeconds)
            val creditsLabel = formatPc10Stat(stringResource(R.string.pc10_hint_credits), hintInfo.credits)
            val channelLabel = formatPc10Stat(stringResource(R.string.pc10_hint_channel), hintInfo.channel)
            val pageLabel = formatPc10Stat(
                stringResource(R.string.pc10_hint_page),
                hintInfo.page + 1,
                hintInfo.pageCount.coerceAtLeast(1),
            )
            Text(
                text = "$timeLabel | $creditsLabel",
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$channelLabel | $pageLabel",
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HardwareToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = watermelon
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        StormDsSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun formatPc10Stat(template: String, vararg args: Any): String {
    if (!template.contains('%')) {
        return if (args.isEmpty()) template else "$template: ${args.joinToString("/")}"
    }
    return runCatching { String.format(Locale.getDefault(), template, *args) }
        .getOrElse { "$template: ${args.joinToString("/")}" }
}
