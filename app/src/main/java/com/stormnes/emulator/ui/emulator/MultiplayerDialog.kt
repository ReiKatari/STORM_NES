package com.stormnes.emulator.ui.emulator

import com.stormnes.emulator.netplay.UnifiedNetplay4ModeSection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.ui.common.StormBottomBackBar
import com.stormnes.emulator.ui.common.StormDialogImmersiveEffect
import com.stormnes.emulator.ui.common.StormDsDialogScaffold
import com.stormnes.emulator.ui.common.StormDsSwitch
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.common.stormTopSystemBarPadding
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon

data class LinkStatusInfo(
    val active: Boolean = false,
    val playerCount: Int = 2,
    val statusText: String = "",
)

fun parseLinkStatus(raw: String): LinkStatusInfo {
    val clean = raw.trim()
    return LinkStatusInfo(active = clean.isNotEmpty(), playerCount = 2, statusText = clean)
}

@Composable
fun MultiplayerHubOverlay(
    nativeHandle: Long = 0L,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.bg,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .stormTopSystemBarPadding()
                        .stormHorizontalSafePadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.greenDim)
                                .border(1.dp, colors.green.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Groups,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.mp_title),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.set_multiplayer_summary),
                                color = colors.text3,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .stormHorizontalSafePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    MultiplayerPanelContent(nativeHandle = nativeHandle)
                }

                StormBottomBackBar(onBack = onDismiss)
            }
        }
    }
}

@Composable
fun MultiplayerPanelContent(
    nativeHandle: Long = 0L,
    romTitle: String? = null,
    onConfigChanged: (() -> Unit)? = null,
) {
    val colors = watermelon
    val accent = colors.green
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
    val cfg = NesPrefs.coreConfigState.value

    val fourScoreModes = listOf(
        0 to R.string.nes_four_score_auto,
        1 to R.string.nes_four_score_on,
        2 to R.string.off_label,
    )
    val zapperModes = listOf(
        0 to R.string.nes_zapper_auto,
        1 to R.string.nes_zapper_port2,
        2 to R.string.off_label,
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        UnifiedNetplay4ModeSection(nativeHandle = nativeHandle, romTitle = romTitle)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .padding(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(if (cfg.fourScoreMode == 1) Color(0xFF22C55E) else accent),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nes_four_score_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                )
                Text(
                    text = if (!romTitle.isNullOrBlank()) romTitle else stringResource(R.string.set_multiplayer_summary),
                    color = accent,
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.nes_four_score_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                fourScoreModes.forEach { (modeId, labelRes) ->
                    val sel = cfg.fourScoreMode == modeId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) accent else colors.bg)
                            .border(1.dp, if (sel) accent else colors.line, RoundedCornerShape(10.dp))
                            .clickable {
                                NesPrefs.updateCoreConfig { it.copy(fourScoreMode = modeId) }
                                onConfigChanged?.invoke()
                            }
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            color = if (sel) onAccent else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.nes_zapper_title),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                zapperModes.forEach { (modeId, labelRes) ->
                    val sel = cfg.zapperMode == modeId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) accent else colors.bg)
                            .border(1.dp, if (sel) accent else colors.line, RoundedCornerShape(10.dp))
                            .clickable {
                                NesPrefs.updateCoreConfig { it.copy(zapperMode = modeId) }
                                onConfigChanged?.invoke()
                            }
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            color = if (sel) onAccent else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                .clickable {
                    NesPrefs.updateCoreConfig { it.copy(fdsAutoInsert = !it.fdsAutoInsert) }
                    onConfigChanged?.invoke()
                }
                .padding(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = stringResource(R.string.nes_fds_auto_insert),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    text = stringResource(R.string.nes_fds_auto_insert_sub),
                    color = colors.text2,
                    fontSize = 11.sp,
                )
            }
            StormDsSwitch(
                checked = cfg.fdsAutoInsert,
                onCheckedChange = { c ->
                    NesPrefs.updateCoreConfig { it.copy(fdsAutoInsert = c) }
                    onConfigChanged?.invoke()
                },
            )
        }
    }
}

@Composable
fun MultiplayerDialog(
    nativeHandle: Long,
    romTitle: String? = null,
    onConfigChanged: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.mp_title),
        subtitle = romTitle ?: stringResource(R.string.set_multiplayer_summary),
        icon = Icons.Filled.Wifi,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            MultiplayerPanelContent(
                nativeHandle = nativeHandle,
                romTitle = romTitle,
                onConfigChanged = onConfigChanged,
            )
        }
    }
}
