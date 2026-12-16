package com.stormnes.emulator.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormnes.emulator.R
import com.stormnes.emulator.data.NesPrefs
import com.stormnes.emulator.data.RaGameSession
import com.stormnes.emulator.model.CheatItem
import com.stormnes.emulator.model.ConsoleSystem
import com.stormnes.emulator.model.RomEntry
import com.stormnes.emulator.ui.common.LocalIsTvMode
import com.stormnes.emulator.ui.common.StormBackButtonBottomPadding
import com.stormnes.emulator.ui.common.stormModalBackBarReservedHeight
import com.stormnes.emulator.ui.common.StormRequestInitialFocus
import com.stormnes.emulator.ui.common.UnifiedBackButton
import com.stormnes.emulator.ui.common.bouncingClickable
import com.stormnes.emulator.ui.common.stormHorizontalSafePadding
import com.stormnes.emulator.ui.common.stormTopSystemBarPadding
import com.stormnes.emulator.ui.common.stormTvFocusRing
import com.stormnes.emulator.ui.common.tvOverscanPadding
import com.stormnes.emulator.ui.emulator.overlay.Pc10HintInfo
import com.stormnes.emulator.ui.ra.GameAchievementsDialog
import com.stormnes.emulator.ui.ra.RaMeasuredProgress
import com.stormnes.emulator.ui.settings.VideoInterlockCompactLine
import com.stormnes.emulator.ui.settings.computeVideoInterlockState
import com.stormnes.emulator.ui.settings.readDisplayRefreshHz
import com.stormnes.emulator.ui.theme.Manrope
import com.stormnes.emulator.ui.theme.SpaceGrotesk
import com.stormnes.emulator.ui.theme.WatermelonMono
import com.stormnes.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalResources

private enum class PauseSubDialog { NONE, SLOTS, VIDEO, AUDIO_MIXER, CHEATS, SENSORS, NETPLAY, ACHIEVEMENTS, CUSTOMIZER }

private enum class ConfirmAction { NONE, RESET, EXIT }

/**
 * In-Game Pause Menu IDENTICAL in layout, telemetry banner, quick-slot strip, compact icon tile grid,
 * extended toggle, customizer and bottom-centered circular back button to STORM DS PauseMenuOverlay.kt.
 */
