package com.stormnes.emulator.ui.settings

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.stormnes.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.PhysicalAction
import com.stormnes.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormnes.emulator.ui.emulator.applyP1P2PortSwap
import com.stormnes.emulator.ui.emulator.detectPhysicalGamepadDevices
import com.stormnes.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormnes.emulator.ui.emulator.overlay.NesButtonStyle
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon

internal val CONSOLE_ACTIONS = listOf(
    PhysicalAction.UP,
    PhysicalAction.DOWN,
    PhysicalAction.LEFT,
    PhysicalAction.RIGHT,
    PhysicalAction.A,
    PhysicalAction.B,
    PhysicalAction.START,
    PhysicalAction.SELECT,
)

internal val TURBO_ACTIONS = listOf(
    PhysicalAction.TURBO_A,
    PhysicalAction.TURBO_B,
)

internal val NES_EXTRA_ACTIONS = listOf(
    PhysicalAction.DISK_FLIP,
    PhysicalAction.DISK_EJECT,
    PhysicalAction.MIC,
    PhysicalAction.COIN,
    PhysicalAction.POWER,
)

internal val HOTKEY_ACTIONS = listOf(
    PhysicalAction.OPEN_MENU,
    PhysicalAction.FAST_FORWARD,
    PhysicalAction.HOLD_FAST_FORWARD,
    PhysicalAction.REWIND,
    PhysicalAction.SLOW_MOTION,
    PhysicalAction.FRAME_ADVANCE,
    PhysicalAction.QUICK_SAVE,
    PhysicalAction.QUICK_LOAD,
    PhysicalAction.SAVE_SLOT_PREV,
    PhysicalAction.SAVE_SLOT_NEXT,
    PhysicalAction.TAKE_SCREENSHOT,
    PhysicalAction.TOGGLE_SOFT_INPUT,
    PhysicalAction.SCREEN_VIEW_LOCK,
    PhysicalAction.LOCK_ROTATION,
    PhysicalAction.CYCLE_LAYOUT,
    PhysicalAction.RESET_ROM,
)