@Composable
fun PauseMenuOverlay(
    rom: RomEntry,
    system: ConsoleSystem,
    boxArtPath: String?,
    sessionStartMs: Long,
    activeCoreName: String,
    activeBackendLabel: String,
    fastForwardActive: Boolean,
    rewindAvailableFrames: Int,
    raSession: RaGameSession?,
    raHardcoreActive: Boolean = false,
    raRichPresence: String = "",
    raPrimedIds: Set<Int> = emptySet(),
    raMeasuredMap: Map<Int, RaMeasuredProgress> = emptyMap(),
    linkStatus: LinkStatusInfo,
    nativeHandle: Long = 0L,
    onResume: () -> Unit,
    onQuickSave: (Int) -> Unit,
    onQuickLoad: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onRewindStep: () -> Unit,
    onToggleFastForward: () -> Unit,
    onToggleHardcoreMode: (Boolean) -> Unit = {},
    onHardcoreBlocked: (String) -> Unit = {},
    onOpenSkinPicker: () -> Unit,
    onOpenOverlayPicker: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenRamFinder: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenRaAccount: () -> Unit,
    onConfigApplied: () -> Unit,
    onCheatsUpdated: (List<CheatItem>) -> Unit,
    onApplySoftPatch: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onOpenSettings: () -> Unit,
    onReset: () -> Unit,
    onExit: () -> Unit,
    onFdsFlipSide: (() -> Unit)? = null,
    onFdsEjectInsert: (() -> Unit)? = null,
    onInsertCoin: (() -> Unit)? = null,
    onMicPulse: (() -> Unit)? = null,
    liveFrameBitmap: Bitmap? = null,
    pc10HintVisible: Boolean = false,
    pc10HintInfo: Pc10HintInfo? = null,
    onTogglePc10Hint: ((Boolean) -> Unit)? = null,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val cfg = NesPrefs.coreConfigState.value

    var subDialog by remember { mutableStateOf(PauseSubDialog.NONE) }
    var confirmAction by remember { mutableStateOf(ConfirmAction.NONE) }
    val activeQuickSlot = NesPrefs.activeQuickSlotState.intValue
    val hiddenKeys = NesPrefs.hiddenPauseTilesState.value
    val tileOrder = NesPrefs.pauseTileOrderState.value
    val isExtended = cfg.extendedPauseMenu

    val batteryManager = remember(context) { context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager }
    var batteryLevel by remember { mutableStateOf<Int?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var currentTimeStr by remember { mutableStateOf(timeFmt.format(Date())) }
    var sessionDurationMs by remember { mutableStateOf((System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)) }

    LaunchedEffect(batteryManager) {
        while (true) {
            val level = withContext(Dispatchers.IO) {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            }
            batteryLevel = if (level in 0..100) level else null
            currentTimeStr = timeFmt.format(Date())
            sessionDurationMs = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
            delay(15_000L)
        }
    }

    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val formattedSession = remember(sessionDurationMs, hoursUnit, minutesUnit) {
        val mins = (sessionDurationMs / 1000L) / 60L
        val hrs = mins / 60L
        val rem = mins % 60L
        when {
            mins < 1L -> resources.getString(R.string.pause_session_lt_min)
            hrs > 0L -> "${hrs}${hoursUnit} ${rem}${minutesUnit}"
            else -> "${mins}${minutesUnit}"
        }
    }

    BackHandler {
        when {
            subDialog != PauseSubDialog.NONE -> subDialog = PauseSubDialog.NONE
            confirmAction != ConfirmAction.NONE -> confirmAction = ConfirmAction.NONE
            else -> onResume()
        }
    }

    val allTiles = buildPauseTiles(
        system = system, activeQuickSlot = activeQuickSlot, fastForwardActive = fastForwardActive,
        fastForwardMultiplier = cfg.fastForwardMultiplier, fourScoreMode = cfg.fourScoreMode,
        resolutionScale = cfg.resolutionScale, rewindAvailableFrames = rewindAvailableFrames,
        raSession = raSession, raHardcoreActive = raHardcoreActive, pc10HintVisible = pc10HintVisible,
        onQuickSave = onQuickSave, onQuickLoad = onQuickLoad, onToggleFastForward = onToggleFastForward,
        onRewindStep = onRewindStep, onOpenMultiplayer = onOpenMultiplayer, onTakeScreenshot = onTakeScreenshot,
        onOpenSkinPicker = onOpenSkinPicker, onOpenOverlayPicker = onOpenOverlayPicker,
        onOpenLayoutEditor = onOpenLayoutEditor, onOpenVideo = { subDialog = PauseSubDialog.VIDEO },
        onOpenAudio = { subDialog = PauseSubDialog.AUDIO_MIXER }, onOpenCheats = { subDialog = PauseSubDialog.CHEATS },
        onOpenRamFinder = onOpenRamFinder, onApplySoftPatch = onApplySoftPatch,
        onOpenSensors = { subDialog = PauseSubDialog.SENSORS }, onOpenAchievements = { subDialog = PauseSubDialog.ACHIEVEMENTS },
        onOpenSettings = onOpenSettings, onConfirmReset = { confirmAction = ConfirmAction.RESET },
        onConfirmExit = { confirmAction = ConfirmAction.EXIT }, onHardcoreBlocked = onHardcoreBlocked,
        onResume = onResume, onFdsFlipSide = onFdsFlipSide, onFdsEjectInsert = onFdsEjectInsert,
        onMicPulse = onMicPulse, onInsertCoin = onInsertCoin, onTogglePc10Hint = onTogglePc10Hint,
    )

    val orderedTiles = remember(allTiles, tileOrder) {
        if (tileOrder.isEmpty()) allTiles else {
            val rank = tileOrder.withIndex().associate { it.value to it.index }
            allTiles.sortedWith(compareBy<PauseTileItem> { rank[it.key] ?: Int.MAX_VALUE })
        }
    }
    val displayedTiles = remember(orderedTiles, isExtended, hiddenKeys) {
        orderedTiles.filter { (isExtended || !it.extendedOnly) && (it.key == "settings" || !hiddenKeys.contains(it.key)) }
    }
    val gridColumns = if (isLandscape) {
        when {
            displayedTiles.size <= 9 -> 3
            displayedTiles.size <= 12 -> 4
            else -> 5
        }
    } else 3
    val panelMaxWidth = if (isLandscape) when (gridColumns) { 3 -> 480.dp; 4 -> 560.dp; else -> 650.dp } else 460.dp
    val horizontalEdge = if (isLandscape) 16.dp else 12.dp
    val compactHeight = displayedTiles.size > 12

    val pauseOverlayProf = NesPrefs.overlayStateFor(system).value
    val isVulkanActive = activeBackendLabel.startsWith("Vulkan", ignoreCase = true) || cfg.graphicsBackend == 1
    val pauseRefreshHz = remember { readDisplayRefreshHz(context) }
    val pauseVideoInterlock = computeVideoInterlockState(
        cfg = cfg, activeSlangpPath = pauseOverlayProf.retroArchShaderPath, effectiveFilter = pauseOverlayProf.shaderOverlay,
        isVulkan = isVulkanActive, displayRefreshHz = pauseRefreshHz, fsrQualityMode = cfg.fsrQualityMode, fsrSharpness = cfg.fsrSharpness,
    )
    val isTv = LocalIsTvMode.current
    val firstTileFocus = remember { FocusRequester() }
    if (subDialog == PauseSubDialog.NONE && confirmAction == ConfirmAction.NONE) {
        StormRequestInitialFocus(firstTileFocus, displayedTiles.size to isExtended)
    }

    val reservedBackBar = stormModalBackBarReservedHeight()
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (colors.isDark) 0.84f else 0.68f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onResume() },
    ) {
        Box(
            modifier = Modifier.fillMaxSize().stormTopSystemBarPadding().stormHorizontalSafePadding().tvOverscanPadding(isTv)
                .padding(top = if (isLandscape) 4.dp else 8.dp, bottom = reservedBackBar),
            contentAlignment = if (isLandscape) Alignment.TopCenter else Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier.widthIn(max = panelMaxWidth).fillMaxWidth()
                    .let { if (isLandscape) it.fillMaxHeight() else it }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PauseTopTelemetryCard(
                    rom = rom, boxArtPath = boxArtPath, activeBackendLabel = activeBackendLabel,
                    isLandscape = isLandscape, horizontalEdge = horizontalEdge, raSession = raSession,
                    raHardcoreActive = raHardcoreActive, raRichPresence = raRichPresence,
                    currentTimeStr = currentTimeStr, batteryLevel = batteryLevel, formattedSession = formattedSession,
                    hoursUnit = hoursUnit, minutesUnit = minutesUnit, onToggleHardcoreMode = onToggleHardcoreMode, onResume = onResume,
                )

                if (!isLandscape) {
                    val slotSrc = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalEdge, vertical = 3.dp)
                            .clip(RoundedCornerShape(11.dp)).background(colors.surface2).border(1.dp, colors.line, RoundedCornerShape(11.dp))
                            .stormTvFocusRing(slotSrc, shape = RoundedCornerShape(11.dp))
                            .clickable(interactionSource = slotSrc, indication = LocalIndication.current) { subDialog = PauseSubDialog.SLOTS }.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Layers, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(stringResource(R.string.pause_quick_slot_title), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(stringResource(R.string.pause_quick_slot_fmt, activeQuickSlot), color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                VideoInterlockCompactLine(state = pauseVideoInterlock, modifier = Modifier.padding(horizontal = horizontalEdge, vertical = 2.dp)) { subDialog = PauseSubDialog.VIDEO }
                PauseNetplayStatusBanner(linkStatus = linkStatus, onOpenMultiplayer = { subDialog = PauseSubDialog.NETPLAY }, modifier = Modifier.padding(horizontal = horizontalEdge, vertical = 2.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 7.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 7.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = isLandscape)
                        .let { if (isLandscape) it else it.heightIn(max = 430.dp) }
                        .padding(horizontal = horizontalEdge, vertical = if (isLandscape) 3.dp else 4.dp),
                ) {
                    itemsIndexed(displayedTiles, key = { _, tile -> tile.key }) { idx, tile ->
                        PauseTileCard(
                            tile = tile,
                            compactHeight = compactHeight,
                            focusRequester = if (idx == 0) firstTileFocus else null,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalEdge, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isLandscape) {
                        val landSlotSrc = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier.height(38.dp).clip(RoundedCornerShape(11.dp)).background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                                .stormTvFocusRing(landSlotSrc, shape = RoundedCornerShape(11.dp))
                                .clickable(interactionSource = landSlotSrc, indication = LocalIndication.current) { subDialog = PauseSubDialog.SLOTS }.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Filled.Layers, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.pause_quick_slot_fmt, activeQuickSlot), color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    val extSrc = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier.weight(1f).height(if (isLandscape) 38.dp else 40.dp).clip(RoundedCornerShape(11.dp))
                            .background(colors.surface2).border(1.dp, colors.line, RoundedCornerShape(11.dp))
                            .stormTvFocusRing(extSrc, shape = RoundedCornerShape(11.dp))
                            .clickable(interactionSource = extSrc, indication = LocalIndication.current) { NesPrefs.updateCoreConfig { it.copy(extendedPauseMenu = !isExtended) } }.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f, fill = false)) {
                            Icon(Icons.Filled.DashboardCustomize, contentDescription = null, tint = if (isExtended) colors.green else colors.text2, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.pause_extended_menu), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(
                            checked = isExtended,
                            onCheckedChange = { v -> NesPrefs.updateCoreConfig { it.copy(extendedPauseMenu = v) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = colors.green, checkedTrackColor = colors.greenDim, uncheckedThumbColor = colors.text, uncheckedTrackColor = colors.line),
                        )
                    }

                    val custSrc = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier.height(if (isLandscape) 38.dp else 40.dp).clip(RoundedCornerShape(11.dp))
                            .background(colors.surface2).border(1.dp, colors.line, RoundedCornerShape(11.dp))
                            .stormTvFocusRing(custSrc, shape = RoundedCornerShape(11.dp))
                            .bouncingClickable(interactionSource = custSrc) { subDialog = PauseSubDialog.CUSTOMIZER }.padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.pause_customize), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier.align(Alignment.BottomCenter).stormHorizontalSafePadding().padding(bottom = StormBackButtonBottomPadding),
            contentAlignment = Alignment.Center,
        ) { UnifiedBackButton(onClick = onResume) }
    }

    if (confirmAction != ConfirmAction.NONE) {
        PauseConfirmationModal(
            isReset = confirmAction == ConfirmAction.RESET,
            onCancel = { confirmAction = ConfirmAction.NONE },
            onConfirm = { val act = confirmAction; confirmAction = ConfirmAction.NONE; if (act == ConfirmAction.RESET) onReset() else onExit() },
        )
    }

    when (subDialog) {
        PauseSubDialog.SLOTS -> SaveSlotsDialog(
            rom = rom, activeSlot = activeQuickSlot, raHardcoreActive = raHardcoreActive, onHardcoreBlocked = onHardcoreBlocked,
            onSelectActive = { slot -> NesPrefs.setActiveQuickSlot(slot) },
            onSaveSlot = { slot -> NesPrefs.setActiveQuickSlot(slot); onSaveSlot(slot) },
            onLoadSlot = { slot -> NesPrefs.setActiveQuickSlot(slot); onLoadSlot(slot); subDialog = PauseSubDialog.NONE; onResume() },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.VIDEO -> VideoSettingsDialog(
            system = system, isVulkanActive = isVulkanActive, liveFrameBitmap = liveFrameBitmap,
            onConfigApplied = onConfigApplied, onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.AUDIO_MIXER -> AudioMixerDialog(onConfigApplied = onConfigApplied, onDismiss = { subDialog = PauseSubDialog.NONE })
        PauseSubDialog.CHEATS -> CheatsDialog(rom = rom, onCheatsUpdated = onCheatsUpdated, onDismiss = { subDialog = PauseSubDialog.NONE })
        PauseSubDialog.SENSORS -> SensorsDialog(
            system = system, nativeHandle = nativeHandle, onFdsFlipSide = onFdsFlipSide, onFdsEjectInsert = onFdsEjectInsert,
            onConfigApplied = onConfigApplied, onDismiss = { subDialog = PauseSubDialog.NONE },
            pc10HintVisible = pc10HintVisible, pc10HintInfo = pc10HintInfo, onTogglePc10Hint = onTogglePc10Hint,
        )
        PauseSubDialog.NETPLAY -> PauseNetplayTabSheet(linkStatus = linkStatus, onOpenMultiplayer = onOpenMultiplayer, onDismiss = { subDialog = PauseSubDialog.NONE })
        PauseSubDialog.ACHIEVEMENTS -> GameAchievementsDialog(
            gameTitleFallback = rom.displayTitle, session = raSession, raHardcoreActive = raHardcoreActive,
            richPresenceText = raRichPresence, primedIds = raPrimedIds, measuredMap = raMeasuredMap,
            onToggleHardcoreMode = onToggleHardcoreMode, onOpenLogin = { subDialog = PauseSubDialog.NONE; onOpenRaAccount() },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.CUSTOMIZER -> PauseCustomizerDialog(
            allTiles = orderedTiles,
            onToggleHidden = { key ->
                if (key == "settings") return@PauseCustomizerDialog
                val cur = NesPrefs.hiddenPauseTilesState.value
                val next = cur.toMutableSet().apply { if (contains(key)) remove(key) else add(key) }
                NesPrefs.setHiddenPauseTiles(next)
            },
            onMoveTile = { fromIndex, delta ->
                val curOrder = orderedTiles.map { it.key }
                val targetIndex = fromIndex + delta
                if (fromIndex in curOrder.indices && targetIndex in curOrder.indices) {
                    val keys = curOrder.toMutableList().apply { add(targetIndex, removeAt(fromIndex)) }
                    NesPrefs.setPauseTileOrder(keys)
                }
            },
            onResetAll = {
                NesPrefs.setHiddenPauseTiles(emptySet())
                NesPrefs.setPauseTileOrder(emptyList())
            },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.NONE -> {}
    }
}

@Composable
private fun PauseConfirmationModal(isReset: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val colors = watermelon
    val title = stringResource(if (isReset) R.string.pause_reset else R.string.pause_exit)
    val message = stringResource(if (isReset) R.string.pause_confirm_reset else R.string.pause_confirm_exit)
    BackHandler { onCancel() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onCancel() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp).widthIn(max = 330.dp).clip(RoundedCornerShape(20.dp))
                .background(colors.surface).border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
        ) {
            Icon(if (isReset) Icons.Filled.RestartAlt else Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = colors.red, modifier = Modifier.size(34.dp))
            Text(title, color = colors.text, fontFamily = Manrope, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            Text(message, color = colors.text3, fontFamily = Manrope, fontSize = 12.5.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            val cancelSrc = remember { MutableInteractionSource() }
            val confirmSrc = remember { MutableInteractionSource() }
            val modalFocus = remember { FocusRequester() }
            StormRequestInitialFocus(modalFocus, isReset)
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp)).background(colors.surface2)
                        .focusRequester(modalFocus)
                        .stormTvFocusRing(cancelSrc, shape = RoundedCornerShape(11.dp))
                        .clickable(interactionSource = cancelSrc, indication = LocalIndication.current, onClick = onCancel).padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.cancel), color = colors.text, fontFamily = Manrope, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.width(9.dp))
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(11.dp)).background(colors.red)
                        .stormTvFocusRing(confirmSrc, shape = RoundedCornerShape(11.dp))
                        .clickable(interactionSource = confirmSrc, indication = LocalIndication.current, onClick = onConfirm).padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(title, color = Color.White, fontFamily = Manrope, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