@Composable
fun PhysicalInputSetupContent(
    awaitingAction: PhysicalAction?,
    selectedPlayer: Int = 0,
    onSelectPlayer: (Int) -> Unit = {},
    onStartBind: (PhysicalAction) -> Unit,
    onCancelBind: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var deviceTick by remember { mutableIntStateOf(0) }
    var activePlayer by remember { mutableIntStateOf(selectedPlayer.coerceIn(0, 3)) }
    LaunchedEffect(selectedPlayer) {
        activePlayer = selectedPlayer.coerceIn(0, 3)
    }
    DisposableEffect(context) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { deviceTick++ }
            override fun onInputDeviceRemoved(deviceId: Int) { deviceTick++ }
            override fun onInputDeviceChanged(deviceId: Int) { deviceTick++ }
        }
        im?.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        onDispose { im?.unregisterInputDeviceListener(listener) }
    }
    val swapP1P2 = NesPrefs.coreConfigState.value.swapPlayer1And2Ports
    val connectedDevices = remember(deviceTick, swapP1P2) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        detectPhysicalGamepadDevices(im).map { (dev, rawSlot) ->
            Triple(dev.id, dev.name.orEmpty().ifBlank { "Gamepad" }, applyP1P2PortSwap(rawSlot, swapP1P2))
        }.sortedBy { it.third }
    }
    val activeStyle = remember(NesPrefs.overlayStateFor(ConsoleSystem.NES).value.buttonStyle) {
        ButtonThemeManager.resolve(NesPrefs.overlayStateFor(ConsoleSystem.NES).value.buttonStyle)
    }

    val playerActions = if (activePlayer == 0) PhysicalAction.entries else CONSOLE_ACTIONS + TURBO_ACTIONS
    val mappedCount = remember(refreshTick, awaitingAction, activePlayer) {
        playerActions.count { NesPrefs.getPlayerKeyCodeForAction(activePlayer, it) != 0 }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Stylized Player 1 (Cyan) & Player 2 (Emerald) Controller Cards
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0 to Color(0xFF00E5FF), 1 to Color(0xFF10B981)).forEach { (slot, portAccent) ->
                val isSelected = activePlayer == slot
                val slotSrc = remember(slot) { MutableInteractionSource() }
                val assignedDevice = connectedDevices.firstOrNull { it.third == slot }
                val deviceText = assignedDevice?.second ?: stringResource(R.string.input_controller_not_connected)
                val slotTitle = stringResource(R.string.player_n_fmt, slot + 1)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) portAccent.copy(alpha = if (colors.isDark) 0.16f else 0.14f)
                            else colors.surface2,
                        )
                        .border(
                            width = if (isSelected) 1.8.dp else 1.dp,
                            color = if (isSelected) portAccent else portAccent.copy(alpha = 0.38f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .stormTvFocusRing(slotSrc, shape = RoundedCornerShape(14.dp))
                        .clickable(interactionSource = slotSrc, indication = LocalIndication.current) {
                            if (activePlayer != slot) {
                                activePlayer = slot
                                onSelectPlayer(slot)
                                refreshTick++
                            }
                        }
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = null,
                                tint = portAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = slotTitle,
                                color = if (isSelected) portAccent else colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (assignedDevice != null) portAccent else colors.surface3)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${slot + 1}P",
                                color = if (assignedDevice != null) Color(0xFF050810) else colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    Text(
                        text = deviceText,
                        color = if (assignedDevice != null) portAccent else colors.text3,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.sp,
                        fontWeight = if (assignedDevice != null) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 3P / 4P Four Score compact tabs + One-tap Swap Player 1 <-> Player 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (slot in 2..3) {
                val isSelected = activePlayer == slot
                val slotSrc = remember(slot) { MutableInteractionSource() }
                val portAccent = if (slot == 2) Color(0xFFF59E0B) else Color(0xFFA855F7)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) portAccent.copy(alpha = 0.20f) else colors.surface2)
                        .border(1.2.dp, if (isSelected) portAccent else colors.line, RoundedCornerShape(10.dp))
                        .stormTvFocusRing(slotSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = slotSrc, indication = LocalIndication.current) {
                            if (activePlayer != slot) {
                                activePlayer = slot
                                onSelectPlayer(slot)
                                refreshTick++
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${slot + 1}P",
                        color = if (isSelected) portAccent else colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            val swapSrc = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (swapP1P2) Color(0xFF10B981).copy(alpha = 0.18f) else colors.surface2)
                    .border(1.2.dp, if (swapP1P2) Color(0xFF10B981) else colors.line, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(swapSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = swapSrc, indication = LocalIndication.current) {
                        NesPrefs.updateCoreConfig { it.copy(swapPlayer1And2Ports = !it.swapPlayer1And2Ports) }
                        refreshTick++
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = null,
                    tint = if (swapP1P2) Color(0xFF10B981) else Color(0xFF00E5FF),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.input_swap_p1_p2),
                    color = if (swapP1P2) Color(0xFF10B981) else colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Live Connected Physical Controllers List
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.input_connected_controllers_title),
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
            )
            if (connectedDevices.isEmpty()) {
                Text(
                    text = stringResource(R.string.input_no_controllers_connected),
                    color = colors.text3,
                    fontSize = 11.5.sp,
                )
            } else {
                connectedDevices.forEach { (_, name, assignedSlot) ->
                    val badgeColor = when (assignedSlot) {
                        0 -> Color(0xFF00E5FF)
                        1 -> Color(0xFF10B981)
                        2 -> Color(0xFFF59E0B)
                        else -> Color(0xFFA855F7)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = badgeColor, modifier = Modifier.size(15.dp))
                            Text(
                                text = name,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeColor.copy(alpha = 0.22f))
                                .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.player_n_fmt, assignedSlot + 1),
                                color = badgeColor,
                                fontFamily = WatermelonMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        if (awaitingAction != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.greenDim)
                    .border(1.5.dp, colors.green, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                ConsoleButtonCap3D(
                    action = awaitingAction,
                    style = activeStyle,
                    size = 38.dp,
                    isHighlighted = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${actionLabel(awaitingAction)}: ${stringResource(R.string.input_press_any)}",
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.input_waiting_sub),
                        color = colors.text2,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val cancelSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .stormTvFocusRing(cancelSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = cancelSrc, indication = LocalIndication.current, onClick = onCancelBind)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.cancel), color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        InputSummaryCard3D(
            mappedCount = mappedCount,
            totalCount = playerActions.size,
            style = activeStyle,
            onAutoMap = {
                NesPrefs.resetPlayerKeyMappings(activePlayer)
                refreshTick++
            },
            onClearAll = {
                NesPrefs.clearAllPlayerKeyMappings(activePlayer)
                refreshTick++
            },
        )

        run {
            val coreCfg = NesPrefs.coreConfigState.value
            val dz = if (activePlayer == 0) coreCfg.player1DeadzonePercent else coreCfg.player2DeadzonePercent
            StormDsSeekBarPreferenceCard(
                title = "${stringResource(R.string.input_stick_deadzone)} (${activePlayer + 1}P)",
                valueText = "$dz%",
                value = dz.toFloat(),
                valueRange = 10f..70f,
                steps = 11,
                formatValue = { "${kotlin.math.round(it).toInt().coerceIn(10, 70)}%" },
                horizontalPadding = 0.dp,
                onValueChangeFinished = { v ->
                    val pct = kotlin.math.round(v).toInt().coerceIn(10, 70)
                    NesPrefs.updateCoreConfig {
                        if (activePlayer == 0) it.copy(player1DeadzonePercent = pct)
                        else it.copy(player2DeadzonePercent = pct)
                    }
                },
            )
        }

        InputSectionHeader(
            title = "${stringResource(R.string.input_group_console)} (${activePlayer + 1}P)",
            icon = Icons.Filled.SportsEsports,
            accent = activeStyle.glow,
        )
        CONSOLE_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                NesPrefs.getPlayerKeyCodeForAction(activePlayer, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    NesPrefs.clearPlayerKeyCodeForAction(activePlayer, action)
                    refreshTick++
                },
            )
        }

        Spacer(Modifier.height(4.dp))

        InputSectionHeader(
            title = stringResource(R.string.ctrl_turbo_section),
            icon = Icons.Filled.Bolt,
            accent = Color(0xFFF59E0B),
        )
        if (activePlayer == 0) {
            val coreCfg = NesPrefs.coreConfigState.value
            StormDsSeekBarPreferenceCard(
                title = stringResource(R.string.ctrl_turbo_rate),
                valueText = "${coreCfg.turboRateHz} Hz",
                value = coreCfg.turboRateHz.toFloat(),
                valueRange = 5f..30f,
                steps = 24,
                formatValue = { "${kotlin.math.round(it).toInt().coerceIn(5, 30)} Hz" },
                horizontalPadding = 0.dp,
                onValueChangeFinished = { v ->
                    val hz = kotlin.math.round(v).toInt().coerceIn(5, 30)
                    NesPrefs.updateCoreConfig { it.copy(turboRateHz = hz) }
                },
            )
        }
        TURBO_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                NesPrefs.getPlayerKeyCodeForAction(activePlayer, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    NesPrefs.clearPlayerKeyCodeForAction(activePlayer, action)
                    refreshTick++
                },
            )
        }

        if (activePlayer == 0) {
            Spacer(Modifier.height(4.dp))

            InputSectionHeader(
                title = stringResource(R.string.input_group_nes_extras),
                icon = Icons.Filled.SportsEsports,
                accent = activeStyle.glow,
            )
            NES_EXTRA_ACTIONS.forEach { action ->
                val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                    NesPrefs.getPlayerKeyCodeForAction(activePlayer, action)
                }
                InputRow3D(
                    action = action,
                    keyCode = keyCode,
                    style = activeStyle,
                    isBeingConfigured = awaitingAction == action,
                    onClick = { onStartBind(action) },
                    onClearClick = {
                        NesPrefs.clearPlayerKeyCodeForAction(activePlayer, action)
                        refreshTick++
                    },
                )
            }

            Spacer(Modifier.height(4.dp))

            InputSectionHeader(
                title = stringResource(R.string.input_group_hotkeys),
                icon = Icons.Filled.Bolt,
                accent = colors.green,
            )
            HOTKEY_ACTIONS.forEach { action ->
                val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                    NesPrefs.getPlayerKeyCodeForAction(activePlayer, action)
                }
                InputRow3D(
                    action = action,
                    keyCode = keyCode,
                    style = activeStyle,
                    isBeingConfigured = awaitingAction == action,
                    onClick = { onStartBind(action) },
                    onClearClick = {
                        NesPrefs.clearPlayerKeyCodeForAction(activePlayer, action)
                        refreshTick++
                    },
                )
            }
        }
    }
}

@Composable
internal fun InputSummaryCard3D(
    mappedCount: Int,
    totalCount: Int,
    style: NesButtonStyle,
    onAutoMap: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.14f))
            .padding(bottom = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(colors.surface2, colors.surface)))
                .border(1.2.dp, style.glow.copy(alpha = 0.45f), shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Mini3DCap("A", style.btnATop to style.btnABottom, style.glow)
                    Mini3DCap("B", style.btnBTop to style.btnBBottom, style.glow)
                    Mini3DCap("L", style.shoulderTop to style.shoulderBottom, style.glow)
                    Mini3DCap("R", style.shoulderTop to style.shoulderBottom, style.glow)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ctrl_gamepad),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.input_mapped_count_fmt, mappedCount, totalCount),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Elevated3DActionButton(
                    label = stringResource(R.string.input_auto_map),
                    icon = Icons.Filled.AutoFixHigh,
                    accent = colors.green,
                    onClick = onAutoMap,
                    modifier = Modifier.weight(1f),
                )
                Elevated3DActionButton(
                    label = stringResource(R.string.input_clear_all),
                    icon = Icons.Filled.DeleteOutline,
                    accent = colors.red,
                    onClick = onClearAll,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Elevated3DActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(11.dp)
    val btnSrc = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = if (colors.isDark) 0.25f else 0.16f))
            .padding(bottom = 2.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), colors.surface2)))
                .border(1.1.dp, accent.copy(alpha = 0.55f), shape)
                .stormTvFocusRing(btnSrc, shape = shape)
                .clickable(interactionSource = btnSrc, indication = LocalIndication.current, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
